package ycr.myvpn.core

import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import io.ktor.http.isSuccess
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okio.FileSystem
import okio.Path
import okio.buffer
import ycr.myvpn.platform.AppPaths
import ycr.myvpn.platform.createHttpClient
import ycr.myvpn.platform.nowMillis
import ycr.myvpn.platform.tcpPing
import kotlin.time.Duration.Companion.milliseconds

class AppRepository(
    private val http: HttpClient = createHttpClient(),
) {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = true
    }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    /**
     * 状态持久化串行通道：每次状态变更把最新快照投递进来，由单个消费协程顺序写盘。
     * CONFLATED 只保留最新快照，既保证写入顺序 = 状态产生顺序（不会出现旧快照覆盖新快照），
     * 又能合并高频变更、减少写盘次数。
     */
    private val saveChannel = Channel<AppState>(Channel.CONFLATED)
    private val stateStore: StateStore = createStateStore()

    private val _state = MutableStateFlow(AppState())
    val state: StateFlow<AppState> = _state.asStateFlow()

    private val _configs = MutableStateFlow<Map<String, ParsedConfig>>(emptyMap())
    val configs: StateFlow<Map<String, ParsedConfig>> = _configs.asStateFlow()

    private val _latencies = MutableStateFlow<Map<String, Int?>>(emptyMap())
    val latencies: StateFlow<Map<String, Int?>> = _latencies.asStateFlow()

    /** 内核当前实际选中的节点（组名 → 叶子节点），连接后从 Clash API 刷新。 */
    private val _liveSelections = MutableStateFlow<Map<String, String>>(emptyMap())
    val liveSelections: StateFlow<Map<String, String>> = _liveSelections.asStateFlow()

    private val _busy = MutableStateFlow<String?>(null)
    val busy: StateFlow<String?> = _busy.asStateFlow()

    private var started = false

    /** Set by the UI: TCP handshake or Clash API delay, depending on the user's setting. */
    var latencyTester: (suspend (ProxyNode) -> Int?)? = null

    /** Set by the UI：把某个策略组的选择下发到内核（仅连接时生效）。 */
    var nodeSelector: (suspend (group: String, member: String) -> Unit)? = null

    /** 当前正在下发的选择任务；每次新选择都会取消上一个，保证只有最新选择真正生效。 */
    private var selectJob: Job? = null

    suspend fun start() {
        if (started) return
        started = true
        val readResult = runCatching { readState() }
        val loaded = readResult.getOrNull() ?: AppState()
        Logs.setLevel(loaded.logLevel)
        Logs.start()
        Logs.i("app", "YCR VPN engine v1.0.0 · build 1024")
        Logs.i("app", "log dir → ${AppPaths.logDir}")
        readResult.exceptionOrNull()?.let { Logs.e("store", "state load failed: ${it.message}") }
        withContext(Dispatchers.IO) {
            FileSystem.SYSTEM.createDirectories(AppPaths.dataDir)
            FileSystem.SYSTEM.createDirectories(AppPaths.configDir)
            FileSystem.SYSTEM.createDirectories(AppPaths.logDir)
            _state.value = loaded
            val parsed = loaded.feeds.mapNotNull { feed ->
                val raw = readText(AppPaths.configDir / "${feed.id}.yaml") ?: return@mapNotNull null
                runCatching { ClashConfigParser.parse(raw) }
                    .onFailure { Logs.e("yaml", "parse ${feed.name} failed: ${it.message}") }
                    .getOrNull()
                    ?.let { feed.id to it }
            }.toMap()
            _configs.value = parsed
            val repaired = loaded.copy(feeds = loaded.feeds.map { feed ->
                parsed[feed.id]?.let {
                    feed.copy(nodeCount = it.nodes.size, groupCount = it.groups.size)
                } ?: feed
            })
            _state.value = repaired
            if (repaired.activeFeedId !in repaired.feeds.map { it.id }) {
                _state.value = repaired.copy(activeFeedId = repaired.feeds.firstOrNull()?.id)
            }
            Logs.i("app", "state loaded · ${repaired.feeds.size} feeds / ${parsed.size} configs")
        }
        scope.launch { saveLoop() }
        scope.launch { autoUpdateLoop() }
    }

    fun activeFeed(): FeedState? = _state.value.feeds.firstOrNull { it.id == _state.value.activeFeedId }

    fun activeConfig(): ParsedConfig? = _configs.value[_state.value.activeFeedId]

    fun configFor(feedId: String?): ParsedConfig? = feedId?.let { _configs.value[it] }

    fun feed(feedId: String): FeedState? = _state.value.feeds.firstOrNull { it.id == feedId }

    /**
     * 节点页默认展开的主策略组：优先用用户上次手动选过且仍存在的组，否则回退到解析器挑的
     * mainGroup。只要有有效记录就不再 pickMain。
     */
    fun effectiveMainGroup(feedId: String?): String? {
        val config = configFor(feedId) ?: return null
        val recorded = feedId?.let { _state.value.activeGroups[it] }
        if (recorded != null && config.groups.any { it.name == recorded }) return recorded
        return config.mainGroup
    }

    /** 记录用户在节点页手动切换到的主策略组（按订阅）。 */
    fun setActiveGroup(feedId: String, group: String) {
        updateState { it.copy(activeGroups = it.activeGroups + (feedId to group)) }
    }

    suspend fun importFeed(
        url: String,
        name: String = "",
        intervalHours: Int? = null,
    ): Result<FeedState> = withContext(Dispatchers.IO) {
        _busy.value = "import"
        runCatching {
            val feedId = "feed_${nowMillis()}"
            val (body, traffic) = fetch(url)
            val parsed = ClashConfigParser.parse(body)
            writeText(AppPaths.configDir / "$feedId.yaml", body)
            val displayName = name.trim().ifBlank { guessName(url) }
            val feed = FeedState(
                id = feedId,
                name = displayName,
                url = url.trim(),
                intervalHours = intervalHours,
                lastUpdated = nowMillis(),
                nodeCount = parsed.nodes.size,
                groupCount = parsed.groups.size,
                traffic = traffic,
                lastError = null,
            )
            writeText(AppPaths.configDir / "$feedId.meta.json", json.encodeToString(feed))
            _configs.update { it + (feedId to parsed) }
            updateState { state ->
                state.copy(
                    feeds = state.feeds + feed,
                    activeFeedId = state.activeFeedId ?: feedId,
                )
            }
            Logs.i("sub", "imported ${feed.name} · ${feed.nodeCount} nodes / ${feed.groupCount} groups")
            feed
        }.onFailure {
            Logs.e("sub", "import failed: ${it.message}")
        }.also { _busy.value = null }
    }

    suspend fun updateFeed(feedId: String): Result<FeedState> = withContext(Dispatchers.IO) {
        val existing = feed(feedId) ?: return@withContext Result.failure(IllegalArgumentException("feed not found"))
        _busy.value = feedId
        runCatching {
            val (body, traffic) = fetch(existing.url)
            val parsed = ClashConfigParser.parse(body)
            writeText(AppPaths.configDir / "$feedId.yaml", body)
            val updated = existing.copy(
                lastUpdated = nowMillis(),
                nodeCount = parsed.nodes.size,
                groupCount = parsed.groups.size,
                traffic = traffic ?: existing.traffic,
                lastError = null,
            )
            _configs.update { it + (feedId to parsed) }
            updateState { state ->
                state.copy(feeds = state.feeds.map { if (it.id == feedId) updated else it })
            }
            Logs.i("sub", "updated ${updated.name} · ${updated.nodeCount} nodes")
            updated
        }.onFailure { error ->
            val message = error.message ?: error::class.simpleName ?: "unknown"
            Logs.e("sub", "update ${existing.name} failed: $message")
            updateState { state ->
                state.copy(feeds = state.feeds.map {
                    if (it.id == feedId) it.copy(lastError = message) else it
                })
            }
        }.also { _busy.value = null }
    }

    suspend fun deleteFeed(feedId: String) {
        updateState { state ->
            val remaining = state.feeds.filterNot { it.id == feedId }
            state.copy(
                feeds = remaining,
                activeFeedId = if (state.activeFeedId == feedId) remaining.firstOrNull()?.id else state.activeFeedId,
            )
        }
        _configs.update { it - feedId }
        _latencies.update { old -> old.filterKeys { key -> _configs.value.values.any { it.node(key) != null } } }
        withContext(Dispatchers.IO) {
            runCatching {
                FileSystem.SYSTEM.delete(AppPaths.configDir / "$feedId.yaml", mustExist = false)
                FileSystem.SYSTEM.delete(AppPaths.configDir / "$feedId.meta.json", mustExist = false)
            }
        }
        Logs.i("sub", "deleted feed $feedId")
    }

    fun setActiveFeed(feedId: String) {
        updateState { state ->
            if (state.feeds.none { it.id == feedId }) state
            else state.copy(activeFeedId = feedId)
        }
        clearLiveSelections()
        Logs.i("sub", "active feed → ${feed(feedId)?.name ?: feedId}")
    }

    fun setFeedName(feedId: String, name: String) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        updateState { state ->
            state.copy(feeds = state.feeds.map {
                if (it.id == feedId) it.copy(name = trimmed) else it
            })
        }
        Logs.i("sub", "feed renamed · $trimmed")
    }

    fun setFeedUrl(feedId: String, url: String) {
        val trimmed = url.trim()
        if (trimmed.isEmpty()) return
        updateState { state ->
            state.copy(feeds = state.feeds.map {
                if (it.id == feedId) it.copy(url = trimmed) else it
            })
        }
        Logs.i("sub", "feed url updated · $feedId")
    }

    fun setInterval(feedId: String, hours: Int?) {
        updateState { state ->
            state.copy(feeds = state.feeds.map {
                if (it.id == feedId) it.copy(intervalHours = hours) else it
            })
        }
    }

    fun setMode(rule: Boolean) {
        updateState { it.copy(mode = if (rule) "rule" else "global") }
    }

    fun setLogLevel(level: String) {
        updateState { it.copy(logLevel = level) }
        Logs.setLevel(level)
        Logs.i("app", "log level → $level")
    }

    fun setLatencyMethod(method: String) {
        updateState { it.copy(latencyMethod = if (method == "clash") "clash" else "tcp") }
        Logs.i("speed", "latency method → ${if (method == "clash") "CLASH DELAY" else "TCP"}")
    }

    fun setSelection(group: String, member: String) {
        updateState { it.copy(selections = it.selections + (group to member)) }
        _liveSelections.update { it + (group to member) }
        Logs.i("proxy", "group [$group] → $member")
        // 取消上一次尚未完成的下发，只让最新选择生效，避免用户快速连点时旧请求乱序覆盖。
        selectJob?.cancel()
        val selector = nodeSelector ?: return
        selectJob = scope.launch { runCatching { selector(group, member) } }
    }

    fun setLiveSelections(selections: Map<String, String>) {
        if (selections.isNotEmpty()) _liveSelections.value = selections
    }

    fun clearLiveSelections() {
        if (_liveSelections.value.isNotEmpty()) _liveSelections.value = emptyMap()
    }

    fun setSystemProxy(enabled: Boolean) {
        updateState { it.copy(systemProxy = enabled) }
        Logs.i("sys", "system proxy ${if (enabled) "enabled" else "disabled"} (UI state)")
    }

    fun setAutoConnect(enabled: Boolean) {
        updateState { it.copy(autoConnect = enabled) }
    }

    fun setAllowLan(enabled: Boolean) {
        updateState { it.copy(allowLan = enabled) }
    }

    fun setSniffDomains(enabled: Boolean) {
        updateState { it.copy(sniffDomains = enabled) }
        Logs.i("sniff", "domain sniffing ${if (enabled) "enabled" else "disabled"}")
    }

    /** 更新 DNS 覆写配置（关闭时跟随订阅，开启时覆盖）。 */
    fun setDnsOverride(dns: DnsOverride) {
        updateState { it.copy(dnsOverride = dns) }
        Logs.i("dns", "DNS override ${if (dns.enabled) "enabled · mode=${dns.enhancedMode}" else "disabled (follow subscription)"}")
    }

    fun setPerApp(mode: String, packages: List<String>) {
        updateState { it.copy(perAppMode = mode, perAppPackages = packages) }
        Logs.i("app", "per-app routing · $mode · ${packages.size} apps")
    }

    fun selectionFor(group: ProxyGroup): String =
        _state.value.selections[group.name]
            ?: _liveSelections.value[group.name]?.takeIf { it in group.members }
            ?: group.members.firstOrNull().orEmpty()

    private suspend fun measure(node: ProxyNode): Int? =
        latencyTester?.invoke(node) ?: tcpPing(node.server, node.port)

    suspend fun testNode(node: ProxyNode) {
        val latency = measure(node)
        _latencies.update { it + (node.name to latency) }
        if (latency == null) Logs.w("speed", "${node.name} · timeout") else Logs.d("speed", "${node.name} · ${latency}ms")
    }

    suspend fun testNodes(nodes: List<ProxyNode>) {
        if (nodes.isEmpty()) return
        Logs.i("speed", "measure ${nodes.size} nodes")
        val limiter = Semaphore(16)
        coroutineScope {
            nodes.forEach { node ->
                launch {
                    limiter.withPermit {
                        val latency = measure(node)
                        _latencies.update { it + (node.name to latency) }
                    }
                }
            }
        }
        val values = nodes.mapNotNull { _latencies.value[it.name] }
        Logs.i(
            "speed",
            "done · ok=${values.size}/${nodes.size} · min=${values.minOrNull() ?: "-"}ms",
        )
    }

    fun latencyOf(node: ProxyNode): Int? = _latencies.value[node.name]

    private suspend fun autoUpdateLoop() {
        while (true) {
            delay((15 * 60 * 1000L).milliseconds)
            val now = nowMillis()
            _state.value.feeds.forEach { feed ->
                val interval = feed.intervalHours ?: return@forEach
                if (interval <= 0) return@forEach
                val last = feed.lastUpdated ?: 0L
                if (now - last >= interval * 3_600_000L) {
                    Logs.i("sub", "auto update due · ${feed.name}")
                    updateFeed(feed.id)
                }
            }
        }
    }

    private suspend fun fetch(url: String): Pair<String, TrafficInfo?> {
        val response = http.get(url.trim()) {
            header(HttpHeaders.UserAgent, "clash.meta/v1.19.34")
            header(HttpHeaders.Accept, "*/*")
        }
        if (!response.status.isSuccess()) error("HTTP ${response.status.value}")
        val body = response.bodyAsText()
        if (body.isBlank()) error("响应为空")
        if (body.length > 8_000_000) error("配置过大")
        val traffic = parseTraffic(response.headers["subscription-userinfo"])
        return body to traffic
    }

    private fun parseTraffic(header: String?): TrafficInfo? {
        if (header.isNullOrBlank()) return null
        val map = header.split(';').mapNotNull { part ->
            val kv = part.trim().split('=', limit = 2)
            if (kv.size == 2) kv[0].trim() to kv[1].trim().toLongOrNull() else null
        }.toMap()
        if (map.isEmpty()) return null
        return TrafficInfo(
            upload = map["upload"] ?: 0,
            download = map["download"] ?: 0,
            total = map["total"] ?: 0,
            expireSeconds = map["expire"],
        )
    }

    private fun guessName(url: String): String {
        val host = url.substringAfter("://", url).substringBefore('/').substringBefore('?')
        return host.ifBlank { "IMPORTED FEED" }.uppercase()
    }

    private fun updateState(transform: (AppState) -> AppState) {
        _state.update(transform)
        saveChannel.trySend(_state.value)
    }

    /** 单消费者：顺序把快照写盘，保证后到的状态不会被先前的旧快照覆盖。 */
    private suspend fun saveLoop() {
        for (snapshot in saveChannel) {
            runCatching { stateStore.write(json.encodeToString(snapshot)) }
                .onFailure { Logs.e("store", "state save failed: ${it.message}") }
        }
    }

    suspend fun rawConfig(feedId: String): String? = withContext(Dispatchers.IO) {
        readText(AppPaths.configDir / "$feedId.yaml")
    }

    private suspend fun readState(): AppState {
        val text = stateStore.read() ?: return AppState()
        return json.decodeFromString(text)
    }

    private fun readText(path: Path): String? = runCatching {
        if (!FileSystem.SYSTEM.exists(path)) return null
        FileSystem.SYSTEM.source(path).buffer().use { it.readUtf8() }
    }.getOrNull()

    private fun writeText(path: Path, text: String) {
        FileSystem.SYSTEM.createDirectories(path.parent ?: AppPaths.dataDir)
        FileSystem.SYSTEM.sink(path).buffer().use { it.writeUtf8(text) }
    }
}

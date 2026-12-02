package ycr.myvpn

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.yaml.snakeyaml.DumperOptions
import org.yaml.snakeyaml.LoaderOptions
import org.yaml.snakeyaml.Yaml
import org.yaml.snakeyaml.constructor.SafeConstructor
import ycr.myvpn.core.AppBackend
import ycr.myvpn.core.ClashApi
import ycr.myvpn.core.ClashConfigParser
import ycr.myvpn.core.ConnectionInfo
import ycr.myvpn.core.FeedState
import ycr.myvpn.core.TrafficSnapshot
import ycr.myvpn.core.TunnelState
import ycr.myvpn.core.Logs
import ycr.myvpn.core.ensureGeoIp
import ycr.myvpn.platform.AppPaths
import java.io.File
import java.net.HttpURLConnection
import java.net.ServerSocket
import java.net.URI
import java.net.URL
import java.net.URLEncoder
import java.util.UUID
import java.util.zip.GZIPInputStream
import java.util.zip.ZipInputStream

/**
 * Desktop tunnel backend:
 *  - writes a mihomo config derived from the active subscription
 *  - launches the bundled mihomo core as a sidecar
 *  - controls it through the Clash API on 127.0.0.1
 *  - toggles the Windows WinINet system proxy (restored on exit)
 */
class DesktopBackend : AppBackend {

    private val lock = Any()

    private val _tunnelState = MutableStateFlow(TunnelState.IDLE)
    override val tunnelState: StateFlow<TunnelState> = _tunnelState.asStateFlow()
    private val _connectedSince = MutableStateFlow<Long?>(null)
    override val connectedSince: StateFlow<Long?> = _connectedSince.asStateFlow()
    private var process: Process? = null
    private var apiPort: Int = 0
    private var mixedPort: Int = 0
    private var secret: String = ""
    private var lastMode: String = "rule"

    private val shutdownHook = Thread { shutdown() }

    init {
        runCatching { Runtime.getRuntime().addShutdownHook(shutdownHook) }
        runCatching { WindowsProxy.recoverStale() }
    }

    override val available: Boolean
        get() = runCatching {
            coreResourceName() != null
        }.getOrDefault(false)

    override suspend fun connect(
        feed: FeedState,
        rawConfig: String,
        mode: String,
        perAppMode: String,
        perAppPackages: List<String>,
        allowLan: Boolean,
        dnsLevel: Int,
        sniffDomains: Boolean,
        logLevel: String,
    ): Result<Unit> =
        withContext(Dispatchers.IO) {
            _tunnelState.value = TunnelState.CONNECTING
            runCatching {
                val coreDir = File(AppPaths.dataDir.toString(), "core").apply { mkdirs() }
                val geoFile = File(coreDir, "geoip.metadb")
                runCatching { ensureGeoIp(geoFile.absolutePath) }
                    .onFailure { Logs.w("core", "geoip copy failed: ${it.message}") }
                synchronized(lock) {
                    stopCoreLocked()
                    apiPort = freePort()
                    mixedPort = freePort()
                    secret = UUID.randomUUID().toString().replace("-", "")
                    lastMode = if (mode == "global") "global" else "rule"
                    val config = buildConfig(rawConfig, lastMode, coreDir, allowLan, logLevel, dnsLevel, sniffDomains)
                    val configFile = File(coreDir, "config.yaml").apply { writeText(config) }
                    val exe = extractCore(coreDir)
                    val output = File(coreDir, "core.log")
                    val builder = ProcessBuilder(exe.absolutePath, "-d", coreDir.absolutePath, "-f", configFile.absolutePath)
                        .redirectErrorStream(true)
                        .redirectOutput(
                            if (logLevel.equals("SILENT", ignoreCase = true)) {
                                ProcessBuilder.Redirect.DISCARD
                            } else {
                                ProcessBuilder.Redirect.appendTo(output)
                            },
                        )
                    process = builder.start()
                    waitForApi(15_000)
                    Logs.i("core", "mihomo online · api=127.0.0.1:$apiPort · mixed=127.0.0.1:$mixedPort · pid=${process?.pid()}")
                }
                _tunnelState.value = TunnelState.CONNECTED
                _connectedSince.value = System.currentTimeMillis()
            }.onFailure {
                _tunnelState.value = TunnelState.ERROR
                _connectedSince.value = null
                Logs.e("core", "connect failed: ${it.message}")
                synchronized(lock) { stopCoreLocked() }
            }
        }

    override suspend fun disconnect(): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            synchronized(lock) {
                stopCoreLocked()
            }
            _tunnelState.value = TunnelState.IDLE
            _connectedSince.value = null
            Logs.i("core", "mihomo stopped")
        }
    }

    override suspend fun setSystemProxy(enabled: Boolean): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val os = System.getProperty("os.name").orEmpty()
            when {
                os.contains("Windows", ignoreCase = true) -> {
                    WindowsProxy.setEnabled(enabled, mixedPort)
                    Logs.i("sys", "system proxy ${if (enabled) "enabled" else "disabled"} · 127.0.0.1:$mixedPort")
                }
                os.contains("Mac", ignoreCase = true) -> {
                    MacProxy.setEnabled(enabled, mixedPort)
                    Logs.i("sys", "system proxy ${if (enabled) "enabled" else "disabled"} · 127.0.0.1:$mixedPort")
                }
                else -> Logs.w(
                    "sys",
                    "system proxy not managed on this OS; point your proxy to 127.0.0.1:$mixedPort",
                )
            }
        }
    }

    override suspend fun setMode(rule: Boolean): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            lastMode = if (rule) "rule" else "global"
            if (process != null) {
                val body = "{\"mode\":\"$lastMode\"}"
                val (code, text) = api("PATCH", "/configs", body)
                if (code !in 200..299) error("mode switch failed: HTTP $code $text")
            }
        }
    }

    override suspend fun selectNode(group: String, node: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            if (process == null) return@runCatching
            val path = "/proxies/" + URLEncoder.encode(group, Charsets.UTF_8).replace("+", "%20")
            val body = "{\"name\":${jsonString(node)}}"
            val (code, text) = api("PUT", path, body)
            if (code !in 200..299) error("select failed: HTTP $code $text")
        }
    }

    override suspend fun testDelay(node: String, timeoutMs: Int): Int? = withContext(Dispatchers.IO) {
        runCatching {
            if (process == null) return@runCatching null
            val name = URLEncoder.encode(node, Charsets.UTF_8).replace("+", "%20")
            val url = URLEncoder.encode("https://www.gstatic.com/generate_204", Charsets.UTF_8)
            val (code, text) = api("GET", "/proxies/$name/delay?url=$url&timeout=$timeoutMs", null, timeoutMs + 1000)
            if (code !in 200..299) return@runCatching null
            Regex("\"delay\"\\s*:\\s*(\\d+)").find(text)?.groupValues?.get(1)?.toIntOrNull()
        }.getOrNull()
    }

    override suspend fun proxySelections(): Map<String, String> = withContext(Dispatchers.IO) {
        runCatching {
            if (process == null) return@runCatching emptyMap()
            val (code, text) = api("GET", "/proxies", null, 3000)
            if (code !in 200..299) emptyMap() else ClashApi.parseSelections(text)
        }.getOrDefault(emptyMap())
    }

    override suspend fun connectionList(): List<ConnectionInfo> = withContext(Dispatchers.IO) {
        runCatching {
            if (process == null) return@runCatching emptyList()
            val (code, text) = api("GET", "/connections", null, 1500)
            if (code !in 200..299) {
                emptyList()
            } else {
                val (proxyCode, proxyText) = api("GET", "/proxies", null, 1500)
                val types = if (proxyCode in 200..299) ClashApi.parseProxyTypes(proxyText) else emptyMap()
                ClashApi.parseConnectionList(text, types)
            }
        }.getOrDefault(emptyList())
    }

    override suspend fun traffic(): TrafficSnapshot? = withContext(Dispatchers.IO) {
        runCatching {
            if (process == null) return@runCatching null
            val (code, text) = api("GET", "/connections", null, 1200)
            if (code !in 200..299) return@runCatching null
            ClashApi.parseConnections(text)
        }.getOrNull()
    }

    override fun shutdown() {
        synchronized(lock) {
            runCatching {
                val os = System.getProperty("os.name").orEmpty()
                when {
                    os.contains("Windows", true) -> WindowsProxy.setEnabled(false, mixedPort)
                    os.contains("Mac", true) -> MacProxy.setEnabled(false, mixedPort)
                }
            }
            stopCoreLocked()
        }
        _tunnelState.value = TunnelState.IDLE
        _connectedSince.value = null
    }

    /* ------------------------------------------------------------------ */

    private fun stopCoreLocked() {
        val proc = process ?: return
        process = null
        runCatching {
            proc.destroy()
            if (!proc.waitFor(3, java.util.concurrent.TimeUnit.SECONDS)) {
                proc.destroyForcibly()
                proc.waitFor(2, java.util.concurrent.TimeUnit.SECONDS)
            }
        }
    }

    private fun freePort(): Int = ServerSocket(0).use { it.localPort }

    private fun buildConfig(raw: String, mode: String, coreDir: File, allowLan: Boolean, logLevel: String, dnsLevel: Int, sniffDomains: Boolean): String {
        val loaderOptions = LoaderOptions().apply {
            maxAliasesForCollections = 200
            codePointLimit = 32 * 1024 * 1024
        }
        val loaded = Yaml(SafeConstructor(loaderOptions)).load<Any?>(raw)
        val source = loaded as? Map<*, *> ?: error("invalid Clash YAML")
        val map = LinkedHashMap<String, Any?>()
        source.forEach { (key, value) -> if (key is String) map[key] = value }

        listOf(
            "mixed-port", "port", "socks-port", "redir-port", "tproxy-port",
            "external-controller", "secret", "allow-lan", "bind-address",
            "mode", "log-level", "tun", "interface-name", "routing-mark",
        ).forEach(map::remove)

        map["mixed-port"] = mixedPort
        map["allow-lan"] = allowLan
        map["bind-address"] = "127.0.0.1"
        map["mode"] = mode
        map["log-level"] = coreLogLevel(logLevel)
        map["external-controller"] = "127.0.0.1:$apiPort"
        map["secret"] = secret
        map["ipv6"] = false

        val mainGroup = ClashConfigParser.parse(raw).mainGroup
        map["dns"] = buildDns(map["dns"], mainGroup, dnsLevel)
        map["sniffer"] = buildSniffer(map["sniffer"], sniffDomains)

        val rules = map["rules"] as? List<*>
        if (rules.isNullOrEmpty() && mainGroup != null) {
            map["rules"] = listOf("GEOIP,CN,DIRECT", "MATCH,$mainGroup")
            Logs.i("core", "rules missing · injected GEOIP,CN,DIRECT + MATCH,$mainGroup")
        }

        val options = DumperOptions().apply {
            defaultFlowStyle = DumperOptions.FlowStyle.BLOCK
            isPrettyFlow = true
            indent = 2
        }
        val out = Yaml(options).dump(map)
        File(coreDir, "config.raw.yaml").writeText(out)
        return out
    }

    /**
     * 与 Android 端一致：
     * 1 = 完全跟随订阅；2 = 国内订阅 / 国外节点；3 = 全部走节点。
     */
    private fun buildSniffer(raw: Any?, enabled: Boolean): Map<String, Any?> {
        val sniffer = LinkedHashMap<String, Any?>()
        (raw as? Map<*, *>)?.forEach { (key, value) -> if (key is String) sniffer[key] = value }
        sniffer["enable"] = enabled
        if (!enabled) return sniffer
        sniffer["parse-pure-ip"] = true
        if (sniffer["sniff"] == null) {
            sniffer["sniff"] = linkedMapOf(
                "TLS" to linkedMapOf("ports" to listOf(443, 8443)),
                "HTTP" to linkedMapOf("ports" to listOf(80)),
            )
        }
        return sniffer
    }

    private fun buildDns(raw: Any?, mainGroup: String?, level: Int): Map<String, Any?> {
        val dns = LinkedHashMap<String, Any?>()
        (raw as? Map<*, *>)?.forEach { (key, value) -> if (key is String) dns[key] = value }
        if (dns.isEmpty()) {
            dns["enable"] = true
            dns["enhanced-mode"] = "fake-ip"
            dns["fake-ip-range"] = "198.18.0.1/16"
            dns["default-nameserver"] = listOf("223.5.5.5", "119.29.29.29")
            dns["nameserver"] = listOf("https://doh.pub/dns-query", "https://dns.alidns.com/dns-query")
        } else if (dns["enable"] == null) {
            dns["enable"] = true
        }
        if (level <= 1) return dns // 完全跟随订阅

        // 打破 DNS 自举死锁：解析「代理节点的服务器域名」必须直连、不经节点，否则
        //「解析节点域名」依赖「连上节点」、而连节点又要先解析它的域名，互相等待。mihomo
        // 为此提供了 proxy-server-nameserver（专门直连解析节点域名）这一例外通道，但订阅
        // 常把它设成 udp://127.0.0.1:xxxx（指向内核自己 → 又绕回节点）而使例外失效。只有在
        // 它缺失或被设成这种自指值时才覆盖为可直连的公共 DNS，否则尊重订阅自己的配置。
        if (isSelfReferential(dns["proxy-server-nameserver"])) {
            dns["proxy-server-nameserver"] = listOf("223.5.5.5", "119.29.29.29")
        }
        // 同理 default-nameserver 是最底层 bootstrap（解析其他 DoH 服务器的域名），按 mihomo
        // 规范必须是纯 IP、直连；缺失时补一个公共 IP，使 nameserver 里的 DoH 域名能被解析出来。
        if ((dns["default-nameserver"] as? List<*>).isNullOrEmpty()) {
            dns["default-nameserver"] = listOf("223.5.5.5", "119.29.29.29")
        }

        if (level >= 3 && mainGroup != null) {
            // 全部走节点：给订阅自己的 nameserver 加上 #组，让普通域名经节点解析（不改服务器，
            // 避免写死 IP）。节点域名的解析已由上面的 proxy-server-nameserver 直连兜底，不会死锁。
            dns["nameserver"] = viaGroup(dns["nameserver"], mainGroup)
            dns.remove("fallback")
            dns.remove("fallback-filter")
            return dns
        }
        // 级别 2：国内走订阅 nameserver；订阅自带的 fallback（国外 DoH）经代理查询，
        // 否则直连会超时，fallback 形同失效。
        val fallback = viaGroup(dns["fallback"], mainGroup)
        if (!fallback.isNullOrEmpty()) dns["fallback"] = fallback
        return dns
    }

    /** 给一组 DoH/DoT nameserver 追加 `#组`，使其经该策略组解析；非 URL 形式或已带 # 的保持原样。 */
    private fun viaGroup(raw: Any?, group: String?): List<String>? =
        (raw as? List<*>)
            ?.mapNotNull { it as? String }
            ?.map { server ->
                if (group != null && server.contains("://") && !server.contains('#')) {
                    "$server#$group"
                } else {
                    server
                }
            }

    /** proxy-server-nameserver 是否缺失或自指（指向 127.0.0.1 / localhost → 绕回内核自己）。 */
    private fun isSelfReferential(raw: Any?): Boolean {
        val list = (raw as? List<*>)?.mapNotNull { it as? String }
        if (list.isNullOrEmpty()) return true
        return list.any { it.contains("127.0.0.1") || it.contains("::1") || it.contains("localhost") }
    }

    private fun coreLogLevel(level: String): String = when (level.uppercase()) {
        "SILENT" -> "silent"
        "DEBUG" -> "debug"
        "WARN" -> "warning"
        "ERROR" -> "error"
        else -> "info"
    }

    private fun waitForApi(timeoutMs: Long) {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            if (process?.isAlive == false) {
                error("mihomo exited during startup · check core.log")
            }
            val ok = runCatching {
                val conn = URI.create("http://127.0.0.1:$apiPort/version").toURL().openConnection() as HttpURLConnection
                conn.connectTimeout = 800
                conn.readTimeout = 800
                conn.setRequestProperty("Authorization", "Bearer $secret")
                val code = conn.responseCode
                conn.disconnect()
                code == 200
            }.getOrDefault(false)
            if (ok) return
            Thread.sleep(200)
        }
        error("mihomo API did not become ready in ${timeoutMs}ms")
    }

    private fun api(
        method: String,
        path: String,
        body: String?,
        timeout: Int = 3000,
    ): Pair<Int, String> {
        val conn = URI.create("http://127.0.0.1:$apiPort$path").toURL().openConnection() as HttpURLConnection
        conn.requestMethod = method
        conn.connectTimeout = timeout
        conn.readTimeout = timeout
        conn.setRequestProperty("Authorization", "Bearer $secret")
        if (body != null) {
            conn.doOutput = true
            conn.setRequestProperty("Content-Type", "application/json")
            conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
        }
        val code = conn.responseCode
        val text = runCatching {
            (if (code in 200..299) conn.inputStream else conn.errorStream)
                ?.bufferedReader()?.use { it.readText() }.orEmpty()
        }.getOrDefault("")
        conn.disconnect()
        return code to text
    }

    private fun jsonString(value: String): String = buildString {
        append('"')
        value.forEach { char ->
            when (char) {
                '\\' -> append("\\\\")
                '"' -> append("\\\"")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '\t' -> append("\\t")
                else -> append(char)
            }
        }
        append('"')
    }

    private fun coreResourceName(): String? {
        val os = System.getProperty("os.name").orEmpty().lowercase()
        val arch = System.getProperty("os.arch").orEmpty().lowercase()
        return when {
            os.contains("win") -> "bin/mihomo-windows-amd64-compatible-v1.19.34.zip"
            os.contains("mac") && (arch.contains("aarch64") || arch.contains("arm64")) ->
                "bin/mihomo-darwin-arm64-v1.19.34.gz"
            else -> null
        }
    }

    private fun extractCore(coreDir: File): File {
        val os = System.getProperty("os.name").orEmpty().lowercase()
        val resource = coreResourceName() ?: error("no bundled mihomo core for this platform")
        val target = File(coreDir, if (os.contains("win")) "mihomo.exe" else "mihomo")
        if (target.exists() && target.length() > 1_000_000) {
            if (!os.contains("win")) target.setExecutable(true)
            return target
        }
        val stream = javaClass.classLoader?.getResourceAsStream(resource)
            ?: error("core resource missing: $resource")
        if (resource.endsWith(".zip")) {
            ZipInputStream(stream).use { zip ->
                var entry = zip.nextEntry
                while (entry != null) {
                    if (!entry.isDirectory && entry.name.endsWith(".exe")) {
                        target.outputStream().use { zip.copyTo(it) }
                        break
                    }
                    entry = zip.nextEntry
                }
            }
        } else {
            GZIPInputStream(stream).use { input ->
                target.outputStream().use { input.copyTo(it) }
            }
        }
        if (!os.contains("win")) target.setExecutable(true)
        Logs.i("core", "extracted ${target.name} (${target.length() / 1024 / 1024} MB)")
        return target
    }
}

/* ---------------------------------------------------------------------- */

private object WindowsProxy {
    private const val KEY = "HKCU\\Software\\Microsoft\\Windows\\CurrentVersion\\Internet Settings"
    private val isWindows: Boolean
        get() = System.getProperty("os.name").orEmpty().contains("Windows", ignoreCase = true)
    private val backupFile: File
        get() = File(File(AppPaths.dataDir.toString(), "core"), "proxy-backup.properties")

    private var active = false

    @Synchronized
    fun setEnabled(enabled: Boolean, port: Int) {
        if (!isWindows) return
        if (enabled) enable(port) else disable()
    }

    @Synchronized
    fun recoverStale() {
        if (!isWindows) return
        if (backupFile.exists()) {
            Logs.w("sys", "stale system-proxy backup found · restoring")
            disable()
        }
    }

    private fun enable(port: Int) {
        saveBackupIfNeeded()
        val server = "127.0.0.1:$port"
        val ok = WinInetProxy.setGlobalProxy(server, "<local>")
        if (!ok) {
            // registry fallback when WinINet per-connection options are unavailable
            add("ProxyEnable", "REG_DWORD", "1")
            add("ProxyServer", "REG_SZ", server)
            add("ProxyOverride", "REG_SZ", "<local>")
        }
        active = true
        Logs.i("sys", "system proxy → $server · ${if (ok) "WinINet" else "registry fallback"}")
    }

    private fun disable() {
        if (!active && !backupFile.exists()) return
        val backup = readBackup()
        if (backup == null) {
            WinInetProxy.clearProxy()
            active = false
            return
        }
        val enableRaw = backup["ProxyEnable"].orEmpty()
        val server = backup["ProxyServer"].orEmpty()
        val bypass = backup["ProxyOverride"].orEmpty().ifBlank { "<local>" }
        val originalEnabled = parseEnabled(enableRaw)
        val ok = if (originalEnabled && server.isNotBlank()) {
            WinInetProxy.setGlobalProxy(server, bypass)
        } else {
            WinInetProxy.clearProxy()
        }
        if (!ok) {
            restoreRegistry(enableRaw, backup["ProxyServer"], backup["ProxyOverride"])
        }
        runCatching { backupFile.delete() }
        active = false
        Logs.i("sys", "system proxy restored · ${if (originalEnabled && server.isNotBlank()) server else "direct"}")
    }

    private fun saveBackupIfNeeded() {
        if (backupFile.exists()) return
        val properties = java.util.Properties()
        properties["ProxyEnable"] = query("ProxyEnable") ?: ""
        properties["ProxyServer"] = query("ProxyServer") ?: ""
        properties["ProxyOverride"] = query("ProxyOverride") ?: ""
        backupFile.parentFile?.mkdirs()
        runCatching { backupFile.outputStream().use { properties.store(it, "YCR VPN original system proxy") } }
        Logs.i("sys", "saved original proxy state")
    }

    private fun readBackup(): Map<String, String>? {
        if (!backupFile.exists()) return null
        return runCatching {
            val properties = java.util.Properties()
            backupFile.inputStream().use { properties.load(it) }
            properties.stringPropertyNames().associateWith { properties.getProperty(it) }
        }.getOrNull()
    }

    private fun parseEnabled(raw: String): Boolean = when {
        raw.startsWith("0x", ignoreCase = true) -> raw.substring(2).toIntOrNull(16) == 1
        else -> raw.trim().toIntOrNull() == 1
    }

    private fun restoreRegistry(enableRaw: String, server: String?, override: String?) {
        add("ProxyEnable", "REG_DWORD", if (parseEnabled(enableRaw)) "1" else "0")
        restoreOrDelete("ProxyServer", server)
        restoreOrDelete("ProxyOverride", override)
    }

    private fun restoreOrDelete(name: String, value: String?) {
        if (value.isNullOrBlank()) {
            run("reg", "delete", KEY, "/v", name, "/f")
        } else {
            add(name, "REG_SZ", value)
        }
    }

    private fun add(name: String, type: String, value: String) {
        run("reg", "add", KEY, "/v", name, "/t", type, "/d", value, "/f")
    }

    private fun query(name: String): String? {
        val output = run("reg", "query", KEY, "/v", name) ?: return null
        val line = output.lineSequence().firstOrNull { it.trim().startsWith(name) } ?: return null
        return Regex("\\s+REG_(?:SZ|DWORD)\\s+(.+?)\\s*$").find(line)?.groupValues?.get(1)
    }

    private fun run(vararg command: String): String? = runCatching {
        val process = ProcessBuilder(*command).redirectErrorStream(true).start()
        val text = process.inputStream.bufferedReader().use { it.readText() }
        if (!process.waitFor(5, java.util.concurrent.TimeUnit.SECONDS)) process.destroyForcibly()
        if (process.exitValue() == 0) text else null
    }.getOrNull()
}

/* ---------------------------------------------------------------------- */

/**
 * macOS 系统代理：mihomo 的 mixed-port 同时提供 HTTP/HTTPS/SOCKS，所以对每个活动网络服务
 * 把 Web / Secure Web / SOCKS 代理一起指向 127.0.0.1:port，断开时再逐一关闭。
 * 用 `networksetup`（无需额外权限，面向当前用户的网络设置）。
 */
private object MacProxy {
    private val bypass = listOf("127.0.0.1", "localhost", "*.local", "169.254/16")

    @Synchronized
    fun setEnabled(enabled: Boolean, port: Int) {
        val services = activeServices()
        if (services.isEmpty()) {
            Logs.w("sys", "no active network service found for system proxy")
            return
        }
        services.forEach { service ->
            if (enabled) enableFor(service, port) else disableFor(service)
        }
    }

    private fun enableFor(service: String, port: Int) {
        run("networksetup", "-setwebproxy", service, "127.0.0.1", port.toString())
        run("networksetup", "-setsecurewebproxy", service, "127.0.0.1", port.toString())
        run("networksetup", "-setsocksfirewallproxy", service, "127.0.0.1", port.toString())
        run("networksetup", "-setproxybypassdomains", service, *bypass.toTypedArray())
        run("networksetup", "-setwebproxystate", service, "on")
        run("networksetup", "-setsecurewebproxystate", service, "on")
        run("networksetup", "-setsocksfirewallproxystate", service, "on")
    }

    private fun disableFor(service: String) {
        run("networksetup", "-setwebproxystate", service, "off")
        run("networksetup", "-setsecurewebproxystate", service, "off")
        run("networksetup", "-setsocksfirewallproxystate", service, "off")
    }

    /**
     * 列出已启用（名称前不带 `*`）的网络服务。`-listallnetworkservices` 首行是说明文字，
     * 被停用的服务名以 `*` 开头。
     */
    private fun activeServices(): List<String> {
        val output = run("networksetup", "-listallnetworkservices") ?: return emptyList()
        return output.lineSequence()
            .drop(1)
            .map { it.trim() }
            .filter { it.isNotEmpty() && !it.startsWith("*") }
            .toList()
    }

    private fun run(vararg command: String): String? = runCatching {
        val process = ProcessBuilder(*command).redirectErrorStream(true).start()
        val text = process.inputStream.bufferedReader().use { it.readText() }
        if (!process.waitFor(5, java.util.concurrent.TimeUnit.SECONDS)) process.destroyForcibly()
        if (process.exitValue() == 0) text else null
    }.getOrNull()
}

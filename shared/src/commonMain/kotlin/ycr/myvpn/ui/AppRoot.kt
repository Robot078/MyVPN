package ycr.myvpn.ui

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.dp
import androidx.navigation.NavBackStackEntry
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import ycr.myvpn.core.AppBackend
import ycr.myvpn.core.AppRepository
import ycr.myvpn.core.Logs
import ycr.myvpn.core.TrafficMonitor
import ycr.myvpn.core.TunnelState
import ycr.myvpn.platform.nowMillis
import ycr.myvpn.platform.tcpPing
import ycr.myvpn.platform.platformName
import ycr.myvpn.ui.components.BottomNavBar
import ycr.myvpn.ui.components.ConnectionsDialog
import ycr.myvpn.ui.components.HackingBackground
import ycr.myvpn.ui.components.NavItem
import ycr.myvpn.ui.components.RailNav
import ycr.myvpn.ui.components.SideNav
import ycr.myvpn.ui.components.durationText
import ycr.myvpn.ui.screens.FeedsScreen
import ycr.myvpn.ui.screens.DnsOverrideScreen
import ycr.myvpn.ui.screens.HomeScreen
import ycr.myvpn.ui.screens.LogsScreen
import ycr.myvpn.ui.screens.NodesScreen
import ycr.myvpn.ui.screens.PerAppScreen
import ycr.myvpn.ui.screens.SettingsScreen
import ycr.myvpn.ui.theme.YcrTheme
import kotlin.time.Duration.Companion.milliseconds

enum class TunnelStatus { DISCONNECTED, CONNECTING, CONNECTED }

enum class LayoutMode { Compact, Rail, Sidebar }

@Composable
fun AppRoot(repository: AppRepository, backend: AppBackend) {
    LaunchedEffect(Unit) { repository.start() }
    val state by repository.state.collectAsState()
    val configs by repository.configs.collectAsState()
    val latencies by repository.latencies.collectAsState()

    val nav = rememberNavController()
    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route ?: "home"
    val activeRoute = if (route == "perapp" || route == "dns") "settings" else route

    // The UI mirrors the platform service state instead of keeping its own copy:
    // an activity recreation used to reset this to DISCONNECTED while the VPN
    // service (and its notification) kept running.
    val tunnelState by backend.tunnelState.collectAsState()
    val status = when (tunnelState) {
        TunnelState.CONNECTED -> TunnelStatus.CONNECTED
        TunnelState.CONNECTING -> TunnelStatus.CONNECTING
        else -> TunnelStatus.DISCONNECTED
    }
    // Connection start time comes from the backend so it survives activity recreation /
    // re-entering the screen instead of resetting to now.
    val connectedSince by backend.connectedSince.collectAsState()
    var clockNow by remember { mutableLongStateOf(nowMillis()) }
    LaunchedEffect(status) {
        if (status == TunnelStatus.CONNECTED) {
            while (true) {
                clockNow = nowMillis()
                delay(1000.milliseconds)
            }
        }
    }
    val uptime = connectedSince.let { since ->
        if (status == TunnelStatus.CONNECTED && since != null) {
            durationText(((clockNow - since) / 1000).coerceAtLeast(0))
        } else {
            "--:--:--"
        }
    }

    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    val trafficMonitor = remember { TrafficMonitor(backend, scope) }
    val traffic by trafficMonitor.stats.collectAsState()
    val trafficHistory by trafficMonitor.history.collectAsState()
    LaunchedEffect(status) {
        if (status == TunnelStatus.CONNECTED) trafficMonitor.start() else trafficMonitor.stop()
    }

    val activeFeed = state.feeds.firstOrNull { it.id == state.activeFeedId }
    val activeConfig = configs[state.activeFeedId]
    var connectJob by remember { mutableStateOf<Job?>(null) }
    var showConnections by remember { mutableStateOf(false) }

    suspend fun establishTunnel(feed: ycr.myvpn.core.FeedState) {
        Logs.i("vpn", "establishing tunnel · ${feed.name}")
        val raw = repository.rawConfig(feed.id)
        if (raw == null) {
            Logs.e("vpn", "config file missing for ${feed.name}")
            return
        }
        val current = repository.state.value
        val config = repository.configs.value[feed.id]
        backend.connect(
                feed = feed,
                rawConfig = raw,
                mode = current.mode,
                perAppMode = current.perAppMode,
                perAppPackages = current.perAppPackages,
                allowLan = current.allowLan,
                dns = current.dnsOverride,
                logLevel = current.logLevel,
            )
            .onSuccess {
                if (current.systemProxy) {
                    backend.setSystemProxy(true).onFailure {
                        Logs.w("sys", "system proxy failed: ${it.message}")
                    }
                }
                // Only apply choices the user made explicitly; everything else keeps
                // the subscription's own default group selection (auto/fallback test).
                current.selections.forEach { (group, member) ->
                    backend.selectNode(group, member).onFailure {
                        Logs.w("proxy", "apply [$group] → $member failed: ${it.message}")
                    }
                }
                if (current.mode == "global") {
                    // mihomo's GLOBAL selector defaults to DIRECT; without this all
                    // traffic (including blocked sites) would bypass the proxy.
                    val target = config?.mainGroup ?: config?.groups?.firstOrNull()?.name
                    if (target != null) {
                        backend.selectNode("GLOBAL", target).onFailure {
                            Logs.w("proxy", "apply GLOBAL → $target failed: ${it.message}")
                        }
                    }
                }
                repository.setLiveSelections(backend.proxySelections())
                Logs.i("vpn", "tunnel connected · ${feed.name} · ${config?.nodes?.size ?: 0} nodes")
            }
            .onFailure {
                Logs.e("vpn", "connect failed: ${it.message}")
            }
    }

    fun startTunnel(feed: ycr.myvpn.core.FeedState) {
        connectJob = scope.launch { establishTunnel(feed) }
    }

    fun restartTunnel(feed: ycr.myvpn.core.FeedState) {
        connectJob?.cancel()
        connectJob = scope.launch {
            Logs.i("vpn", "restarting tunnel · settings changed")
            backend.setSystemProxy(false)
            backend.disconnect()
            delay(900.milliseconds)
            establishTunnel(feed)
        }
    }

    fun stopTunnel(reason: String) {
        connectJob?.cancel()
        connectJob = null
        repository.clearLiveSelections()
        scope.launch {
            backend.setSystemProxy(false)
            backend.disconnect()
            Logs.i("vpn", "tunnel halted · $reason")
        }
    }

    val onSavePerApp: (String, List<String>) -> Unit = { mode, packages ->
        repository.setPerApp(mode, packages)
        if (status == TunnelStatus.CONNECTED || status == TunnelStatus.CONNECTING) {
            activeFeed?.let { restartTunnel(it) }
        }
    }

    // mihomo's REST API is in embed mode on Android (cmfa build), so PATCH /configs
    // is not available; apply a mode switch by rebuilding the tunnel instead.
    val onModeChange: (Boolean) -> Unit = { rule ->
        repository.setMode(rule)
        if (status == TunnelStatus.CONNECTED || status == TunnelStatus.CONNECTING) {
            activeFeed?.let { restartTunnel(it) }
        }
    }

    val onDnsOverrideChange: (ycr.myvpn.core.DnsOverride) -> Unit = { dns ->
        repository.setDnsOverride(dns)
        if (status == TunnelStatus.CONNECTED || status == TunnelStatus.CONNECTING) {
            activeFeed?.let { restartTunnel(it) }
        }
    }

    fun toggleTunnel() {
        when (status) {
            TunnelStatus.CONNECTED -> stopTunnel("user request")
            TunnelStatus.CONNECTING -> stopTunnel("cancelled")
            TunnelStatus.DISCONNECTED -> {
                val feed = activeFeed
                if (activeConfig == null || feed == null) {
                    Logs.w("vpn", "no active feed · import a subscription first")
                    nav.navigate("feeds")
                } else {
                    startTunnel(feed)
                }
            }
        }
    }

    LaunchedEffect(status, state.latencyMethod) {
        repository.latencyTester = { node ->
            if (state.latencyMethod == "clash" && status == TunnelStatus.CONNECTED) {
                backend.testDelay(node.name) ?: tcpPing(node.server, node.port)
            } else {
                tcpPing(node.server, node.port)
            }
        }
    }
    LaunchedEffect(status) {
        // 仅在已连接时把选择下发到内核；未连接时下发无意义（选择已存进 state，连接时重放）。
        repository.nodeSelector = if (status == TunnelStatus.CONNECTED) {
            { group, member -> backend.selectNode(group, member) }
        } else {
            null
        }
    }

    val onSystemProxy: (Boolean) -> Unit = { enabled ->
        repository.setSystemProxy(enabled)
        if (status == TunnelStatus.CONNECTED) {
            scope.launch { backend.setSystemProxy(enabled) }
        }
    }

    fun navigate(item: NavItem) {
        nav.navigate(item.route) {
            popUpTo("home") { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    YcrTheme {
        HackingBackground {
            BoxWithConstraints(
                Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        detectTapGestures(onTap = { focusManager.clearFocus() })
                    }
                    .windowInsetsPadding(WindowInsets.safeDrawing)
            ) {
                val mode = when {
                    maxWidth >= 900.dp -> LayoutMode.Sidebar
                    maxWidth >= 640.dp && maxWidth > maxHeight -> LayoutMode.Rail
                    else -> LayoutMode.Compact
                }
                Row(Modifier.fillMaxSize()) {
                    if (mode == LayoutMode.Sidebar) {
                        SideNav(
                            current = activeRoute,
                            onSelect = ::navigate,
                            platform = platformName(),
                            systemProxy = state.systemProxy,
                            onSystemProxy = onSystemProxy,
                            tunnelConnected = status == TunnelStatus.CONNECTED,
                            mode = state.mode,
                        )
                    }
                    if (mode == LayoutMode.Rail) {
                        RailNav(current = activeRoute, onSelect = ::navigate)
                    }
                    Column(Modifier.weight(1f).fillMaxHeight()) {
                        NavHost(
                            navController = nav,
                            startDestination = "home",
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                            enterTransition = { enterSlide(forwardish(push = true)) },
                            exitTransition = { exitSlide(forwardish(push = true)) },
                            popEnterTransition = { enterSlide(forwardish(push = false)) },
                            popExitTransition = { exitSlide(forwardish(push = false)) },
                            predictivePopEnterTransition = { enterSlide(forwardish(push = false)) },
                            predictivePopExitTransition = { exitSlide(forwardish(push = false)) },
                        ) {
                            composable("home") {
                                HomeScreen(
                                    repository = repository,
                                    state = state,
                                    config = activeConfig,
                                    activeFeed = activeFeed,
                                    latencies = latencies,
                                    status = status,
                                    uptimeText = uptime,
                                    traffic = traffic,
                                    trafficHistory = trafficHistory,
                                    wide = mode != LayoutMode.Compact,
                                    onToggle = ::toggleTunnel,
                                    onOpenNodes = { navigate(NavItem.Nodes) },
                                    onOpenFeeds = { navigate(NavItem.Feeds) },
                                    onOpenConnections = { showConnections = true },
                                    onModeChange = onModeChange,
                                )
                            }
                            composable("nodes") {
                                NodesScreen(
                                    repository = repository,
                                    state = state,
                                    config = activeConfig,
                                    latencies = latencies,
                                    wide = mode == LayoutMode.Sidebar,
                                    onOpenFeeds = { navigate(NavItem.Feeds) },
                                )
                            }
                            composable("feeds") {
                                FeedsScreen(
                                    repository = repository,
                                    state = state,
                                    wide = mode == LayoutMode.Sidebar,
                                    onImported = { navigate(NavItem.Nodes) },
                                )
                            }
                            composable("logs") {
                                LogsScreen(
                                    onBack = { nav.popBackStack() },
                                    wide = mode == LayoutMode.Sidebar,
                                )
                            }
                            composable("settings") {
                                SettingsScreen(
                                    repository = repository,
                                    state = state,
                                    wide = mode == LayoutMode.Sidebar,
                                    onOpenLogs = { nav.navigate("logs") },
                                    onOpenPerApp = { nav.navigate("perapp") },
                                    onOpenDns = { nav.navigate("dns") },
                                    onSystemProxy = onSystemProxy,
                                    onModeChange = onModeChange,
                                )
                            }
                            composable("perapp") {
                                PerAppScreen(
                                    state = state,
                                    onSave = onSavePerApp,
                                    onBack = { nav.popBackStack() },
                                    wide = mode == LayoutMode.Sidebar,
                                )
                            }
                            composable("dns") {
                                DnsOverrideScreen(
                                    dns = state.dnsOverride,
                                    onSave = onDnsOverrideChange,
                                    onBack = { nav.popBackStack() },
                                    wide = mode == LayoutMode.Sidebar,
                                )
                            }
                        }
                        if (mode == LayoutMode.Compact) {
                            BottomNavBar(current = activeRoute, onSelect = ::navigate)
                        }
                    }
                }
                if (showConnections) {
                    ConnectionsDialog(
                        load = { backend.connectionList() },
                        onClose = { showConnections = false },
                        showApp = platformName() != "ANDROID",
                    )
                }
            }
        }
    }
}

private val TAB_ROUTES = listOf("home", "nodes", "feeds", "settings")
private const val TAB_TRANSITION_MS = 200

/**
 * 转场方向：true = 新页从右侧滑入、旧页向左滑出。
 * 两个 tab 之间按 tab 顺序决定方向（点击和返回切 tab 动画一致）；
 * tab → 详情页为前进，详情页 → 任意页按返回方向。
 */
private fun AnimatedContentTransitionScope<NavBackStackEntry>.forwardish(push: Boolean): Boolean {
    val from = TAB_ROUTES.indexOf(initialState.destination.route)
    val to = TAB_ROUTES.indexOf(targetState.destination.route)
    return when {
        from >= 0 && to >= 0 -> to > from
        from >= 0 && to < 0 -> push
        else -> false
    }
}

private fun enterSlide(forward: Boolean): EnterTransition =
    slideInHorizontally(animationSpec = tween(TAB_TRANSITION_MS)) { full ->
        if (forward) full else -full
    }

private fun exitSlide(forward: Boolean): ExitTransition =
    slideOutHorizontally(animationSpec = tween(TAB_TRANSITION_MS)) { full ->
        if (forward) -full else full
    }

package ycr.myvpn.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ycr.myvpn.core.AppRepository
import ycr.myvpn.core.AppState
import ycr.myvpn.core.FeedState
import ycr.myvpn.core.ParsedConfig
import ycr.myvpn.core.ProxyGroup
import ycr.myvpn.core.ProxyNode
import ycr.myvpn.core.TrafficSample
import ycr.myvpn.core.TrafficStats
import ycr.myvpn.ui.Symbols
import ycr.myvpn.ui.TunnelStatus
import ycr.myvpn.ui.components.AppCard
import ycr.myvpn.ui.components.CountryBadge
import ycr.myvpn.ui.components.LatencyBars
import ycr.myvpn.ui.components.Micro
import ycr.myvpn.ui.components.ScreenHeader
import ycr.myvpn.ui.components.SectionLabel
import ycr.myvpn.ui.components.Segmented
import ycr.myvpn.ui.components.TrafficChart
import ycr.myvpn.ui.components.YcrButton
import ycr.myvpn.ui.components.YcrIcon
import ycr.myvpn.ui.components.formatBytes
import ycr.myvpn.ui.components.formatMbps
import ycr.myvpn.ui.components.latencyLevel
import ycr.myvpn.ui.components.nodeLatencyText
import ycr.myvpn.ui.theme.Mono
import ycr.myvpn.ui.theme.Ycr
import ycr.myvpn.ui.components.VpnOrb

@Composable
fun HomeScreen(
    repository: AppRepository,
    state: AppState,
    config: ParsedConfig?,
    activeFeed: FeedState?,
    latencies: Map<String, Int?>,
    status: TunnelStatus,
    uptimeText: String,
    traffic: TrafficStats,
    trafficHistory: List<TrafficSample>,
    wide: Boolean,
    onToggle: () -> Unit,
    onOpenNodes: () -> Unit,
    onOpenFeeds: () -> Unit,
    onOpenConnections: () -> Unit,
    onModeChange: (Boolean) -> Unit,
) {
    val appState by repository.state.collectAsState()
    val liveSelections by repository.liveSelections.collectAsState()
    // 主组与节点页口径一致：优先用户上次手动选过的主组，否则解析器挑的 mainGroup。
    val mainGroupName = repository.effectiveMainGroup(appState.activeFeedId)
    val mainGroup = config?.groups?.firstOrNull { it.name == mainGroupName }
        ?: config?.groups?.firstOrNull()
    // 首页显示主组当前真正在跑的叶子节点：合并用户手动选择与内核 live 选择，沿组链追到叶子。
    val node = mainGroup?.let { g ->
        val selections = liveSelections + appState.selections
        config?.resolveLeaf(g.name, selections)
    }
    val ping = node?.let { latencies[it.name] }
    val pingTested = node?.name?.let { latencies.containsKey(it) } == true

    Column(Modifier.fillMaxSize()) {
        HomeHeader(status = status, wide = wide)
        BoxWithConstraints(Modifier.weight(1f)) {
            if (wide && maxWidth >= 720.dp) {
                Row(
                    Modifier.fillMaxSize().padding(20.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Column(
                        Modifier.weight(1f).verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        CoreSection(status, uptimeText, onToggle)
                        TrafficPanel(
                            traffic = traffic,
                            history = trafficHistory,
                            connected = status == TunnelStatus.CONNECTED,
                            ping = ping,
                            pingTested = pingTested,
                            onOpenConnections = onOpenConnections,
                        )
                    }
                    Column(
                        Modifier.width(340.dp).verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        if (config == null) {
                            EmptyFeedCard(onOpenFeeds)
                        } else {
                            NodeSection(mainGroup, node, ping, pingTested, onOpenNodes)
                            RoutingSection(state, onModeChange)
                            ConfigCard(config, state.feeds.size)
                        }
                    }
                }
            } else {
                Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    CoreSection(status, uptimeText, onToggle)
                    TrafficPanel(
                        traffic = traffic,
                        history = trafficHistory,
                        connected = status == TunnelStatus.CONNECTED,
                        ping = ping,
                        pingTested = pingTested,
                        onOpenConnections = onOpenConnections,
                    )
                    if (config == null) {
                        EmptyFeedCard(onOpenFeeds)
                    } else {
                        NodeSection(mainGroup, node, ping, pingTested, onOpenNodes)
                        RoutingSection(state, onModeChange)
                        ConfigCard(config, state.feeds.size)
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeHeader(status: TunnelStatus, wide: Boolean) {
    if (wide) {
        ScreenHeader(
            title = "概览",
            subtitle = "OVERVIEW // TUNNEL CONSOLE",
            actions = { StatusPill(status) },
        )
        return
    }
    Row(
        Modifier
            .fillMaxWidth()
            .height(56.dp)
            .background(Color(0x0800F5A0))
            .border(1.dp, Ycr.LineFaint)
            .padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                "YCRVPN_",
                color = Ycr.Ink,
                fontFamily = Mono,
                fontWeight = FontWeight.Bold,
                fontSize = 17.sp,
                letterSpacing = 2.1.sp,
            )
            Text(
                "TUNNEL CONSOLE",
                color = Ycr.Faint,
                fontFamily = Mono,
                fontSize = 8.5.sp,
                letterSpacing = 1.5.sp,
            )
        }
        StatusPill(status)
    }
}

@Composable
private fun StatusPill(status: TunnelStatus) {
    val color = when (status) {
        TunnelStatus.CONNECTED -> Ycr.Green
        TunnelStatus.CONNECTING -> Ycr.Amber
        TunnelStatus.DISCONNECTED -> Ycr.Faint
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(5.dp).background(color, CircleShape))
        Spacer(Modifier.width(5.dp))
        Text(
            when (status) {
                TunnelStatus.CONNECTED -> "SECURE"
                TunnelStatus.CONNECTING -> "HANDSHAKE"
                TunnelStatus.DISCONNECTED -> "STANDBY"
            },
            color = color,
            fontFamily = Mono,
            fontSize = 9.5.sp,
            letterSpacing = 1.2.sp,
        )
    }
}

@Composable
private fun CoreSection(status: TunnelStatus, uptimeText: String, onToggle: () -> Unit) {
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        VpnOrb(
            connected = status == TunnelStatus.CONNECTED,
            connecting = status == TunnelStatus.CONNECTING,
            uptimeText = uptimeText,
            onClick = onToggle,
        )
        Spacer(Modifier.height(2.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(4.dp).background(
                    when (status) {
                        TunnelStatus.CONNECTED -> Ycr.Green
                        TunnelStatus.CONNECTING -> Ycr.Amber
                        TunnelStatus.DISCONNECTED -> Ycr.Faint
                    },
                    CircleShape,
                ),
            )
            Spacer(Modifier.width(7.dp))
            Text(
                when (status) {
                    TunnelStatus.CONNECTED -> "TUNNEL ACTIVE  //  ENCRYPTED"
                    TunnelStatus.CONNECTING -> "HANDSHAKE  //  NEGOTIATING"
                    TunnelStatus.DISCONNECTED -> "STANDBY  //  NO TUNNEL"
                },
                color = when (status) {
                    TunnelStatus.CONNECTED -> Ycr.Green
                    TunnelStatus.CONNECTING -> Ycr.Amber
                    TunnelStatus.DISCONNECTED -> Ycr.Faint
                },
                fontFamily = Mono,
                fontSize = 10.5.sp,
                letterSpacing = 1.3.sp,
            )
        }
        Spacer(Modifier.height(4.dp))
        Text(
            when (status) {
                TunnelStatus.CONNECTED -> "TAP TO DISCONNECT · 点击断开"
                TunnelStatus.CONNECTING -> "TAP TO CANCEL · 点击取消"
                TunnelStatus.DISCONNECTED -> "TAP TO ESTABLISH TUNNEL · 点击连接"
            },
            color = Ycr.Faint,
            fontFamily = Mono,
            fontSize = 8.5.sp,
            letterSpacing = 1.sp,
        )
    }
}

/**
 * 会话流量面板。所有数字都来自本次隧道连接：
 *  - 速率：每秒接收 / 发送的实时字节量（指数平滑，1 秒采样）
 *  - 总量：本次连接以来累计接收 / 发送的字节量
 *  - 活跃连接：当前经由隧道建立的 TCP/UDP 连接数
 *
 * 启动时收起，隧道连接后自动展开；断开连接后保留上一次会话的数据（PAUSED），
 * 重新连接时由 [ycr.myvpn.core.TrafficMonitor.start] 清零重新统计。
 */
@Composable
private fun TrafficPanel(
    traffic: TrafficStats,
    history: List<TrafficSample>,
    connected: Boolean,
    ping: Int?,
    pingTested: Boolean,
    onOpenConnections: () -> Unit,
) {
    val downPeak = history.maxOfOrNull { it.download } ?: 0.0
    val upPeak = history.maxOfOrNull { it.upload } ?: 0.0
    // 启动时默认收起；隧道连接（或重连）时自动展开
    var expanded by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(connected) {
        if (connected) expanded = true
    }
    val paused = !connected && history.isNotEmpty()
    val statusText = when {
        connected -> "LIVE · 1S"
        paused -> "PAUSED · 已保留"
        else -> "STANDBY"
    }
    val statusColor = when {
        connected -> Ycr.Green
        paused -> Ycr.Amber
        else -> Ycr.Faint
    }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        SectionLabel("TRAFFIC // 实时流量")
        AppCard(Modifier.fillMaxWidth(), padding = 12.dp) {
            Row(
                Modifier.fillMaxWidth().clickable { expanded = !expanded },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        "本次连接 · SESSION",
                        color = Ycr.Ink,
                        fontFamily = Mono,
                        fontSize = 10.5.sp,
                        letterSpacing = 1.sp,
                    )
                    Text(
                        if (paused) "已暂停 · 显示上次会话数据" else "隧道内核对流量实时采样",
                        color = Ycr.Faint,
                        fontFamily = Mono,
                        fontSize = 7.5.sp,
                        letterSpacing = 0.4.sp,
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(5.dp).background(statusColor, CircleShape))
                    Spacer(Modifier.width(5.dp))
                    Text(
                        statusText,
                        color = statusColor,
                        fontFamily = Mono,
                        fontSize = 8.sp,
                        letterSpacing = 1.sp,
                    )
                }
                Spacer(Modifier.width(8.dp))
                YcrIcon(
                    Symbols.Chev,
                    Ycr.Faint,
                    14.dp,
                    Modifier.rotate(if (expanded) 270f else 90f),
                )
            }
            if (!expanded) {
                Spacer(Modifier.height(8.dp))
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    SummaryRate("↓", formatMbps(traffic.downloadRate), Ycr.Green)
                    SummaryRate("↑", formatMbps(traffic.uploadRate), Ycr.Cyan)
                    Spacer(Modifier.weight(1f))
                    Text(
                        "${traffic.connections} 连接",
                        color = Ycr.Faint,
                        fontFamily = Mono,
                        fontSize = 8.sp,
                        letterSpacing = 0.5.sp,
                    )
                }
            } else {
                Spacer(Modifier.height(10.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    RateTile(
                        arrowDown = true,
                        title = "下载速度",
                        hint = "每秒接收 · 峰值 ${formatMbps(downPeak)} Mbps",
                        value = formatMbps(traffic.downloadRate),
                        accent = Ycr.Green,
                        modifier = Modifier.weight(1f),
                    )
                    RateTile(
                        arrowDown = false,
                        title = "上传速度",
                        hint = "每秒发送 · 峰值 ${formatMbps(upPeak)} Mbps",
                        value = formatMbps(traffic.uploadRate),
                        accent = Ycr.Cyan,
                        modifier = Modifier.weight(1f),
                    )
                }
                Spacer(Modifier.height(10.dp))
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    LegendSwatch(Ycr.Green, "下载")
                    Spacer(Modifier.width(12.dp))
                    LegendSwatch(Ycr.Cyan, "上传")
                    Spacer(Modifier.weight(1f))
                    Text(
                        "最近 60 秒",
                        color = Ycr.Faint,
                        fontFamily = Mono,
                        fontSize = 7.5.sp,
                        letterSpacing = 0.6.sp,
                    )
                }
                Spacer(Modifier.height(4.dp))
                Box(Modifier.fillMaxWidth()) {
                    TrafficChart(
                        samples = history,
                        connected = connected,
                        modifier = Modifier.fillMaxWidth().height(92.dp),
                    )
                    if (history.size < 2) {
                        Box(
                            Modifier.matchParentSize().background(Color(0xCC070D0F)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                if (connected) "采集中 · COLLECTING" else "连接后开始统计 · NO SESSION",
                                color = Ycr.Faint,
                                fontFamily = Mono,
                                fontSize = 8.sp,
                                letterSpacing = 1.sp,
                            )
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TotalTile(
                        title = "下载总量",
                        value = formatBytes(traffic.downloadTotal),
                        hint = "本次连接累计接收",
                        accent = Ycr.Green,
                        modifier = Modifier.weight(1f),
                    )
                    TotalTile(
                        title = "上传总量",
                        value = formatBytes(traffic.uploadTotal),
                        hint = "本次连接累计发送",
                        accent = Ycr.Cyan,
                        modifier = Modifier.weight(1f),
                    )
                    TotalTile(
                        title = "活跃连接",
                        value = traffic.connections.toString(),
                        hint = "点击查看连接",
                        accent = Ycr.Amber,
                        modifier = Modifier.weight(1f),
                        onClick = onOpenConnections,
                    )
                }
                Spacer(Modifier.height(9.dp))
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    val (_, pingColor) = if (pingTested) latencyLevel(ping) else 0 to Ycr.Faint
                    Box(Modifier.size(5.dp).background(pingColor, CircleShape))
                    Spacer(Modifier.width(5.dp))
                    Text(
                        "延迟 ${if (pingTested) nodeLatencyText(ping) else "--"} · 当前节点 TCP 握手",
                        color = Ycr.Faint,
                        fontFamily = Mono,
                        fontSize = 8.sp,
                        letterSpacing = 0.3.sp,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text("采样 1 秒", color = Ycr.Faint, fontFamily = Mono, fontSize = 7.5.sp)
                }
                Spacer(Modifier.height(6.dp))
                Box(Modifier.fillMaxWidth().height(1.dp).background(Ycr.LineFaint))
                Spacer(Modifier.height(6.dp))
                Text(
                    "以上为本次隧道会话的实时数据。",
                    color = Ycr.Faint,
                    fontFamily = Mono,
                    fontSize = 7.5.sp,
                    lineHeight = 12.sp,
                )
            }
        }
    }
}

@Composable
private fun SummaryRate(arrow: String, value: String, accent: Color) {
    Row(verticalAlignment = Alignment.Bottom) {
        Text(arrow, color = accent, fontFamily = Mono, fontSize = 10.sp)
        Spacer(Modifier.width(3.dp))
        Text(value, color = Ycr.Ink, fontFamily = Mono, fontSize = 12.sp, maxLines = 1)
        Text(
            " Mbps",
            color = Ycr.Faint,
            fontFamily = Mono,
            fontSize = 7.5.sp,
            modifier = Modifier.padding(bottom = 1.dp),
        )
    }
}

@Composable
private fun RateTile(
    arrowDown: Boolean,
    title: String,
    hint: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier
            .background(Color(0xFF070D0F))
            .border(1.dp, Ycr.LineFaint),
    ) {
        Box(Modifier.fillMaxWidth().height(2.dp).background(accent.copy(alpha = 0.7f)))
        Column(Modifier.padding(horizontal = 9.dp, vertical = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                YcrIcon(if (arrowDown) Symbols.Arrowdown else Symbols.Arrowup, accent, 12.dp)
                Spacer(Modifier.width(4.dp))
                Text(
                    title,
                    color = Ycr.Dim,
                    fontFamily = Mono,
                    fontSize = 9.5.sp,
                    letterSpacing = 0.4.sp,
                    maxLines = 1,
                )
            }
            Spacer(Modifier.height(3.dp))
            Row(verticalAlignment = Alignment.Bottom) {
                Text(value, color = Ycr.Ink, fontFamily = Mono, fontSize = 20.sp, maxLines = 1)
                Text(
                    " Mbps",
                    color = Ycr.Faint,
                    fontFamily = Mono,
                    fontSize = 8.sp,
                    modifier = Modifier.padding(bottom = 3.dp),
                )
            }
            Spacer(Modifier.height(2.dp))
            Text(
                hint,
                color = Ycr.Faint,
                fontFamily = Mono,
                fontSize = 7.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun TotalTile(
    title: String,
    value: String,
    hint: String,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
) {
    Column(
        modifier
            .background(Color(0xFF070D0F))
            .border(1.dp, Ycr.LineFaint)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 9.dp, vertical = 8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(4.dp).background(accent, CircleShape))
            Spacer(Modifier.width(5.dp))
            Text(
                title,
                color = Ycr.Dim,
                fontFamily = Mono,
                fontSize = 8.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.height(4.dp))
        Text(
            value,
            color = Ycr.Ink,
            fontFamily = Mono,
            fontSize = 14.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(1.dp))
        Text(
            hint,
            color = Ycr.Faint,
            fontFamily = Mono,
            fontSize = 7.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun LegendSwatch(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.width(12.dp).height(2.dp).background(color))
        Spacer(Modifier.width(4.dp))
        Text(label, color = Ycr.Faint, fontFamily = Mono, fontSize = 7.5.sp, letterSpacing = 0.5.sp)
    }
}

@Composable
private fun NodeSection(
    group: ProxyGroup?,
    node: ProxyNode?,
    ping: Int?,
    tested: Boolean,
    onOpenNodes: () -> Unit,
) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        SectionLabel("CURRENT NODE // ${group?.name ?: "节点选择"}")
        if (node == null) {
            AppCard(Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "NO NODE SELECTED",
                        color = Ycr.Dim,
                        fontFamily = Mono,
                        fontSize = 12.sp,
                        modifier = Modifier.weight(1f),
                    )
                    YcrButton("选择节点", onOpenNodes, compact = true)
                }
            }
        } else {
            Row(
                Modifier
                    .fillMaxWidth()
                    .background(Ycr.Panel)
                    .border(1.dp, Ycr.Line)
                    .clickable(onClick = onOpenNodes)
                    .padding(11.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CountryBadge(node.name)
                Spacer(Modifier.width(11.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        node.name,
                        color = Ycr.Ink,
                        fontFamily = Mono,
                        fontSize = 11.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        "${node.protocol} · ${group?.typeLabel ?: "SELECT"} · ${group?.name ?: "-"}",
                        color = Ycr.Faint,
                        fontFamily = Mono,
                        fontSize = 8.5.sp,
                        letterSpacing = 0.6.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.width(8.dp))
                Column(horizontalAlignment = Alignment.End) {
                    val (level, color) = if (tested) latencyLevel(ping) else 0 to Ycr.Faint
                    Text(
                        if (tested) nodeLatencyText(ping) else "--",
                        color = color,
                        fontFamily = Mono,
                        fontSize = 11.5.sp,
                    )
                    Spacer(Modifier.height(3.dp))
                    LatencyBars(level, color)
                }
                Spacer(Modifier.width(6.dp))
                YcrIcon(Symbols.Chev, Ycr.Faint, 14.dp)
            }
        }
    }
}

@Composable
private fun RoutingSection(state: AppState, onModeChange: (Boolean) -> Unit) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        SectionLabel("ROUTING // 分流模式")
        Segmented(
            options = listOf("GEO-RULE" to "IP 分流", "GLOBAL" to "全局代理"),
            selectedIndex = if (state.mode == "rule") 0 else 1,
            onSelect = { onModeChange(it == 0) },
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun ConfigCard(config: ParsedConfig, feedCount: Int) {
    AppCard(Modifier.fillMaxWidth(), padding = 11.dp) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Micro("CONFIG // 配置概览")
            Micro("FEEDS $feedCount")
        }
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ConfigMetric("NODES", config.nodes.size.toString(), "节点总数", Modifier.weight(1f))
            ConfigMetric("GROUPS", config.groups.size.toString(), "策略分组", Modifier.weight(1f))
        }
    }
}

@Composable
private fun ConfigMetric(label: String, value: String, hint: String, modifier: Modifier = Modifier) {
    Column(modifier) {
        Micro(label)
        Text(value, color = Ycr.Ink, fontFamily = Mono, fontSize = 14.sp)
        Text(hint, color = Ycr.Faint, fontFamily = Mono, fontSize = 7.5.sp)
    }
}

@Composable
private fun EmptyFeedCard(onOpenFeeds: () -> Unit) {
    AppCard(Modifier.fillMaxWidth(), padding = 16.dp) {
        Text(
            "NO ACTIVE FEED",
            color = Ycr.Ink,
            fontFamily = Mono,
            fontWeight = FontWeight.Bold,
            fontSize = 15.sp,
            letterSpacing = 1.4.sp,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            "导入 Clash 订阅链接，即可加载分组与节点并建立隧道。",
            color = Ycr.Faint,
            fontFamily = Mono,
            fontSize = 10.5.sp,
            lineHeight = 17.sp,
        )
        Spacer(Modifier.height(12.dp))
        YcrButton("导入订阅链接", onOpenFeeds, kind = ycr.myvpn.ui.components.ButtonKind.Primary, icon = Symbols.Add)
    }
}

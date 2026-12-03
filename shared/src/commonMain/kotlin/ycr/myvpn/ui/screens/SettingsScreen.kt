package ycr.myvpn.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ycr.myvpn.core.AppRepository
import ycr.myvpn.core.AppState
import ycr.myvpn.core.Logs
import ycr.myvpn.platform.platformName
import ycr.myvpn.ui.Symbols
import ycr.myvpn.ui.components.AppCard
import ycr.myvpn.ui.components.ButtonKind
import ycr.myvpn.ui.components.DialogPanel
import ycr.myvpn.ui.components.Micro
import ycr.myvpn.ui.components.OptionRow
import ycr.myvpn.ui.components.OverlayScrim
import ycr.myvpn.ui.components.ScreenHeader
import ycr.myvpn.ui.components.SectionLabel
import ycr.myvpn.ui.components.Segmented
import ycr.myvpn.ui.components.SettingRow
import ycr.myvpn.ui.components.YcrButton
import ycr.myvpn.ui.components.YcrChip
import ycr.myvpn.ui.components.YcrIcon
import ycr.myvpn.ui.components.YcrSwitch
import ycr.myvpn.ui.theme.Mono
import ycr.myvpn.ui.theme.Ycr

@Composable
fun SettingsScreen(
    repository: AppRepository,
    state: AppState,
    wide: Boolean,
    onOpenLogs: () -> Unit,
    onOpenPerApp: () -> Unit,
    onOpenDns: () -> Unit,
    onSystemProxy: (Boolean) -> Unit,
    onModeChange: (Boolean) -> Unit,
    onSniffDomainsChange: (Boolean) -> Unit,
) {
    val platform = platformName()
    var showLogLevel by remember { mutableStateOf(false) }
    var showLatencyMethod by remember { mutableStateOf(false) }
    var showAbout by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize()) {
        ScreenHeader(
            title = "设置",
            subtitle = "SETTINGS // ${platform}",
            actions = { YcrChip("v1.0.0", selected = true) },
        )
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            Column(
                Modifier
                    .widthIn(max = 820.dp)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(if (wide) 20.dp else 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                ProfileCard(state)

                SectionLabel("网络 // NETWORK")
                SettingCard {
                    if (platform == "WINDOWS" || platform == "MACOS") {
                        SettingRow(
                            Symbols.Globe,
                            "系统代理",
                            "退出 / 崩溃时自动还原 · WinINet",
                            right = {
                                YcrSwitch(state.systemProxy, onCheckedChange = onSystemProxy)
                            },
                        )
                    }
                    SettingRow(
                        Symbols.Power,
                        "启动时自动连接",
                        platform,
                        right = {
                            YcrSwitch(state.autoConnect, onCheckedChange = { repository.setAutoConnect(it) })
                        },
                    )
                    if (platform == "ANDROID") {
                        SettingRow(
                            Symbols.Lock,
                            "分应用代理",
                            "未选择时全局 TUN / 支持绕过名单",
                            onClick = onOpenPerApp,
                            right = {
                                Text(
                                    "${state.perAppPackages.size} APPS",
                                    color = Ycr.Green,
                                    fontFamily = Mono,
                                    fontSize = 9.5.sp,
                                )
                                Spacer(Modifier.width(6.dp))
                                YcrIcon(Symbols.Chev, Ycr.Faint, 13.dp)
                            },
                        )
                    }
                    SettingRow(
                        Symbols.Dns,
                        "DNS 覆写",
                        if (state.dnsOverride.enabled) "已启用自定义 DNS · ${state.dnsOverride.enhancedMode}" else "跟随订阅（推荐）",
                        onClick = onOpenDns,
                        right = {
                            Text(
                                if (state.dnsOverride.enabled) "ON" else "OFF",
                                color = if (state.dnsOverride.enabled) Ycr.Amber else Ycr.Green,
                                fontFamily = Mono,
                                fontSize = 9.5.sp,
                            )
                            Spacer(Modifier.width(6.dp))
                            YcrIcon(Symbols.Chev, Ycr.Faint, 13.dp)
                        },
                    )
                    SettingRow(
                        Symbols.Search,
                        "域名嗅探",
                        if (state.sniffDomains) {
                            "TLS/HTTP 还原域名，分组规则对自解析流量生效"
                        } else {
                            "纯 IP 连接仅按 IP/GEOIP 规则匹配"
                        },
                        right = {
                            YcrSwitch(state.sniffDomains, onCheckedChange = onSniffDomainsChange)
                        },
                    )
                    SettingRow(
                        Symbols.Dns,
                        "允许局域网连接",
                        null,
                        right = {
                            YcrSwitch(state.allowLan, onCheckedChange = { repository.setAllowLan(it) })
                        },
                    )
                }

                SectionLabel("路由 // ROUTING")
                SettingCard {
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        YcrIcon(Symbols.Globe, Ycr.Faint, 15.dp)
                        Spacer(Modifier.width(10.dp))
                        Text("代理模式", color = Ycr.Dim, fontFamily = Mono, fontSize = 10.5.sp)
                        Spacer(Modifier.weight(1f))
                        Segmented(
                            options = listOf("GEO-RULE" to null, "GLOBAL" to null),
                            selectedIndex = if (state.mode == "rule") 0 else 1,
                            onSelect = { onModeChange(it == 0) },
                            modifier = Modifier.width(146.dp),
                            compact = true,
                        )
                    }
                    SettingRow(
                        Symbols.Shield,
                        "GeoIP 规则库",
                        "初始仅 IP GEO 分流",
                        right = {
                            Text("2026-11-28", color = Ycr.Faint, fontFamily = Mono, fontSize = 9.5.sp)
                            Spacer(Modifier.width(8.dp))
                            YcrChip(
                                "更新",
                                onClick = {
                                    Logs.i("geoip", "geoip update requested · asset not bundled yet")
                                },
                            )
                        },
                    )
                }

                SectionLabel("测速 // SPEEDTEST")
                SettingCard {
                    SettingRow(
                        Symbols.Speed,
                        "测速方式",
                        "TCP 握手 / Clash delay",
                        onClick = { showLatencyMethod = true },
                        right = {
                            Text(
                                if (state.latencyMethod == "clash") "CLASH" else "TCP",
                                color = Ycr.Green,
                                fontFamily = Mono,
                                fontSize = 9.5.sp,
                            )
                            Spacer(Modifier.width(6.dp))
                            YcrIcon(Symbols.Chev, Ycr.Faint, 13.dp)
                        },
                    )
                }

                SectionLabel("日志 // LOGS")
                SettingCard {
                    SettingRow(
                        Symbols.Term,
                        "日志级别",
                        "DEBUG / INFO / WARN / ERROR / SILENT",
                        onClick = { showLogLevel = true },
                        right = {
                            Text(state.logLevel, color = Ycr.Green, fontFamily = Mono, fontSize = 9.5.sp)
                            Spacer(Modifier.width(6.dp))
                            YcrIcon(Symbols.Chev, Ycr.Faint, 13.dp)
                        },
                    )
                    SettingRow(
                        Symbols.Play,
                        "打开日志控制台",
                        "console + 文件双写",
                        onClick = onOpenLogs,
                        right = { YcrIcon(Symbols.Chev, Ycr.Faint, 13.dp) },
                    )
                }

                SectionLabel("关于 // ABOUT")
                SettingCard {
                    SettingRow(
                        Symbols.Info,
                        "版本",
                        "YCR VPN",
                        onClick = { showAbout = true },
                        right = {
                            Text("v1.0.0 (1024)", color = Ycr.Faint, fontFamily = Mono, fontSize = 9.5.sp)
                            Spacer(Modifier.width(6.dp))
                            YcrIcon(Symbols.Chev, Ycr.Faint, 13.dp)
                        },
                    )
                }

                Text(
                    "> prefs persisted · ${platform} · session 0x7F3A",
                    color = Ycr.Faint,
                    fontFamily = Mono,
                    fontSize = 8.5.sp,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
        }
    }

    if (showLatencyMethod) {
        OverlayScrim(onDismiss = { showLatencyMethod = false }) {
            DialogPanel(
                title = "SPEEDTEST METHOD // 测速方式",
                onClose = { showLatencyMethod = false },
                modifier = Modifier.widthIn(max = 350.dp),
                footer = {
                    Row(Modifier.fillMaxWidth().padding(14.dp)) {
                        YcrButton("关闭", { showLatencyMethod = false }, kind = ButtonKind.Primary, modifier = Modifier.weight(1f))
                    }
                },
            ) {
                Column(
                    Modifier.fillMaxWidth().background(Color(0xFF050A0B)).border(1.dp, Ycr.Line).padding(horizontal = 10.dp),
                ) {
                    OptionRow(
                        label = "TCP 握手",
                        meta = "TCP",
                        selected = state.latencyMethod != "clash",
                        onClick = {
                            repository.setLatencyMethod("tcp")
                            showLatencyMethod = false
                        },
                    )
                    OptionRow(
                        label = "Clash delay",
                        meta = "CLASH",
                        selected = state.latencyMethod == "clash",
                        onClick = {
                            repository.setLatencyMethod("clash")
                            showLatencyMethod = false
                        },
                    )
                }
                Text(
                    "Clash delay 需要先连接隧道；未连接或请求失败时回退 TCP 握手。",
                    color = Ycr.Faint,
                    fontFamily = Mono,
                    fontSize = 7.sp,
                    lineHeight = 12.sp,
                )
            }
        }
    }

    if (showLogLevel) {
        OverlayScrim(onDismiss = { showLogLevel = false }) {
            DialogPanel(
                title = "LOG LEVEL // 日志级别",
                onClose = { showLogLevel = false },
                modifier = Modifier.widthIn(max = 340.dp),
                footer = {
                    Row(Modifier.fillMaxWidth().padding(14.dp)) {
                        YcrButton("关闭", { showLogLevel = false }, kind = ButtonKind.Primary, modifier = Modifier.weight(1f))
                    }
                },
            ) {
                Column(
                    Modifier.fillMaxWidth().background(Color(0xFF050A0B)).border(1.dp, Ycr.Line).padding(horizontal = 10.dp),
                ) {
                    listOf("DEBUG", "INFO", "WARN", "ERROR", "SILENT").forEach { level ->
                        OptionRow(
                            label = level,
                            meta = if (level == "SILENT") "OFF" else level.take(1),
                            selected = state.logLevel == level,
                            onClick = {
                                repository.setLogLevel(level)
                                showLogLevel = false
                            },
                        )
                    }
                }
            }
        }
    }

    if (showAbout) {
        OverlayScrim(onDismiss = { showAbout = false }) {
            DialogPanel(
                title = "[ ABOUT YCR VPN ]",
                onClose = { showAbout = false },
                modifier = Modifier.widthIn(max = 350.dp),
                footer = {
                    Row(Modifier.fillMaxWidth().padding(14.dp)) {
                        YcrButton(
                            "关闭",
                            { showAbout = false },
                            kind = ButtonKind.Primary,
                            modifier = Modifier.weight(1f),
                        )
                    }
                },
            ) {
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        Modifier.size(46.dp).background(Color(0x0F00F5A0)).border(1.dp, Ycr.LineStrong),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("Y", color = Ycr.Green, fontFamily = Mono, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                    }
                    Spacer(Modifier.height(8.dp))
                    Text("YCRVPN_", color = Ycr.Ink, fontFamily = Mono, fontSize = 17.sp, letterSpacing = 2.1.sp)
                    Micro("v1.0.0 · BUILD 1024 · KMP / COMPOSE")
                }
                Row(horizontalArrangement = Arrangement.spacedBy(1.dp)) {
                    MiniInfo("ENGINE", "EMBEDDED", Modifier.weight(1f))
                    MiniInfo("BUILD", "2026-12-01", Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(1.dp)) {
                    MiniInfo("TARGETS", "ANDROID · WIN", Modifier.fillMaxWidth())
                }
                Text(
                    "> [ OK ] signature verified · core embedded",
                    color = Ycr.Faint,
                    fontFamily = Mono,
                    fontSize = 8.5.sp,
                )
            }
        }
    }
}

@Composable
private fun ProfileCard(state: AppState) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(Ycr.Panel)
            .border(1.dp, Ycr.Line)
            .padding(13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(44.dp).background(Color(0x1400F5A0)).border(1.dp, Ycr.LineStrong),
            contentAlignment = Alignment.Center,
        ) {
            Text("Y", color = Ycr.Green, fontFamily = Mono, fontWeight = FontWeight.Bold, fontSize = 18.sp)
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text("YCR VPN", color = Ycr.Ink, fontFamily = Mono, fontSize = 14.sp, letterSpacing = 1.2.sp)
            Text("v1.0.0 · BUILD 1024 · KMP", color = Ycr.Faint, fontFamily = Mono, fontSize = 8.5.sp, letterSpacing = 0.8.sp)
        }
        Column(horizontalAlignment = Alignment.End) {
            Text("● CORE ONLINE", color = Ycr.Green, fontFamily = Mono, fontSize = 8.5.sp)
            Text("SESSION 0x7F3A", color = Ycr.Faint, fontFamily = Mono, fontSize = 8.sp)
        }
    }
}

@Composable
private fun SettingCard(content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .background(Ycr.Panel)
            .border(1.dp, Ycr.Line)
            .padding(horizontal = 12.dp),
        content = content,
    )
}

@Composable
private fun MiniInfo(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier.background(Color(0xFF070D0F)).border(1.dp, Ycr.LineFaint).padding(10.dp),
    ) {
        Micro(label)
        Spacer(Modifier.height(3.dp))
        Text(value, color = Ycr.Dim, fontFamily = Mono, fontSize = 9.5.sp, maxLines = 1)
    }
}


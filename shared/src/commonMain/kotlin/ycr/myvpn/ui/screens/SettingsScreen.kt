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
import ycr.myvpn.ui.components.platformLabel
import ycr.myvpn.ui.components.YcrIcon
import ycr.myvpn.ui.components.YcrSwitch
import ycr.myvpn.ui.theme.Mono
import ycr.myvpn.ui.theme.Ycr
import ycr.myvpn.ui.theme.YcrType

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
) {
    val platform = platformName()
    var showLogLevel by remember { mutableStateOf(false) }
    var showLatencyMethod by remember { mutableStateOf(false) }
    var showAbout by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize()) {
        ScreenHeader(
            title = "设置",
            subtitle = "v1.0.0 · ${platformLabel(platform)}",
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

                SectionLabel("网络")
                SettingCard {
                    if (platform == "WINDOWS" || platform == "MACOS") {
                        SettingRow(
                            Symbols.Globe,
                            "系统代理",
                            "退出或崩溃时自动还原系统代理",
                            right = {
                                YcrSwitch(state.systemProxy, onCheckedChange = onSystemProxy)
                            },
                        )
                    }
                    SettingRow(
                        Symbols.Power,
                        "启动时自动连接",
                        "打开应用时自动连接当前订阅",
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
                                    "${state.perAppPackages.size} 个应用",
                                    color = Ycr.Green,
                                    style = YcrType.Caption,
                                    fontWeight = FontWeight.Medium,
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
                                if (state.dnsOverride.enabled) "已开启" else "已关闭",
                                color = if (state.dnsOverride.enabled) Ycr.Green else Ycr.Faint,
                                style = YcrType.Caption,
                                fontWeight = FontWeight.Medium,
                            )
                            Spacer(Modifier.width(6.dp))
                            YcrIcon(Symbols.Chev, Ycr.Faint, 13.dp)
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

                SectionLabel("路由")
                SettingCard {
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        YcrIcon(Symbols.Globe, Ycr.Faint, 15.dp)
                        Spacer(Modifier.width(10.dp))
                        Text("代理模式", color = Ycr.Ink, style = YcrType.ItemTitle)
                        Spacer(Modifier.weight(1f))
                        Segmented(
                            options = listOf("规则分流" to null, "全局代理" to null),
                            selectedIndex = if (state.mode == "rule") 0 else 1,
                            onSelect = { onModeChange(it == 0) },
                            modifier = Modifier.width(168.dp),
                            compact = true,
                        )
                    }
                    SettingRow(
                        Symbols.Shield,
                        "GeoIP 规则库",
                        "按 IP 归属地分流",
                        right = {
                            Text("2026-11-28", color = Ycr.Faint, style = YcrType.MonoCaption)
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

                SectionLabel("测速")
                SettingCard {
                    SettingRow(
                        Symbols.Speed,
                        "测速方式",
                        "TCP 握手 / Clash delay",
                        onClick = { showLatencyMethod = true },
                        right = {
                            Text(
                                if (state.latencyMethod == "clash") "Clash" else "TCP",
                                color = Ycr.Green,
                                style = YcrType.Caption,
                                fontWeight = FontWeight.Medium,
                            )
                            Spacer(Modifier.width(6.dp))
                            YcrIcon(Symbols.Chev, Ycr.Faint, 13.dp)
                        },
                    )
                }

                SectionLabel("日志")
                SettingCard {
                    SettingRow(
                        Symbols.Term,
                        "日志级别",
                        "DEBUG / INFO / WARN / ERROR / SILENT",
                        onClick = { showLogLevel = true },
                        right = {
                            Text(state.logLevel, color = Ycr.Green, style = YcrType.MonoCaption, fontWeight = FontWeight.Medium)
                            Spacer(Modifier.width(6.dp))
                            YcrIcon(Symbols.Chev, Ycr.Faint, 13.dp)
                        },
                    )
                    SettingRow(
                        Symbols.Play,
                        "打开日志控制台",
                        "实时查看并导出日志",
                        onClick = onOpenLogs,
                        right = { YcrIcon(Symbols.Chev, Ycr.Faint, 13.dp) },
                    )
                }

                SectionLabel("关于")
                SettingCard {
                    SettingRow(
                        Symbols.Info,
                        "版本",
                        "YCR VPN",
                        onClick = { showAbout = true },
                        right = {
                            Text("v1.0.0 (1024)", color = Ycr.Faint, style = YcrType.MonoCaption)
                            Spacer(Modifier.width(6.dp))
                            YcrIcon(Symbols.Chev, Ycr.Faint, 13.dp)
                        },
                    )
                }

                Text(
                    "设置保存在本地 · ${platformLabel(platform)} · v1.0.0",
                    color = Ycr.Faint,
                    style = YcrType.Caption,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
        }
    }

    if (showLatencyMethod) {
        OverlayScrim(onDismiss = { showLatencyMethod = false }) {
            DialogPanel(
                title = "测速方式",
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
                    style = YcrType.Caption,
                )
            }
        }
    }

    if (showLogLevel) {
        OverlayScrim(onDismiss = { showLogLevel = false }) {
            DialogPanel(
                title = "日志级别",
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
                            meta = when (level) {
                                "DEBUG" -> "调试"
                                "INFO" -> "信息"
                                "WARN" -> "警告"
                                "ERROR" -> "错误"
                                else -> "关闭"
                            },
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
                title = "关于",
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
                    Micro("v1.0.0 · 构建 1024 · KMP / Compose")
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MiniInfo("核心", "内核内置", Modifier.weight(1f))
                    MiniInfo("构建日期", "2026-12-01", Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MiniInfo("支持平台", "Android · Windows", Modifier.fillMaxWidth())
                }
                Text(
                    "本地优先的 Clash 兼容代理客户端。",
                    color = Ycr.Faint,
                    style = YcrType.Caption,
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
            Modifier.size(44.dp).background(Ycr.SelectedBg).border(1.dp, Ycr.SelectedBorder),
            contentAlignment = Alignment.Center,
        ) {
            Text("Y", color = Ycr.Green, fontFamily = Mono, fontWeight = FontWeight.Bold, fontSize = 18.sp)
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text("YCR VPN", color = Ycr.Ink, style = YcrType.MonoTitle)
            Spacer(Modifier.height(2.dp))
            Text("v1.0.0 · 构建 1024 · KMP", color = Ycr.Faint, style = YcrType.Caption)
        }
        Text("● 核心在线", color = Ycr.Green, style = YcrType.Label, fontWeight = FontWeight.Medium)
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
        Spacer(Modifier.height(4.dp))
        Text(value, color = Ycr.Ink, style = YcrType.MonoSmall, maxLines = 1)
    }
}


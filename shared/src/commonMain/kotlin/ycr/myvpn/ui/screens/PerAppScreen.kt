package ycr.myvpn.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import ycr.myvpn.core.AppState
import ycr.myvpn.platform.InstalledApp
import ycr.myvpn.platform.installedApps
import ycr.myvpn.platform.platformName
import ycr.myvpn.ui.Symbols
import ycr.myvpn.ui.components.AppCard
import ycr.myvpn.ui.components.ButtonKind
import ycr.myvpn.ui.components.Micro
import ycr.myvpn.ui.components.NoticeCard
import ycr.myvpn.ui.components.ScreenHeader
import ycr.myvpn.ui.components.Segmented
import ycr.myvpn.ui.components.YcrButton
import ycr.myvpn.ui.components.YcrIcon
import ycr.myvpn.ui.components.YcrIconButton
import ycr.myvpn.ui.components.YcrSwitch
import ycr.myvpn.ui.theme.Mono
import ycr.myvpn.ui.theme.Ycr
import ycr.myvpn.ui.theme.YcrType

private val appColors = listOf(
    Color(0xFFFF3B30), Color(0xFF41E6FF), Color(0xFFFF2E4D), Color(0xFFFF6699),
    Color(0xFF41B4FF), Color(0xFF1ED760), Color(0xFF00C853), Color(0xFF1677FF),
    Color(0xFFD0D7DE), Color(0xFFFFB020), Color(0xFFB388FF),
)

@Composable
fun PerAppScreen(
    state: AppState,
    onSave: (String, List<String>) -> Unit,
    onBack: () -> Unit,
    wide: Boolean,
) {
    val platform = platformName()
    var apps by remember { mutableStateOf<List<InstalledApp>>(emptyList()) }
    var loading by remember { mutableStateOf(platform == "ANDROID") }
    var query by rememberSaveable { mutableStateOf("") }
    var mode by rememberSaveable { mutableStateOf(state.perAppMode) }
    var selected by remember { mutableStateOf(state.perAppPackages.toSet()) }
    var showSystemApps by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        if (platform == "ANDROID") {
            apps = withContext(Dispatchers.IO) {
                runCatching { installedApps() }.getOrDefault(emptyList())
            }
            loading = false
        }
    }

    val visible = apps.filter { app ->
        (showSystemApps || !app.isSystem) &&
            (query.isBlank() ||
                app.label.contains(query, ignoreCase = true) ||
                app.packageName.contains(query, ignoreCase = true))
    }
    val visibleSelected = visible.count { selected.contains(it.packageName) }

    fun saveAndExit() {
        onSave(mode, selected.toList())
        onBack()
    }

    Column(Modifier.fillMaxSize()) {
        ScreenHeader(
            title = "应用分流",
            subtitle = "选择哪些应用走 VPN",
            onBack = onBack,
            actions = {
                if (platform == "ANDROID") {
                    YcrButton(
                        "保存",
                        { saveAndExit() },
                        kind = ButtonKind.Primary,
                        icon = Symbols.Check,
                        compact = true,
                    )
                }
            },
        )
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            Column(
                Modifier
                    .widthIn(max = 820.dp)
                    .fillMaxWidth()
                    .fillMaxHeight()
                    .padding(if (wide) 20.dp else 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (platform != "ANDROID") {
                    NoticeCard("分应用代理仅 Android 支持；Windows 端使用系统代理。")
                    Spacer(Modifier.height(10.dp))
                    YcrButton("返回", onBack, kind = ButtonKind.Ghost, icon = Symbols.Back)
                    return@Column
                }
                SearchBar(query) { query = it }
                Segmented(
                    options = listOf("仅代理选中" to "选中应用走代理", "绕过选中" to "选中应用直连"),
                    selectedIndex = if (mode == "allow") 0 else 1,
                    onSelect = { mode = if (it == 0) "allow" else "deny" },
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            "显示系统应用",
                            color = Ycr.Ink,
                            style = YcrType.ItemTitle,
                        )
                        Text(
                            "包含系统预装应用",
                            color = Ycr.Faint,
                            style = YcrType.Caption,
                        )
                    }
                    YcrSwitch(showSystemApps, onCheckedChange = { showSystemApps = it })
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Micro(
                        if (mode == "allow" && selected.isEmpty()) {
                            "未选择应用时全局走 VPN"
                        } else {
                            "代理 $visibleSelected · 直连 ${(visible.size - visibleSelected).coerceAtLeast(0)}"
                        },
                    )
                    Text(
                        "保存后生效",
                        color = Ycr.Amber,
                        style = YcrType.Caption,
                    )
                }
                AppCard(Modifier.fillMaxWidth().weight(1f), padding = 0.dp) {
                    when {
                        loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text("正在加载应用…", color = Ycr.Faint, style = YcrType.BodySmall)
                        }
                        visible.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text("没有匹配的应用", color = Ycr.Faint, style = YcrType.BodySmall)
                        }
                        else -> LazyColumn(Modifier.fillMaxSize()) {
                            items(visible, key = { it.packageName }) { app ->
                                AppRow(
                                    app = app,
                                    checked = selected.contains(app.packageName),
                                    onToggle = {
                                        selected = if (selected.contains(app.packageName)) {
                                            selected - app.packageName
                                        } else {
                                            selected + app.packageName
                                        }
                                    },
                                )
                            }
                        }
                    }
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Micro("已选 ${selected.size} 个应用 · 其余走直连")
                    Spacer(Modifier.weight(1f))
                    Micro(if (showSystemApps) "已显示系统应用" else "已隐藏系统应用")
                }
                Text(
                    "白名单模式调用 addAllowedApplication，黑名单模式调用 addDisallowedApplication。",
                    color = Ycr.Faint,
                    style = YcrType.Caption,
                )
            }
        }
    }
}

@Composable
private fun SearchBar(query: String, onChange: (String) -> Unit) {
    val state = rememberTextFieldState(query)
    LaunchedEffect(state) {
        snapshotFlow { state.text.toString() }.collect { if (it != query) onChange(it) }
    }
    LaunchedEffect(query) {
        if (query != state.text.toString()) state.setTextAndPlaceCursorAtEnd(query)
    }
    Row(
        Modifier
            .fillMaxWidth()
            .height(38.dp)
            .background(Color(0xFF050A0B))
            .border(1.dp, Ycr.Line)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        YcrIcon(Symbols.Search, Ycr.Faint, 14.dp)
        Spacer(Modifier.width(8.dp))
        BasicTextField(
            state = state,
            lineLimits = TextFieldLineLimits.SingleLine,
            textStyle = YcrType.ItemTitle.copy(color = Ycr.Ink),
            cursorBrush = SolidColor(Ycr.Green),
            modifier = Modifier.weight(1f),
            decorator = { inner ->
                if (state.text.isEmpty()) {
                    Text(
                        "搜索应用名称或包名…",
                        color = Ycr.Faint,
                        style = YcrType.ItemTitle,
                    )
                }
                inner()
            },
        )
        if (state.text.isNotEmpty()) {
            Spacer(Modifier.width(6.dp))
            YcrIconButton(Symbols.Close, { state.clearText() }, tint = Ycr.Faint)
        }
    }
}

@Composable
private fun AppRow(app: InstalledApp, checked: Boolean, onToggle: () -> Unit) {
    val fallbackColor = appColors[(app.packageName.hashCode() and 0x7FFFFFFF) % appColors.size]
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onToggle)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(36.dp)
                .background(Color(0x0A00F5A0))
                .border(1.dp, Ycr.Line),
            contentAlignment = Alignment.Center,
        ) {
            if (app.icon != null) {
                Image(
                    bitmap = app.icon,
                    contentDescription = null,
                    modifier = Modifier.size(32.dp).clip(RoundedCornerShape(4.dp)),
                )
            } else {
                Box(
                    Modifier.size(30.dp).background(fallbackColor),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        app.label.take(1).uppercase(),
                        color = Color(0xFF02110C),
                        fontFamily = Mono,
                        fontSize = 11.sp,
                    )
                }
            }
        }
        Spacer(Modifier.width(11.dp))
        Column(Modifier.weight(1f)) {
            Text(
                app.label,
                color = Ycr.Ink,
                style = YcrType.ItemTitle,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    app.packageName,
                    color = Ycr.Faint,
                    style = YcrType.MonoTag,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (app.isSystem) {
                    Spacer(Modifier.width(6.dp))
                    Micro("系统", color = Ycr.Amber)
                }
            }
        }
        Spacer(Modifier.width(8.dp))
        YcrSwitch(checked = checked, onCheckedChange = { onToggle() })
    }
}

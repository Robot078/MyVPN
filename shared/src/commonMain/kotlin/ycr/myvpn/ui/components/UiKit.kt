package ycr.myvpn.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import ycr.myvpn.core.TrafficSample
import ycr.myvpn.platform.formatClock
import ycr.myvpn.platform.nowMillis
import ycr.myvpn.ui.Symbols
import ycr.myvpn.ui.theme.Mono
import ycr.myvpn.ui.theme.Sans
import ycr.myvpn.ui.theme.Ycr
import ycr.myvpn.ui.theme.YcrType
import kotlin.math.roundToInt

/* ------------------------------------------------------------------ */
/* background                                                          */
/* ------------------------------------------------------------------ */

@Composable
fun HackingBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        modifier
            .fillMaxSize()
            .background(Ycr.Bg)
            .drawWithCache {
                val grid = Color(0x0B00F5A0)
                val step = 56.dp.toPx()
                val scan = Color(0x08FFFFFF)
                onDrawBehind {
                    drawRect(
                        Brush.radialGradient(
                            colors = listOf(Color(0x1400F5A0), Color.Transparent),
                            center = Offset(size.width * 0.18f, 0f),
                            radius = size.width * 0.85f,
                        ),
                    )
                    var x = 0f
                    while (x <= size.width) {
                        drawLine(grid, Offset(x, 0f), Offset(x, size.height), 1f)
                        x += step
                    }
                    var y = 0f
                    while (y <= size.height) {
                        drawLine(grid, Offset(0f, y), Offset(size.width, y), 1f)
                        y += step
                    }
                    var sy = 0f
                    while (sy <= size.height) {
                        drawLine(scan, Offset(0f, sy), Offset(size.width, sy), 1f)
                        sy += 4f
                    }
                }
            },
        content = content,
    )
}

/* ------------------------------------------------------------------ */
/* atoms                                                               */
/* ------------------------------------------------------------------ */

@Composable
fun AppCard(
    modifier: Modifier = Modifier,
    padding: Dp = 12.dp,
    borderColor: Color = Ycr.Line,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier
            .background(Ycr.Panel)
            .border(1.dp, borderColor)
            .padding(padding),
        content = content,
    )
}

@Composable
fun Micro(text: String, modifier: Modifier = Modifier, color: Color = Ycr.Faint) {
    Text(
        text = text,
        modifier = modifier,
        color = color,
        style = YcrType.Label,
        maxLines = 1,
    )
}

@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        modifier = modifier,
        color = Ycr.Dim,
        style = YcrType.SectionTitle,
    )
}

@Composable
fun YcrIcon(
    icon: DrawableResource,
    tint: Color,
    size: Dp = 16.dp,
    modifier: Modifier = Modifier,
) {
    Icon(
        painter = painterResource(icon),
        contentDescription = null,
        tint = tint,
        modifier = modifier.size(size),
    )
}

@Composable
fun YcrIconButton(
    icon: DrawableResource,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = Ycr.Dim,
    active: Boolean = false,
    danger: Boolean = false,
    enabled: Boolean = true,
    touchTarget: Dp = 28.dp,
    iconRotation: Float = 0f,
) {
    val border = when {
        danger -> Ycr.Red.copy(alpha = 0.6f)
        active -> Ycr.SelectedBorder
        else -> Ycr.Line
    }
    val bg = when {
        danger -> Ycr.Red.copy(alpha = 0.10f)
        active -> Ycr.SelectedBg
        else -> Ycr.Panel2
    }
    Box(
        modifier
            .size(touchTarget.coerceAtLeast(28.dp))
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .size(28.dp)
                .background(bg)
                .border(1.dp, border),
            contentAlignment = Alignment.Center,
        ) {
            YcrIcon(icon, if (!enabled) Ycr.Muted else if (danger) Ycr.Red else tint, 15.dp, Modifier.rotate(iconRotation))
        }
    }
}

enum class ButtonKind { Primary, Ghost, Danger }

@Composable
fun YcrButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    kind: ButtonKind = ButtonKind.Ghost,
    icon: DrawableResource? = null,
    enabled: Boolean = true,
    compact: Boolean = false,
) {
    val bg = when {
        !enabled -> Ycr.Panel2
        kind == ButtonKind.Primary -> Ycr.Green
        kind == ButtonKind.Danger -> Ycr.Red.copy(alpha = 0.12f)
        else -> Color.Transparent
    }
    val fg = when {
        !enabled -> Ycr.Muted
        kind == ButtonKind.Primary -> Color(0xFF02140D)
        kind == ButtonKind.Danger -> Ycr.Red
        else -> Ycr.Dim
    }
    val border = when {
        !enabled -> Ycr.Line
        kind == ButtonKind.Primary -> Ycr.Green
        kind == ButtonKind.Danger -> Ycr.Red.copy(alpha = 0.55f)
        else -> Ycr.Line
    }
    Row(
        modifier
            .height(if (compact) 36.dp else 42.dp)
            .background(bg, RoundedCornerShape(2.dp))
            .border(1.dp, border, RoundedCornerShape(2.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = if (compact) 12.dp else 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (icon != null) {
            YcrIcon(icon, fg, if (compact) 14.dp else 15.dp)
            Spacer(Modifier.width(7.dp))
        }
        Text(
            text = text,
            color = fg,
            style = if (compact) YcrType.ButtonCompact else YcrType.Button,
            fontWeight = if (kind == ButtonKind.Primary && enabled) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1,
        )
    }
}

@Composable
fun YcrChip(
    text: String,
    selected: Boolean = false,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    accent: Color = Ycr.Green,
) {
    val bg = if (selected) accent.copy(alpha = 0.16f) else Ycr.Panel2
    val border = if (selected) accent.copy(alpha = 0.65f) else Ycr.Line
    val color = if (selected) accent else Ycr.Dim
    val click = if (onClick == null) Modifier else Modifier.clickable(onClick = onClick)
    Row(
        modifier
            .height(28.dp)
            .background(bg, RoundedCornerShape(2.dp))
            .border(1.dp, border, RoundedCornerShape(2.dp))
            .then(click)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = text,
            color = color,
            style = YcrType.Label,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun YcrSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier
            .width(40.dp)
            .height(22.dp)
            .background(if (checked) Ycr.Green.copy(alpha = 0.22f) else Ycr.Field)
            .border(1.dp, if (checked) Ycr.Green else Ycr.Line)
            .clickable { onCheckedChange(!checked) }
            .padding(3.dp),
    ) {
        Box(
            Modifier
                .align(if (checked) Alignment.CenterEnd else Alignment.CenterStart)
                .width(14.dp)
                .fillMaxHeight()
                .background(if (checked) Ycr.Green else Ycr.Faint),
        )
    }
}

@Composable
fun Segmented(
    options: List<Pair<String, String?>>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
) {
    Row(
        modifier
            .background(Ycr.Field, RoundedCornerShape(2.dp))
            .border(1.dp, Ycr.Line)
            .padding(3.dp),
    ) {
        options.forEachIndexed { index, (label, sub) ->
            val selected = index == selectedIndex
            Column(
                Modifier
                    .weight(1f)
                    .background(if (selected) Ycr.SelectedBg else Color.Transparent)
                    .border(
                        1.dp,
                        if (selected) Ycr.SelectedBorder else Color.Transparent,
                    )
                    .clickable { onSelect(index) }
                    .padding(vertical = if (compact) 6.dp else 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    label,
                    color = if (selected) Ycr.Green else Ycr.Dim,
                    style = if (compact) YcrType.ButtonCompact else YcrType.ItemTitle,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    maxLines = 1,
                )
                if (sub != null) {
                    Text(
                        sub,
                        color = if (selected) Ycr.Dim else Ycr.Faint,
                        style = YcrType.Caption,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
fun KeyValue(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier
            .background(Ycr.Panel2)
            .border(1.dp, Ycr.LineFaint)
            .padding(horizontal = 10.dp, vertical = 8.dp),
    ) {
        Micro(label)
        Spacer(Modifier.height(4.dp))
        Text(
            value,
            color = Ycr.Ink,
            style = YcrType.MonoValue,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/* ------------------------------------------------------------------ */
/* header                                                              */
/* ------------------------------------------------------------------ */

@Composable
fun ScreenHeader(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    Row(
        modifier
            .fillMaxWidth()
            .height(60.dp)
            .background(Ycr.Panel)
            .border(1.dp, Ycr.LineFaint)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) {
            YcrIconButton(Symbols.Back, onBack, tint = Ycr.Dim)
            Spacer(Modifier.width(10.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(
                title,
                color = Ycr.Ink,
                style = YcrType.ScreenTitle,
                maxLines = 1,
            )
            Text(
                subtitle,
                color = Ycr.Faint,
                style = YcrType.ScreenSubtitle,
                maxLines = 1,
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            actions()
        }
    }
}

@Composable
fun BrandWordmark(modifier: Modifier = Modifier, size: Int = 17) {
    Text(
        text = "YCRVPN_",
        modifier = modifier,
        color = Ycr.Ink,
        fontFamily = Mono,
        fontWeight = FontWeight.Bold,
        fontSize = size.sp,
        letterSpacing = 2.5.sp,
    )
}

/* ------------------------------------------------------------------ */
/* navigation                                                          */
/* ------------------------------------------------------------------ */

enum class NavItem(val route: String, val label: String, val icon: DrawableResource) {
    Home("home", "首页", Symbols.Home),
    Nodes("nodes", "节点", Symbols.Dns),
    Feeds("feeds", "订阅", Symbols.Cloud),
    Logs("logs", "日志", Symbols.Term),
    Settings("settings", "设置", Symbols.Tune),
}

@Composable
fun BottomNavBar(
    current: String,
    onSelect: (NavItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier
            .fillMaxWidth()
            .height(68.dp)
            .background(Ycr.Panel)
            .border(1.dp, Ycr.LineFaint)
            .padding(horizontal = 4.dp),
    ) {
        listOf(NavItem.Home, NavItem.Nodes, NavItem.Feeds, NavItem.Settings).forEach { item ->
            val active = current == item.route
            Column(
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clickable { onSelect(item) },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Box(Modifier.height(2.dp).width(34.dp).background(if (active) Ycr.Green else Color.Transparent))
                Spacer(Modifier.height(7.dp))
                YcrIcon(item.icon, if (active) Ycr.Green else Ycr.Faint, 21.dp)
                Spacer(Modifier.height(4.dp))
                Text(
                    item.label,
                    color = if (active) Ycr.Green else Ycr.Faint,
                    style = YcrType.Label,
                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                )
            }
        }
    }
}

@Composable
fun RailNav(
    current: String,
    onSelect: (NavItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier
            .width(62.dp)
            .fillMaxHeight()
            .background(Color(0xFF070C0E))
            .border(1.dp, Ycr.LineFaint)
            .padding(vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        listOf(NavItem.Home, NavItem.Nodes, NavItem.Feeds, NavItem.Settings).forEach { item ->
            val active = current == item.route
            Box(
                Modifier
                    .size(44.dp)
                    .background(if (active) Ycr.SelectedBg else Color.Transparent)
                    .border(1.dp, if (active) Ycr.SelectedBorder else Color.Transparent)
                    .clickable { onSelect(item) },
                contentAlignment = Alignment.Center,
            ) {
                YcrIcon(item.icon, if (active) Ycr.Green else Ycr.Dim, 20.dp)
            }
        }
        Spacer(Modifier.weight(1f))
        Text(
            "YCR",
            color = Ycr.Muted,
            style = YcrType.MonoTag,
        )
    }
}

@Composable
fun SideNav(
    current: String,
    onSelect: (NavItem) -> Unit,
    platform: String,
    systemProxy: Boolean,
    onSystemProxy: (Boolean) -> Unit,
    tunnelConnected: Boolean,
    mode: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier
            .width(220.dp)
            .fillMaxHeight()
            .background(Color(0xFF070C0E))
            .border(1.dp, Ycr.LineFaint)
            .padding(horizontal = 12.dp, vertical = 18.dp),
    ) {
        BrandWordmark(Modifier.padding(horizontal = 12.dp), 16)
        Text(
            "本地代理控制台",
            color = Ycr.Faint,
            style = YcrType.Caption,
            modifier = Modifier.padding(start = 12.dp, top = 5.dp, bottom = 18.dp),
        )
        listOf(NavItem.Home, NavItem.Nodes, NavItem.Feeds, NavItem.Logs, NavItem.Settings).forEach { item ->
            val active = current == item.route
            Row(
                Modifier
                    .fillMaxWidth()
                    .height(40.dp)
                    .background(if (active) Ycr.SelectedBg else Color.Transparent)
                    .border(1.dp, if (active) Ycr.SelectedBorder else Color.Transparent)
                    .clickable { onSelect(item) }
                    .padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                YcrIcon(item.icon, if (active) Ycr.Green else Ycr.Dim, 17.dp)
                Spacer(Modifier.width(10.dp))
                Text(
                    item.label,
                    color = if (active) Ycr.Green else Ycr.Dim,
                    style = YcrType.ItemTitle,
                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    "0${item.ordinal + 1}",
                    color = if (active) Ycr.Green else Ycr.Muted,
                    style = YcrType.MonoTag,
                )
            }
            Spacer(Modifier.height(4.dp))
        }
        Spacer(Modifier.weight(1f))
        Column(
            Modifier
                .fillMaxWidth()
                .background(Ycr.Panel2)
                .border(1.dp, Ycr.Line)
                .padding(12.dp),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Micro("系统代理", Modifier.weight(1f), color = Ycr.Dim)
                YcrSwitch(systemProxy, onSystemProxy)
            }
            Spacer(Modifier.height(10.dp))
            Box(Modifier.fillMaxWidth().height(1.dp).background(Ycr.LineFaint))
            Spacer(Modifier.height(10.dp))
            SideStat("平台", platformLabel(platform))
            SideStat("分流", if (mode == "rule") "规则" else "全局")
            SideStat("隧道", if (tunnelConnected) "已连接" else "未连接", accent = tunnelConnected)
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(6.dp).background(
                        if (tunnelConnected) Ycr.Green else Ycr.Faint,
                        androidx.compose.foundation.shape.CircleShape,
                    ),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    if (tunnelConnected) "核心在线" else "核心离线",
                    color = if (tunnelConnected) Ycr.Green else Ycr.Faint,
                    style = YcrType.Caption,
                )
            }
        }
    }
}

@Composable
private fun SideStat(label: String, value: String, accent: Boolean = false) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Micro(label, color = Ycr.Faint)
        Text(
            value,
            color = if (accent) Ycr.Green else Ycr.Dim,
            style = YcrType.MonoSmall,
        )
    }
}

/* ------------------------------------------------------------------ */
/* telemetry                                                           */
/* ------------------------------------------------------------------ */

private const val TRAFFIC_WINDOW = 60

/**
 * 双线流量曲线：绿色为下载速率、青色为上传速率，窗口为最近 [TRAFFIC_WINDOW] 秒。
 * 纵轴按窗口内峰值自动取整缩放，避免空闲时曲线被噪声放大。
 */
@Composable
fun TrafficChart(
    samples: List<TrafficSample>,
    connected: Boolean,
    modifier: Modifier = Modifier,
) {
    val downColor = Ycr.Green
    val upColor = Ycr.Cyan
    Canvas(modifier) {
        val grid = Ycr.LineFaint
        for (index in 1..3) {
            val y = size.height * index / 4f
            drawLine(grid, Offset(0f, y), Offset(size.width, y), 1f)
        }
        val count = samples.size
        if (count < 2) return@Canvas

        val peak = maxOf(samples.maxOf { it.download }, samples.maxOf { it.upload }, 1.0)
        val scale = niceCeiling(peak)
        val slots = maxOf(TRAFFIC_WINDOW - 1, count - 1)
        val step = size.width / slots

        fun xOf(index: Int): Float = size.width - (count - 1 - index) * step
        fun yOf(value: Double): Float =
            size.height - (value / scale).coerceIn(0.0, 1.0).toFloat() * size.height

        fun lineOf(pick: (TrafficSample) -> Double): Path {
            val path = Path()
            samples.forEachIndexed { index, sample ->
                val x = xOf(index)
                val y = yOf(pick(sample))
                if (index == 0) {
                    path.moveTo(x, y)
                } else {
                    val previousY = yOf(pick(samples[index - 1]))
                    val midX = (xOf(index - 1) + x) / 2f
                    path.cubicTo(midX, previousY, midX, y, x, y)
                }
            }
            return path
        }

        fun areaOf(line: Path): Path = Path().apply {
            addPath(line)
            lineTo(size.width, size.height)
            lineTo(xOf(0), size.height)
            close()
        }

        // 断开连接后保留上一次曲线，但整体压暗，表示不是实时数据
        val visibility = if (connected) 1f else 0.45f
        val upLine = lineOf { it.upload }
        drawPath(
            areaOf(upLine),
            Brush.verticalGradient(
                listOf(upColor.copy(alpha = 0.18f * visibility), Color.Transparent),
                0f,
                size.height,
            ),
        )
        drawPath(upLine, upColor.copy(alpha = 0.75f * visibility), style = Stroke(width = 1.3.dp.toPx()))

        val downLine = lineOf { it.download }
        drawPath(
            areaOf(downLine),
            Brush.verticalGradient(
                listOf(downColor.copy(alpha = 0.26f * visibility), Color.Transparent),
                0f,
                size.height,
            ),
        )
        drawPath(downLine, downColor.copy(alpha = visibility), style = Stroke(width = 1.6.dp.toPx()))

        if (connected) {
            val last = samples.last()
            drawCircle(downColor, 2.4.dp.toPx(), Offset(xOf(count - 1), yOf(last.download)))
            drawCircle(upColor, 1.8.dp.toPx(), Offset(xOf(count - 1), yOf(last.upload)))
        }
    }
}

private fun niceCeiling(value: Double): Double {
    if (value <= 0.0) return 1.0
    var magnitude = 1.0
    var normalized = value
    while (normalized >= 10.0) {
        normalized /= 10.0
        magnitude *= 10.0
    }
    val step = when {
        normalized <= 1.0 -> 1.0
        normalized <= 2.0 -> 2.0
        normalized <= 5.0 -> 5.0
        else -> 10.0
    }
    return step * magnitude
}

@Composable
fun LatencyBars(level: Int, color: Color, modifier: Modifier = Modifier) {
    Row(modifier.height(11.dp), horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.Bottom) {
        repeat(4) { index ->
            Box(
                Modifier
                    .width(3.dp)
                    .height((3 + index * 2.6).dp)
                    .background(if (index < level) color else color.copy(alpha = 0.16f)),
            )
        }
    }
}

fun latencyLevel(ms: Int?): Pair<Int, Color> = when {
    ms == null -> 0 to Ycr.Red
    ms < 80 -> 4 to Ycr.Green
    ms < 200 -> 2 to Ycr.Amber
    else -> 1 to Ycr.Red
}

@Composable
fun CountryBadge(name: String, modifier: Modifier = Modifier, group: Boolean = false) {
    val code = if (group) name.take(2).uppercase() else countryCode(name)
    Box(
        modifier
            .size(32.dp)
            .background(Ycr.SelectedBg)
            .border(1.dp, Ycr.LineStrong),
        contentAlignment = Alignment.Center,
    ) {
        Text(code, color = Ycr.Green, style = YcrType.MonoTag, fontWeight = FontWeight.SemiBold)
    }
}

fun countryCode(name: String): String {
    val keywords = listOf(
        "香港" to "HK", "HK" to "HK", "台湾" to "TW", "台北" to "TW", "TW" to "TW",
        "日本" to "JP", "东京" to "JP", "大阪" to "JP", "JP" to "JP",
        "新加坡" to "SG", "SG" to "SG", "美国" to "US", "洛杉矶" to "US", "圣何塞" to "US", "US" to "US",
        "韩国" to "KR", "首尔" to "KR", "KR" to "KR", "德国" to "DE", "法兰克福" to "DE", "DE" to "DE",
        "英国" to "UK", "伦敦" to "UK", "UK" to "UK", "法国" to "FR", "巴黎" to "FR", "FR" to "FR",
        "荷兰" to "NL", "阿姆斯特丹" to "NL", "NL" to "NL", "加拿大" to "CA", "CA" to "CA",
        "澳大利亚" to "AU", "澳洲" to "AU", "AU" to "AU", "俄罗斯" to "RU", "RU" to "RU",
        "印度" to "IN", "IN" to "IN", "土耳其" to "TR", "TR" to "TR", "巴西" to "BR", "BR" to "BR",
        "阿根廷" to "AR", "AR" to "AR", "马来西亚" to "MY", "MY" to "MY", "泰国" to "TH", "TH" to "TH",
        "越南" to "VN", "VN" to "VN", "菲律宾" to "PH", "PH" to "PH", "迪拜" to "AE", "AE" to "AE",
    )
    val upper = name.uppercase()
    keywords.forEach { (key, code) -> if (upper.contains(key.uppercase())) return code }
    return "XX"
}

@Composable
fun TrafficBar(fraction: Float, modifier: Modifier = Modifier, color: Color = Ycr.Green) {
    Box(
        modifier
            .fillMaxWidth()
            .height(4.dp)
            .background(Color(0xFF0A1512))
            .border(1.dp, Color(0x2400F5A0)),
    ) {
        Box(
            Modifier
                .fillMaxHeight()
                .fillMaxWidth(fraction.coerceIn(0f, 1f))
                .background(Brush.horizontalGradient(listOf(color.copy(alpha = 0.7f), color))),
        )
    }
}

@Composable
fun DottedDivider(modifier: Modifier = Modifier) {
    Box(
        modifier
            .fillMaxWidth()
            .height(1.dp)
            .drawWithCache {
                onDrawBehind {
                    drawLine(
                        color = Ycr.LineFaint,
                        start = Offset(0f, 0f),
                        end = Offset(size.width, 0f),
                        strokeWidth = 1f,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f, 4f)),
                    )
                }
            },
    )
}

/* ------------------------------------------------------------------ */
/* overlays                                                            */
/* ------------------------------------------------------------------ */

@Composable
fun OverlayScrim(
    onDismiss: () -> Unit,
    alignment: Alignment = Alignment.Center,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        Modifier
            .fillMaxSize()
            .background(Color(0xD9010403))
            .clickable(onClick = onDismiss)
            .padding(18.dp),
        contentAlignment = alignment,
    ) {
        Box(Modifier.clickable { }) { content() }
    }
}

@Composable
fun DialogPanel(
    title: String,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    danger: Boolean = false,
    footer: @Composable (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val focusManager = LocalFocusManager.current
    Column(
        modifier
            .fillMaxWidth()
            .pointerInput(Unit) { detectTapGestures(onTap = { focusManager.clearFocus() }) }
            .background(Ycr.Panel)
            .border(1.dp, if (danger) Ycr.Red.copy(alpha = 0.55f) else Ycr.LineStrong),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .border(1.dp, if (danger) Ycr.Red.copy(alpha = 0.3f) else Ycr.LineFaint)
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                title,
                color = if (danger) Ycr.Red else Ycr.Ink,
                style = YcrType.DialogTitle,
                modifier = Modifier.weight(1f),
            )
            YcrIconButton(Symbols.Close, onClose, tint = if (danger) Ycr.Red else Ycr.Dim)
        }
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp), content = content)
        if (footer != null) {
            footer()
        }
    }
}

@Composable
fun BottomSheetPanel(
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier
            .fillMaxWidth()
            .background(Ycr.Panel)
            .border(1.dp, Ycr.LineStrong)
            .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 18.dp),
        content = content,
    )
}

@Composable
fun HackField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    singleLine: Boolean = true,
) {
    val state = rememberTextFieldState(value)
    LaunchedEffect(state) {
        snapshotFlow { state.text.toString() }.collect { if (it != value) onValueChange(it) }
    }
    LaunchedEffect(value) {
        if (value != state.text.toString()) state.setTextAndPlaceCursorAtEnd(value)
    }
    Column(modifier) {
        if (label.isNotBlank()) {
            Micro(label)
            Spacer(Modifier.height(6.dp))
        }
        Row(
            Modifier
                .fillMaxWidth()
                .background(Ycr.Field)
                .border(1.dp, if (state.text.isNotEmpty()) Ycr.LineStrong else Ycr.Line)
                .padding(horizontal = 12.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BasicTextField(
                state = state,
                lineLimits = if (singleLine) TextFieldLineLimits.SingleLine else TextFieldLineLimits.Default,
                textStyle = YcrType.MonoBody.copy(color = Ycr.Ink),
                cursorBrush = SolidColor(Ycr.Green),
                modifier = Modifier.weight(1f),
                decorator = { inner ->
                    if (state.text.isEmpty()) {
                        Text(
                            placeholder,
                            style = YcrType.MonoBody.copy(color = Ycr.Faint),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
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
}

@Composable
fun SettingRow(
    icon: DrawableResource,
    title: String,
    subtitle: String? = null,
    onClick: (() -> Unit)? = null,
    right: @Composable () -> Unit = {},
) {
    Row(
        Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        YcrIcon(icon, Ycr.Dim, 17.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = Ycr.Ink, style = YcrType.ItemTitle, maxLines = 1)
            if (subtitle != null) {
                Spacer(Modifier.height(2.dp))
                Text(
                    subtitle,
                    color = Ycr.Faint,
                    style = YcrType.Caption,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        right()
    }
}

@Composable
fun OptionRow(
    label: String,
    meta: String?,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(16.dp)
                .border(1.dp, if (selected) Ycr.Green else Ycr.Faint),
            contentAlignment = Alignment.Center,
        ) {
            if (selected) {
                Box(Modifier.size(8.dp).background(Ycr.Green))
            }
        }
        Spacer(Modifier.width(12.dp))
        Text(
            label,
            color = if (selected) Ycr.Green else Ycr.Ink,
            style = YcrType.ItemTitle,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            modifier = Modifier.weight(1f),
        )
        if (meta != null) {
            Spacer(Modifier.width(8.dp))
            Text(meta, color = Ycr.Faint, style = YcrType.MonoSmall)
        }
    }
}

@Composable
fun NoticeCard(text: String, modifier: Modifier = Modifier, danger: Boolean = false) {
    Row(
        modifier
            .fillMaxWidth()
            .background(if (danger) Ycr.Red.copy(alpha = 0.09f) else Ycr.SelectedBg)
            .border(1.dp, if (danger) Ycr.Red.copy(alpha = 0.45f) else Ycr.Line)
            .padding(12.dp),
        verticalAlignment = Alignment.Top,
    ) {
        YcrIcon(if (danger) Symbols.Warn else Symbols.Info, if (danger) Ycr.Red else Ycr.Green, 16.dp)
        Spacer(Modifier.width(9.dp))
        Text(
            text,
            color = if (danger) Ycr.Ink else Ycr.Dim,
            style = YcrType.BodySmall,
        )
    }
}

/* ------------------------------------------------------------------ */
/* helpers                                                             */
/* ------------------------------------------------------------------ */

fun nodeLatencyText(ms: Int?): String = if (ms == null) "超时" else "${ms}ms"

fun formatBytes(bytes: Long): String {
    if (bytes <= 0) return "0 B"
    val units = listOf("B", "KB", "MB", "GB", "TB")
    var value = bytes.toDouble()
    var index = 0
    while (value >= 1024 && index < units.lastIndex) {
        value /= 1024
        index++
    }
    val rounded = (value * 10).roundToInt() / 10.0
    val text = if (rounded % 1.0 == 0.0) rounded.toInt().toString() else rounded.toString()
    return "$text ${units[index]}"
}

fun formatGigabytes(bytes: Long): String = formatBytes(bytes)

fun formatMbps(bytesPerSecond: Double): String {
    val mbps = bytesPerSecond * 8 / 1_000_000.0
    if (mbps >= 100) return mbps.roundToInt().toString()
    val rounded = (mbps * 10).roundToInt() / 10.0
    return if (rounded % 1.0 == 0.0) rounded.toInt().toString() else rounded.toString()
}

fun relativeTime(epochMillis: Long?): String {
    if (epochMillis == null || epochMillis <= 0) return "从未同步"
    val diff = (nowMillis() - epochMillis).coerceAtLeast(0)
    val minutes = diff / 60_000
    return when {
        minutes < 1 -> "刚刚"
        minutes < 60 -> "${minutes} 分钟前"
        minutes < 60 * 24 -> "${minutes / 60} 小时前"
        else -> "${minutes / (60 * 24)} 天前"
    }
}

fun durationText(seconds: Long): String {
    val h = seconds / 3600
    val m = (seconds % 3600) / 60
    val s = seconds % 60
    return "${h.toString().padStart(2, '0')}:${m.toString().padStart(2, '0')}:${s.toString().padStart(2, '0')}"
}

fun nowClock(): String = formatClock(nowMillis())

fun maskUrl(url: String): String {
    if (!url.contains('?')) return url
    val base = url.substringBefore('?')
    val query = url.substringAfter('?', "")
    val masked = query.split('&').joinToString("&") { part ->
        val key = part.substringBefore('=')
        if (key.isBlank()) "****" else "$key=****"
    }
    return "$base?$masked"
}

fun intervalLabel(hours: Int?): String = when (hours) {
    null, 0 -> "关闭"
    1 -> "每小时"
    2 -> "每2小时"
    5 -> "每5小时"
    24 -> "每天"
    168 -> "每周"
    else -> "每${hours}小时"
}

fun platformLabel(platform: String): String = when (platform) {
    "ANDROID" -> "Android"
    "MACOS" -> "macOS"
    "WINDOWS" -> "Windows"
    else -> platform
}

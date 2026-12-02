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
import ycr.myvpn.ui.theme.Ycr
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
            .background(Brush.verticalGradient(listOf(Color(0x0F00F5A0), Color.Transparent)))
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
        fontFamily = Mono,
        fontSize = 9.sp,
        letterSpacing = 1.25.sp,
        maxLines = 1,
    )
}

@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        modifier = modifier,
        color = Ycr.Faint,
        fontFamily = Mono,
        fontSize = 9.sp,
        letterSpacing = 1.7.sp,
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
        danger -> Color(0x59FF4D6D)
        active -> Ycr.LineStrong
        else -> Ycr.Line
    }
    val bg = when {
        danger -> Color(0x0FFF4D6D)
        active -> Color(0x1400F5A0)
        else -> Color(0x0800F5A0)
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
            YcrIcon(icon, if (danger) Ycr.Red else tint, 14.dp, Modifier.rotate(iconRotation))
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
    val bg = when (kind) {
        ButtonKind.Primary -> if (enabled) Ycr.Green else Ycr.Green.copy(alpha = 0.35f)
        ButtonKind.Danger -> Color(0x12FF4D6D)
        ButtonKind.Ghost -> Color.Transparent
    }
    val fg = when (kind) {
        ButtonKind.Primary -> Color(0xFF02140D)
        ButtonKind.Danger -> Ycr.Red
        ButtonKind.Ghost -> Ycr.Dim
    }
    val border = when (kind) {
        ButtonKind.Primary -> Ycr.Green
        ButtonKind.Danger -> Color(0x80FF4D6D)
        ButtonKind.Ghost -> Ycr.Line
    }
    Row(
        modifier
            .height(if (compact) 34.dp else 42.dp)
            .background(bg, RoundedCornerShape(2.dp))
            .border(1.dp, border, RoundedCornerShape(2.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = if (compact) 10.dp else 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (icon != null) {
            YcrIcon(icon, fg, if (compact) 13.dp else 15.dp)
            Spacer(Modifier.width(7.dp))
        }
        Text(
            text = text,
            color = fg,
            fontFamily = Mono,
            fontSize = if (compact) 9.sp else 11.sp,
            letterSpacing = 1.4.sp,
            fontWeight = if (kind == ButtonKind.Primary) FontWeight.Bold else FontWeight.Normal,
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
    val bg = if (selected) accent.copy(alpha = 0.10f) else Color(0x0500F5A0)
    val border = if (selected) accent.copy(alpha = 0.55f) else Ycr.Line
    val color = if (selected) accent else Ycr.Faint
    val click = if (onClick == null) Modifier else Modifier.clickable(onClick = onClick)
    Row(
        modifier
            .height(26.dp)
            .background(bg, RoundedCornerShape(2.dp))
            .border(1.dp, border, RoundedCornerShape(2.dp))
            .then(click)
            .padding(horizontal = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = text,
            color = color,
            fontFamily = Mono,
            fontSize = 9.sp,
            letterSpacing = 0.7.sp,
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
            .width(38.dp)
            .height(20.dp)
            .background(if (checked) Color(0x2400F5A0) else Color(0xFF06100D))
            .border(1.dp, if (checked) Ycr.Green else Ycr.Line)
            .clickable { onCheckedChange(!checked) }
            .padding(2.dp),
    ) {
        Box(
            Modifier
                .align(if (checked) Alignment.CenterEnd else Alignment.CenterStart)
                .width(13.dp)
                .fillMaxHeight()
                .background(if (checked) Ycr.Green else Color(0xFF5A746D)),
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
            .background(Color(0xFF060B0D), RoundedCornerShape(2.dp))
            .border(1.dp, Ycr.Line)
            .padding(3.dp),
    ) {
        options.forEachIndexed { index, (label, sub) ->
            val selected = index == selectedIndex
            Column(
                Modifier
                    .weight(1f)
                    .background(
                        if (selected) Color(0x1C00F5A0) else Color.Transparent,
                    )
                    .border(
                        1.dp,
                        if (selected) Color(0x6100F5A0) else Color.Transparent,
                    )
                    .clickable { onSelect(index) }
                    .padding(vertical = if (compact) 6.dp else 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    label,
                    color = if (selected) Ycr.Green else Ycr.Faint,
                    fontFamily = Mono,
                    fontSize = if (compact) 9.sp else 10.sp,
                    letterSpacing = 1.2.sp,
                    maxLines = 1,
                )
                if (sub != null) {
                    Text(
                        sub,
                        color = if (selected) Ycr.Green.copy(alpha = 0.6f) else Ycr.Faint.copy(alpha = 0.8f),
                        fontFamily = Mono,
                        fontSize = 8.sp,
                        letterSpacing = 0.5.sp,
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
            .background(Color(0xFF070D0F))
            .border(1.dp, Ycr.LineFaint)
            .padding(horizontal = 10.dp, vertical = 8.dp),
    ) {
        Micro(label)
        Spacer(Modifier.height(3.dp))
        Text(
            value,
            color = Ycr.Dim,
            fontFamily = Mono,
            fontSize = 10.5.sp,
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
            .background(Brush.verticalGradient(listOf(Color(0x0A00F5A0), Color.Transparent)))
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
                fontFamily = Mono,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.7.sp,
                maxLines = 1,
            )
            Text(
                subtitle,
                color = Ycr.Faint,
                fontFamily = Mono,
                fontSize = 8.5.sp,
                letterSpacing = 1.6.sp,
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
            .background(Color(0xF2040809))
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
                    fontFamily = Mono,
                    fontSize = 9.sp,
                    letterSpacing = 1.1.sp,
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
            .background(Color(0xFF04090A))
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
                    .background(if (active) Color(0x1200F5A0) else Color.Transparent)
                    .border(1.dp, if (active) Ycr.LineStrong else Color.Transparent)
                    .clickable { onSelect(item) },
                contentAlignment = Alignment.Center,
            ) {
                YcrIcon(item.icon, if (active) Ycr.Green else Ycr.Faint, 19.dp)
            }
        }
        Spacer(Modifier.weight(1f))
        Text(
            "YCR",
            color = Ycr.Faint,
            fontFamily = Mono,
            fontSize = 7.5.sp,
            letterSpacing = 1.2.sp,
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
            .background(Color(0xFF050A0C))
            .border(1.dp, Ycr.LineFaint)
            .padding(horizontal = 12.dp, vertical = 18.dp),
    ) {
        BrandWordmark(Modifier.padding(horizontal = 12.dp), 16)
        Text(
            "PRIVATE TUNNEL CONSOLE",
            color = Ycr.Faint,
            fontFamily = Mono,
            fontSize = 8.sp,
            letterSpacing = 1.8.sp,
            modifier = Modifier.padding(start = 12.dp, top = 5.dp, bottom = 18.dp),
        )
        listOf(NavItem.Home, NavItem.Nodes, NavItem.Feeds, NavItem.Logs, NavItem.Settings).forEach { item ->
            val active = current == item.route
            Row(
                Modifier
                    .fillMaxWidth()
                    .height(36.dp)
                    .background(if (active) Color(0x1200F5A0) else Color.Transparent)
                    .border(1.dp, if (active) Ycr.LineStrong else Color.Transparent)
                    .clickable { onSelect(item) }
                    .padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                YcrIcon(item.icon, if (active) Ycr.Green else Ycr.Faint, 16.dp)
                Spacer(Modifier.width(10.dp))
                Text(
                    item.label,
                    color = if (active) Ycr.Green else Ycr.Dim,
                    fontFamily = Mono,
                    fontSize = 10.5.sp,
                    letterSpacing = 1.2.sp,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    "0${item.ordinal + 1}",
                    color = if (active) Ycr.Green.copy(alpha = 0.6f) else Ycr.Faint,
                    fontFamily = Mono,
                    fontSize = 7.5.sp,
                )
            }
            Spacer(Modifier.height(3.dp))
        }
        Spacer(Modifier.weight(1f))
        Column(
            Modifier
                .fillMaxWidth()
                .background(Color(0x0500F5A0))
                .border(1.dp, Ycr.Line)
                .padding(10.dp),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Micro("SYSTEM PROXY", Modifier.weight(1f))
                YcrSwitch(systemProxy, onSystemProxy)
            }
            Spacer(Modifier.height(8.dp))
            Box(Modifier.fillMaxWidth().height(1.dp).background(Ycr.LineFaint))
            Spacer(Modifier.height(8.dp))
            SideStat("PLATFORM", platform)
            SideStat("MODE", if (mode == "rule") "GEO-RULE" else "GLOBAL")
            SideStat("TUNNEL", if (tunnelConnected) "ACTIVE" else "STANDBY", accent = tunnelConnected)
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(5.dp).background(
                        if (tunnelConnected) Ycr.Green else Ycr.Faint,
                        androidx.compose.foundation.shape.CircleShape,
                    ),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    if (tunnelConnected) "CORE · ONLINE" else "CORE · OFFLINE",
                    color = if (tunnelConnected) Ycr.Green else Ycr.Faint,
                    fontFamily = Mono,
                    fontSize = 8.sp,
                    letterSpacing = 0.4.sp,
                )
            }
        }
    }
}

@Composable
private fun SideStat(label: String, value: String, accent: Boolean = false) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Micro(label)
        Text(
            value,
            color = if (accent) Ycr.Green else Ycr.Dim,
            fontFamily = Mono,
            fontSize = 8.sp,
            letterSpacing = 0.7.sp,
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
            .background(Color(0x0D00F5A0))
            .border(1.dp, Ycr.LineStrong),
        contentAlignment = Alignment.Center,
    ) {
        Text(code, color = Ycr.Green, fontFamily = Mono, fontSize = 9.sp, letterSpacing = 0.5.sp)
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
            .background(Brush.verticalGradient(listOf(Color(0xFF0C1518), Color(0xFF070D0F))))
            .border(1.dp, if (danger) Color(0x66FF4D6D) else Ycr.LineStrong),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .border(1.dp, if (danger) Color(0x33FF4D6D) else Ycr.LineFaint)
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                title,
                color = if (danger) Ycr.Red else Ycr.Green,
                fontFamily = Mono,
                fontSize = 10.5.sp,
                letterSpacing = 1.5.sp,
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
            .background(Brush.verticalGradient(listOf(Color(0xFF0C1518), Color(0xFF060B0D))))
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
        Micro(label)
        Spacer(Modifier.height(6.dp))
        Row(
            Modifier
                .fillMaxWidth()
                .background(Color(0xFF040807))
                .border(1.dp, if (state.text.isNotEmpty()) Ycr.LineStrong else Ycr.Line)
                .padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BasicTextField(
                state = state,
                lineLimits = if (singleLine) TextFieldLineLimits.SingleLine else TextFieldLineLimits.Default,
                textStyle = TextStyle(
                    color = Ycr.Ink,
                    fontFamily = Mono,
                    fontSize = 10.sp,
                ),
                cursorBrush = SolidColor(Ycr.Green),
                modifier = Modifier.weight(1f),
                decorator = { inner ->
                    if (state.text.isEmpty()) {
                        Text(
                            placeholder,
                            style = TextStyle(color = Ycr.Faint, fontFamily = Mono, fontSize = 10.sp),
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
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        YcrIcon(icon, Ycr.Faint, 15.dp)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = Ycr.Dim, fontFamily = Mono, fontSize = 10.5.sp, maxLines = 1)
            if (subtitle != null) {
                Text(
                    subtitle,
                    color = Ycr.Faint,
                    fontFamily = Mono,
                    fontSize = 8.sp,
                    letterSpacing = 0.3.sp,
                    maxLines = 1,
                )
            }
        }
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
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(12.dp)
                .border(1.dp, if (selected) Ycr.Green else Ycr.Faint),
            contentAlignment = Alignment.Center,
        ) {
            if (selected) {
                Box(Modifier.size(6.dp).background(Ycr.Green))
            }
        }
        Spacer(Modifier.width(10.dp))
        Text(
            label,
            color = if (selected) Ycr.Green else Ycr.Dim,
            fontFamily = Mono,
            fontSize = 11.sp,
            modifier = Modifier.weight(1f),
        )
        if (meta != null) {
            Text(meta, color = Ycr.Faint, fontFamily = Mono, fontSize = 9.sp, letterSpacing = 0.5.sp)
        }
    }
}

@Composable
fun NoticeCard(text: String, modifier: Modifier = Modifier, danger: Boolean = false) {
    Row(
        modifier
            .fillMaxWidth()
            .background(if (danger) Color(0x12FF4D6D) else Color(0x0800F5A0))
            .border(1.dp, if (danger) Color(0x55FF4D6D) else Ycr.Line)
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        YcrIcon(if (danger) Symbols.Warn else Symbols.Info, if (danger) Ycr.Red else Ycr.Green, 13.dp)
        Spacer(Modifier.width(8.dp))
        Text(
            text,
            color = if (danger) Ycr.Red else Ycr.Faint,
            fontFamily = Mono,
            fontSize = 8.5.sp,
            lineHeight = 14.sp,
        )
    }
}

/* ------------------------------------------------------------------ */
/* helpers                                                             */
/* ------------------------------------------------------------------ */

fun nodeLatencyText(ms: Int?): String = if (ms == null) "TIMEOUT" else "${ms}ms"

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
    if (epochMillis == null || epochMillis <= 0) return "NEVER"
    val diff = (nowMillis() - epochMillis).coerceAtLeast(0)
    val minutes = diff / 60_000
    return when {
        minutes < 1 -> "JUST NOW"
        minutes < 60 -> "${minutes}M AGO"
        minutes < 60 * 24 -> "${minutes / 60}H AGO"
        else -> "${minutes / (60 * 24)}D AGO"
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
    null, 0 -> "OFF"
    1 -> "1H"
    2 -> "2H"
    5 -> "5H"
    24 -> "1D"
    168 -> "1W"
    else -> "${hours}H"
}

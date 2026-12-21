package ycr.myvpn.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * 配色：深色终端底 + 绿色强调。
 * 文字分三级灰阶，保证在 Panel / Bg 上都有足够对比度：
 *  - Ink   主要文字
 *  - Dim   次要文字 / 未选中的可点击项
 *  - Faint 辅助说明 / 占位符（不再用于需要阅读的正文）
 *  - Muted 仅用于禁用态
 */
object Ycr {
    val Void = Color(0xFF030506)
    val Bg = Color(0xFF05080A)
    val Panel = Color(0xFF0C1316)
    val Panel2 = Color(0xFF111B1F)
    val Field = Color(0xFF080E10)

    val Ink = Color(0xFFEDFCF6)
    val Dim = Color(0xFFB3CBC4)
    val Faint = Color(0xFF8AA39B)
    val Muted = Color(0xFF627D76)

    val Green = Color(0xFF00F5A0)
    val GreenDeep = Color(0xFF00C07E)
    val Cyan = Color(0xFF4FDCFF)
    val Amber = Color(0xFFFFB43D)
    val Red = Color(0xFFFF5C78)

    val LineFaint = Color(0x1F00F5A0)
    val Line = Color(0x3D00F5A0)
    val LineStrong = Color(0xA600F5A0)

    /** 选中态统一的背景 / 边框。 */
    val SelectedBg = Color(0x1F00F5A0)
    val SelectedBorder = Color(0x9900F5A0)
}

/** 数据、延迟、地址、协议名等使用等宽；中文正文和标题使用系统无衬线。 */
val Mono = FontFamily.Monospace
val Sans = FontFamily.Default

/** 统一文字层级，避免散落的 7.5sp / 8.5sp 之类过小字号。 */
object YcrType {
    val ScreenTitle = TextStyle(fontFamily = Sans, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.2.sp)
    val ScreenSubtitle = TextStyle(fontFamily = Sans, fontSize = 12.sp, letterSpacing = 0.2.sp)
    val DialogTitle = TextStyle(fontFamily = Sans, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.2.sp)
    val SectionTitle = TextStyle(fontFamily = Sans, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.3.sp)
    val CardTitle = TextStyle(fontFamily = Sans, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
    val ItemTitle = TextStyle(fontFamily = Sans, fontSize = 13.sp, fontWeight = FontWeight.Medium)
    val Body = TextStyle(fontFamily = Sans, fontSize = 13.sp, lineHeight = 20.sp)
    val BodySmall = TextStyle(fontFamily = Sans, fontSize = 12.sp, lineHeight = 18.sp)
    val Caption = TextStyle(fontFamily = Sans, fontSize = 11.5.sp, lineHeight = 16.sp)
    val Label = TextStyle(fontFamily = Sans, fontSize = 11.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.3.sp)
    val Button = TextStyle(fontFamily = Sans, fontSize = 13.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.3.sp)
    val ButtonCompact = TextStyle(fontFamily = Sans, fontSize = 12.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.3.sp)

    val MonoTitle = TextStyle(fontFamily = Mono, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
    val MonoValue = TextStyle(fontFamily = Mono, fontSize = 13.sp, fontWeight = FontWeight.Medium)
    val MonoBody = TextStyle(fontFamily = Mono, fontSize = 12.5.sp, lineHeight = 18.sp)
    val MonoSmall = TextStyle(fontFamily = Mono, fontSize = 11.5.sp, lineHeight = 16.sp)
    val MonoCaption = TextStyle(fontFamily = Mono, fontSize = 11.sp, letterSpacing = 0.2.sp)
    val MonoTag = TextStyle(fontFamily = Mono, fontSize = 10.5.sp, letterSpacing = 0.4.sp)
    val MonoLarge = TextStyle(fontFamily = Mono, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
    val MonoDisplay = TextStyle(fontFamily = Mono, fontSize = 24.sp, fontWeight = FontWeight.SemiBold)
}

private val YcrTypography = Typography(
    displayLarge = TextStyle(fontFamily = Mono, fontWeight = FontWeight.Bold, fontSize = 34.sp, letterSpacing = (-1).sp),
    displayMedium = TextStyle(fontFamily = Mono, fontWeight = FontWeight.Bold, fontSize = 26.sp),
    displaySmall = TextStyle(fontFamily = Mono, fontWeight = FontWeight.Bold, fontSize = 22.sp),
    headlineLarge = TextStyle(fontFamily = Mono, fontWeight = FontWeight.Bold, fontSize = 22.sp, letterSpacing = 0.5.sp),
    headlineMedium = TextStyle(fontFamily = Mono, fontWeight = FontWeight.Bold, fontSize = 18.sp, letterSpacing = 0.4.sp),
    headlineSmall = TextStyle(fontFamily = Mono, fontWeight = FontWeight.Bold, fontSize = 17.sp),
    titleLarge = TextStyle(fontFamily = Mono, fontWeight = FontWeight.Bold, fontSize = 16.sp, letterSpacing = 0.4.sp),
    titleMedium = TextStyle(fontFamily = Sans, fontWeight = FontWeight.Medium, fontSize = 14.sp),
    titleSmall = TextStyle(fontFamily = Sans, fontWeight = FontWeight.Medium, fontSize = 13.sp),
    bodyLarge = TextStyle(fontFamily = Sans, fontSize = 14.sp, lineHeight = 21.sp),
    bodyMedium = TextStyle(fontFamily = Sans, fontSize = 13.sp, lineHeight = 19.sp),
    bodySmall = TextStyle(fontFamily = Sans, fontSize = 12.sp, lineHeight = 17.sp),
    labelLarge = TextStyle(fontFamily = Sans, fontWeight = FontWeight.Medium, fontSize = 12.sp, letterSpacing = 0.3.sp),
    labelMedium = TextStyle(fontFamily = Sans, fontWeight = FontWeight.Medium, fontSize = 11.sp, letterSpacing = 0.3.sp),
    labelSmall = TextStyle(fontFamily = Sans, fontSize = 11.sp, letterSpacing = 0.3.sp),
)

private val YcrShapes = Shapes(
    extraSmall = RoundedCornerShape(2.dp),
    small = RoundedCornerShape(2.dp),
    medium = RoundedCornerShape(3.dp),
    large = RoundedCornerShape(4.dp),
    extraLarge = RoundedCornerShape(6.dp),
)

private val YcrScheme = darkColorScheme(
    primary = Ycr.Green,
    onPrimary = Color(0xFF02140D),
    primaryContainer = Color(0xFF0B2A20),
    onPrimaryContainer = Ycr.Green,
    secondary = Ycr.Cyan,
    onSecondary = Color(0xFF02141A),
    tertiary = Ycr.Amber,
    background = Ycr.Bg,
    onBackground = Ycr.Ink,
    surface = Ycr.Panel,
    onSurface = Ycr.Ink,
    surfaceVariant = Ycr.Panel2,
    onSurfaceVariant = Ycr.Dim,
    outline = Ycr.Line,
    outlineVariant = Ycr.LineFaint,
    error = Ycr.Red,
    onError = Color(0xFF1A0207),
    scrim = Color(0xCC010403),
)

@Composable
fun YcrTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = YcrScheme,
        typography = YcrTypography,
        shapes = YcrShapes,
        content = content,
    )
}

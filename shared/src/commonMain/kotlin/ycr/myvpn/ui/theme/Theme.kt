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

object Ycr {
    val Void = Color(0xFF030506)
    val Bg = Color(0xFF05080A)
    val Panel = Color(0xFF0A1013)
    val Panel2 = Color(0xFF0D161A)
    val Ink = Color(0xFFE6FFF6)
    val Dim = Color(0xFF9AB7AF)
    val Faint = Color(0xFF78968D)
    val Green = Color(0xFF00F5A0)
    val GreenDeep = Color(0xFF00C07E)
    val Cyan = Color(0xFF41E6FF)
    val Amber = Color(0xFFFFB020)
    val Red = Color(0xFFFF4D6D)
    val Line = Color(0x2400F5A0)
    val LineStrong = Color(0x6600F5A0)
    val LineFaint = Color(0x1100F5A0)
}

val Mono = FontFamily.Monospace

private val YcrTypography = Typography(
    displayLarge = TextStyle(fontFamily = Mono, fontWeight = FontWeight.Bold, fontSize = 34.sp, letterSpacing = (-1).sp),
    displayMedium = TextStyle(fontFamily = Mono, fontWeight = FontWeight.Bold, fontSize = 26.sp),
    displaySmall = TextStyle(fontFamily = Mono, fontWeight = FontWeight.Bold, fontSize = 22.sp),
    headlineLarge = TextStyle(fontFamily = Mono, fontWeight = FontWeight.Bold, fontSize = 22.sp, letterSpacing = 0.5.sp),
    headlineMedium = TextStyle(fontFamily = Mono, fontWeight = FontWeight.Bold, fontSize = 18.sp, letterSpacing = 0.4.sp),
    headlineSmall = TextStyle(fontFamily = Mono, fontWeight = FontWeight.Bold, fontSize = 17.sp),
    titleLarge = TextStyle(fontFamily = Mono, fontWeight = FontWeight.Bold, fontSize = 16.sp, letterSpacing = 0.4.sp),
    titleMedium = TextStyle(fontFamily = Mono, fontWeight = FontWeight.Medium, fontSize = 13.sp, letterSpacing = 0.2.sp),
    titleSmall = TextStyle(fontFamily = Mono, fontWeight = FontWeight.Medium, fontSize = 12.sp),
    bodyLarge = TextStyle(fontFamily = Mono, fontSize = 14.sp, lineHeight = 21.sp),
    bodyMedium = TextStyle(fontFamily = Mono, fontSize = 13.sp, lineHeight = 19.sp),
    bodySmall = TextStyle(fontFamily = Mono, fontSize = 11.sp, lineHeight = 17.sp),
    labelLarge = TextStyle(fontFamily = Mono, fontWeight = FontWeight.Bold, fontSize = 11.sp, letterSpacing = 1.3.sp),
    labelMedium = TextStyle(fontFamily = Mono, fontWeight = FontWeight.Medium, fontSize = 10.sp, letterSpacing = 1.1.sp),
    labelSmall = TextStyle(fontFamily = Mono, fontSize = 9.sp, letterSpacing = 1.3.sp),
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

package ycr.myvpn.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.Canvas
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import ycr.myvpn.ui.Symbols
import ycr.myvpn.ui.theme.Mono
import ycr.myvpn.ui.theme.Ycr

@Composable
fun VpnOrb(
    connected: Boolean,
    connecting: Boolean,
    uptimeText: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val accent = when {
        connecting -> Ycr.Amber
        connected -> Ycr.Green
        else -> Color(0xFF3E524C)
    }
    val transition = rememberInfiniteTransition(label = "orb")
    val spin by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(if (connecting) 1400 else 7000, easing = LinearEasing),
        ),
        label = "spin",
    )
    val breathe by transition.animateFloat(
        initialValue = 0.45f,
        targetValue = if (connected) 1f else 0.5f,
        animationSpec = infiniteRepeatable(
            animation = tween(3200),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "breathe",
    )

    Box(
        modifier
            .size(206.dp)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val radius = size.minDimension / 2f - 1.dp.toPx()
            val center = Offset(size.width / 2f, size.height / 2f)
            val thin = Stroke(width = 1.dp.toPx())
            val dashed = Stroke(
                width = 1.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 6f)),
            )
            val dotted = Stroke(
                width = 1.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(1f, 5f)),
            )

            drawCircle(accent.copy(alpha = 0.16f), radius, center, style = thin)
            rotate(spin * 0.35f) {
                drawCircle(accent.copy(alpha = 0.30f), radius - 2.dp.toPx(), center, style = dashed)
            }
            drawCircle(accent.copy(alpha = 0.12f), radius - 13.dp.toPx(), center, style = thin)
            rotate(-spin) {
                drawCircle(accent.copy(alpha = 0.30f), radius - 27.dp.toPx(), center, style = dotted)
            }

            if (connected || connecting) {
                rotate(spin) {
                    drawArc(
                        brush = Brush.sweepGradient(
                            listOf(Color.Transparent, accent.copy(alpha = 0.30f), accent.copy(alpha = 0.02f)),
                            center = center,
                        ),
                        startAngle = 300f,
                        sweepAngle = 54f,
                        useCenter = true,
                        topLeft = Offset(center.x - radius + 4.dp.toPx(), center.y - radius + 4.dp.toPx()),
                        size = Size((radius - 4.dp.toPx()) * 2, (radius - 4.dp.toPx()) * 2),
                    )
                }
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(accent.copy(alpha = 0.16f * breathe), Color.Transparent),
                        center = center,
                        radius = radius * 0.62f,
                    ),
                    radius = radius * 0.62f,
                    center = center,
                )
            }
        }

        Box(
            Modifier
                .size(110.dp)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        listOf(
                            if (connected) Color(0xFF0E2C23) else Color(0xFF0B1211),
                            Color(0xFF05080A),
                        ),
                    ),
                )
                .border(1.dp, accent.copy(alpha = if (connected || connecting) 0.7f else 0.25f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                YcrIcon(
                    Symbols.Power,
                    accent,
                    32.dp,
                    Modifier.then(if (connected) Modifier else Modifier),
                )
                Text(
                    uptimeText,
                    color = accent,
                    fontFamily = Mono,
                    fontSize = 12.sp,
                    letterSpacing = 0.9.sp,
                )
                Text(
                    when {
                        connecting -> "HANDSHAKE"
                        connected -> "UPLINK STABLE"
                        else -> "OFFLINE"
                    },
                    color = Ycr.Faint,
                    fontFamily = Mono,
                    fontSize = 7.5.sp,
                    letterSpacing = 1.2.sp,
                )
            }
        }
    }
}

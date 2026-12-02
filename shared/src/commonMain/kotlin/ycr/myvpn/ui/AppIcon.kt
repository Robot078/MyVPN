package ycr.myvpn.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.painter.Painter
import myvpn.shared.generated.resources.*
import org.jetbrains.compose.resources.painterResource

@Composable
fun appIconPainter(): Painter = painterResource(Res.drawable.ycr_app_icon)

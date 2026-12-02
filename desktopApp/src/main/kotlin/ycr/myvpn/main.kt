package ycr.myvpn

import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import androidx.compose.runtime.remember
import ycr.myvpn.ui.appIconPainter
import java.awt.Dimension

fun main() = application {
    val state = rememberWindowState(size = DpSize(1180.dp, 730.dp))
    val backend = remember { DesktopBackend() }
    val windowIcon = appIconPainter()
    Window(
        icon = windowIcon,
        onCloseRequest = {
            backend.shutdown()
            exitApplication()
        },
        title = "YCR VPN",
        state = state,
    ) {
        window.minimumSize = Dimension(420, 640)
        App(backend)
    }
}

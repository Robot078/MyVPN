package ycr.myvpn.platform

import androidx.compose.ui.graphics.ImageBitmap

expect fun platformName(): String

data class InstalledApp(
    val packageName: String,
    val label: String,
    val isSystem: Boolean,
    val icon: ImageBitmap?,
)

expect fun installedApps(): List<InstalledApp>

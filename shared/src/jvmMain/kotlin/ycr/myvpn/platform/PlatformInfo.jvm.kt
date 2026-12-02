package ycr.myvpn.platform

actual fun platformName(): String {
    val os = System.getProperty("os.name").orEmpty()
    return when {
        os.contains("Windows", ignoreCase = true) -> "WINDOWS"
        os.contains("Mac", ignoreCase = true) -> "MACOS"
        os.contains("Linux", ignoreCase = true) -> "LINUX"
        else -> os.uppercase()
    }
}

actual fun installedApps(): List<InstalledApp> = emptyList()

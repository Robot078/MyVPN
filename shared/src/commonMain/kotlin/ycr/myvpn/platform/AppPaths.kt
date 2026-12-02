package ycr.myvpn.platform

import okio.Path

expect object AppPaths {
    val dataDir: Path
    val logDir: Path
    val configDir: Path
}

expect fun processId(): Long
expect fun nowMillis(): Long
expect fun formatLogTime(epochMillis: Long): String
expect fun formatDate(epochSeconds: Long): String
expect fun formatClock(epochMillis: Long): String

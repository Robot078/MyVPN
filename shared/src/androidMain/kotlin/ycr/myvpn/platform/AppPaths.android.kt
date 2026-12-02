package ycr.myvpn.platform

import android.content.Context
import android.os.Process
import io.ktor.client.HttpClient
import io.ktor.client.engine.cio.CIO
import io.ktor.client.plugins.HttpTimeout
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okio.Path
import okio.Path.Companion.toPath
import java.io.File
import java.net.InetSocketAddress
import java.net.Socket
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

actual object AppPaths {
    private var appContext: Context? = null

    fun init(context: Context) {
        appContext = context.applicationContext
    }

    fun contextOrNull(): Context? = appContext

    private fun requireContext(): Context =
        checkNotNull(appContext) { "AppPaths.init(context) must be called before use" }

    actual val dataDir: Path
        get() = requireContext().filesDir.absolutePath.toPath()

    actual val logDir: Path
        get() {
            val ctx = requireContext()
            val dir = ctx.getExternalFilesDir("logs") ?: File(ctx.filesDir, "logs")
            return dir.absolutePath.toPath()
        }

    actual val configDir: Path
        get() = dataDir / "configs"
}

private val logTimeFormatter = DateTimeFormatter.ofPattern("MM-dd HH:mm:ss.SSS", Locale.US)
private val dateFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd", Locale.US)
private val clockFormatter = DateTimeFormatter.ofPattern("HH:mm:ss", Locale.US)

internal fun androidContextOrNull(): Context? = AppPaths.contextOrNull()

actual fun processId(): Long = Process.myPid().toLong()

actual fun nowMillis(): Long = System.currentTimeMillis()

actual fun formatLogTime(epochMillis: Long): String =
    Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault()).format(logTimeFormatter)

actual fun formatDate(epochSeconds: Long): String =
    Instant.ofEpochSecond(epochSeconds).atZone(ZoneId.systemDefault()).format(dateFormatter)

actual fun formatClock(epochMillis: Long): String =
    Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault()).format(clockFormatter)

actual fun createHttpClient(): HttpClient = HttpClient(CIO) {
    install(HttpTimeout) {
        requestTimeoutMillis = 30_000
        connectTimeoutMillis = 15_000
        socketTimeoutMillis = 30_000
    }
    followRedirects = true
    expectSuccess = false
}

actual suspend fun tcpPing(host: String, port: Int, timeoutMs: Int): Int? = withContext(Dispatchers.IO) {
    runCatching {
        Socket().use { socket ->
            val started = System.nanoTime()
            socket.connect(InetSocketAddress(host, port), timeoutMs)
            ((System.nanoTime() - started) / 1_000_000L).toInt()
        }
    }.getOrNull()
}

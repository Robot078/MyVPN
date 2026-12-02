package ycr.myvpn.core

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import okio.BufferedSink
import okio.FileSystem
import okio.buffer
import ycr.myvpn.platform.AppPaths
import ycr.myvpn.platform.formatLogTime
import ycr.myvpn.platform.nowMillis
import ycr.myvpn.platform.processId

enum class LogLevel(val letter: Char) {
    DEBUG('D'), INFO('I'), WARN('W'), ERROR('E');
}

data class LogEntry(
    val time: Long,
    val level: LogLevel,
    val tag: String,
    val message: String,
)

object Logs {
    private const val MAX_ENTRIES = 2000
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val channel = Channel<String>(Channel.UNLIMITED)
    private val _entries = MutableStateFlow<List<LogEntry>>(emptyList())
    val entries: StateFlow<List<LogEntry>> = _entries.asStateFlow()
    private var started = false
    @Volatile private var silent = false
    @Volatile private var minimumLevel = 0

    fun start() {
        if (started) return
        started = true
        val sink: BufferedSink? = runCatching {
            FileSystem.SYSTEM.createDirectories(AppPaths.logDir)
            val file = AppPaths.logDir / "ycrvpn.log"
            FileSystem.SYSTEM.appendingSink(file).buffer().also { writer ->
                scope.launch {
                    for (line in channel) {
                        runCatching {
                            writer.writeUtf8(line).writeUtf8("\n")
                            writer.flush()
                        }
                    }
                }
            }
        }.onFailure {
            println("YCR VPN: failed to open log file in ${AppPaths.logDir}: $it")
        }.getOrNull()
        if (sink == null) {
            println("YCR VPN: file logging disabled")
        }
    }

    /** DEBUG / INFO / WARN / ERROR / SILENT. SILENT suppresses every log output. */
    fun setLevel(level: String) {
        when (level.uppercase()) {
            "SILENT" -> {
                silent = true
            }
            "DEBUG" -> {
                silent = false
                minimumLevel = 0
            }
            "INFO" -> {
                silent = false
                minimumLevel = 1
            }
            "WARN" -> {
                silent = false
                minimumLevel = 2
            }
            "ERROR" -> {
                silent = false
                minimumLevel = 3
            }
            else -> {
                silent = false
                minimumLevel = 1
            }
        }
    }

    fun d(tag: String, message: String) = write(LogLevel.DEBUG, tag, message)
    fun i(tag: String, message: String) = write(LogLevel.INFO, tag, message)
    fun w(tag: String, message: String) = write(LogLevel.WARN, tag, message)
    fun e(tag: String, message: String) = write(LogLevel.ERROR, tag, message)

    fun clear() {
        _entries.value = emptyList()
    }

    private fun write(level: LogLevel, tag: String, message: String) {
        if (silent || level.ordinal < minimumLevel) return
        val now = nowMillis()
        _entries.update { old -> (old + LogEntry(now, level, tag, message)).takeLast(MAX_ENTRIES) }
        val line = "${formatLogTime(now)}    ${processId()}  ${level.letter}/$tag: $message"
        println(line)
        channel.trySend(line)
    }
}

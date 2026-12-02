package ycr.myvpn.core

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ycr.myvpn.platform.nowMillis

/** 一次采样的瞬时速率（字节/秒），用于绘制流量曲线。 */
data class TrafficSample(val download: Double, val upload: Double)

/**
 * 会话级流量统计，口径统一来自 Clash 内核的 `/connections` 接口：
 *  - [downloadTotal] / [uploadTotal]：本次连接以来累计接收 / 发送的字节数
 *  - [downloadRate] / [uploadRate]：每秒接收 / 发送速率（字节/秒，指数平滑）
 *  - [connections]：当前活跃的 TCP/UDP 连接数
 */
data class TrafficStats(
    val downloadTotal: Long = 0,
    val uploadTotal: Long = 0,
    val downloadRate: Double = 0.0,
    val uploadRate: Double = 0.0,
    val connections: Int = 0,
) {
    val total: Long get() = downloadTotal + uploadTotal
}

/**
 * 每秒轮询一次 [AppBackend.traffic]，把累计字节数换算成速率并保留最近 [HISTORY_SIZE] 个采样，
 * 供首页绘制流量曲线。断开连接时调用 [stop] 清空。
 */
class TrafficMonitor(
    private val backend: AppBackend,
    private val scope: CoroutineScope,
    private val intervalMillis: Long = 1000,
) {
    private val _stats = MutableStateFlow(TrafficStats())
    val stats: StateFlow<TrafficStats> = _stats.asStateFlow()

    private val _history = MutableStateFlow<List<TrafficSample>>(emptyList())
    val history: StateFlow<List<TrafficSample>> = _history.asStateFlow()

    private var job: Job? = null

    fun start() {
        if (job?.isActive == true) return
        _stats.value = TrafficStats()
        _history.value = emptyList()
        job = scope.launch {
            var lastDown = -1L
            var lastUp = -1L
            var lastAt = 0L
            while (true) {
                val snapshot = runCatching { backend.traffic() }.getOrNull()
                if (snapshot != null) {
                    val at = nowMillis()
                    val instantDown: Double
                    val instantUp: Double
                    if (lastDown < 0) {
                        instantDown = 0.0
                        instantUp = 0.0
                    } else {
                        val seconds = ((at - lastAt) / 1000.0).coerceAtLeast(0.2)
                        instantDown = (snapshot.downloadTotal - lastDown).coerceAtLeast(0) / seconds
                        instantUp = (snapshot.uploadTotal - lastUp).coerceAtLeast(0) / seconds
                    }
                    val previous = _stats.value
                    val down = smooth(previous.downloadRate, instantDown)
                    val up = smooth(previous.uploadRate, instantUp)
                    _stats.value = TrafficStats(
                        downloadTotal = snapshot.downloadTotal,
                        uploadTotal = snapshot.uploadTotal,
                        downloadRate = down,
                        uploadRate = up,
                        connections = snapshot.connections,
                    )
                    _history.update { (it + TrafficSample(down, up)).takeLast(HISTORY_SIZE) }
                    lastDown = snapshot.downloadTotal
                    lastUp = snapshot.uploadTotal
                    lastAt = at
                }
                delay(intervalMillis)
            }
        }
    }

    /**
     * 停止采样但保留最近一次数据；下次 [start] 时会清零重新统计，
     * 这样断开后界面仍可展示上一次会话的流量。
     */
    fun stop() {
        job?.cancel()
        job = null
    }

    private fun smooth(previous: Double, instant: Double): Double =
        if (previous <= 0.0) instant else previous + (instant - previous) * SMOOTHING

    companion object {
        const val HISTORY_SIZE = 60
        private const val SMOOTHING = 0.35
    }
}

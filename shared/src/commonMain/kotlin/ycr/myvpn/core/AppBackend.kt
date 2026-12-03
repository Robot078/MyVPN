package ycr.myvpn.core

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Platform tunnel backend. Desktop uses a mihomo sidecar with system proxy;
 * Android will use VpnService + the embedded core.
 */
data class TrafficSnapshot(
    /** 本次连接以来累计接收的字节数（内核启动后累计）。 */
    val downloadTotal: Long,
    /** 本次连接以来累计发送的字节数（内核启动后累计）。 */
    val uploadTotal: Long,
    /** 当前活跃的 TCP/UDP 连接数。 */
    val connections: Int = 0,
)

/** 平台隧道的真实状态，由后台服务 / 内核驱动；UI 必须以它为准。 */
enum class TunnelState { IDLE, CONNECTING, CONNECTED, ERROR }

interface AppBackend {
    val available: Boolean

    val tunnelState: StateFlow<TunnelState>

    /**
     * 本次连接的起始时刻（epoch 毫秒），未连接时为 null。由后端持有，UI 重建后仍能读到原始
     * 起始时间，所以连接时长不会在 Activity 重建 / 重进界面时归零。
     */
    val connectedSince: StateFlow<Long?>
        get() = MutableStateFlow(null)

    suspend fun connect(
        feed: FeedState,
        rawConfig: String,
        mode: String,
        perAppMode: String = "allow",
        perAppPackages: List<String> = emptyList(),
        allowLan: Boolean = false,
        dns: DnsOverride = DnsOverride(),
        sniffDomains: Boolean = true,
        logLevel: String = "INFO",
    ): Result<Unit>

    suspend fun disconnect(): Result<Unit>

    suspend fun setSystemProxy(enabled: Boolean): Result<Unit>

    suspend fun setMode(rule: Boolean): Result<Unit>

    suspend fun selectNode(group: String, node: String): Result<Unit>

    suspend fun testDelay(node: String, timeoutMs: Int = 3000): Int?

    /** 策略组当前实际生效的节点（内核视角），连接成功后用于刷新 UI。 */
    suspend fun proxySelections(): Map<String, String> = emptyMap()

    /** 当前活跃连接明细，仅在连接面板打开时轮询。 */
    suspend fun connectionList(): List<ConnectionInfo> = emptyList()

    suspend fun traffic(): TrafficSnapshot? = null

    fun shutdown() {}
}

object UnavailableBackend : AppBackend {
    override val available: Boolean = false
    override val tunnelState: StateFlow<TunnelState> = MutableStateFlow(TunnelState.IDLE)
    override suspend fun connect(
        feed: FeedState,
        rawConfig: String,
        mode: String,
        perAppMode: String,
        perAppPackages: List<String>,
        allowLan: Boolean,
        dns: DnsOverride,
        sniffDomains: Boolean,
        logLevel: String,
    ): Result<Unit> = Result.failure(IllegalStateException("tunnel backend not available on this platform"))

    override suspend fun disconnect(): Result<Unit> = Result.success(Unit)
    override suspend fun setSystemProxy(enabled: Boolean): Result<Unit> = Result.success(Unit)
    override suspend fun setMode(rule: Boolean): Result<Unit> = Result.success(Unit)
    override suspend fun selectNode(group: String, node: String): Result<Unit> = Result.success(Unit)
    override suspend fun testDelay(node: String, timeoutMs: Int): Int? = null
}

package ycr.myvpn.core

import kotlinx.serialization.Serializable

@Serializable
data class TrafficInfo(
    val upload: Long = 0,
    val download: Long = 0,
    val total: Long = 0,
    val expireSeconds: Long? = null,
) {
    val used: Long get() = upload + download
    val fraction: Float get() = if (total <= 0) 0f else (used.toDouble() / total).toFloat().coerceIn(0f, 1f)
}

@Serializable
data class FeedState(
    val id: String,
    val name: String,
    val url: String,
    val intervalHours: Int? = 5,
    val lastUpdated: Long? = null,
    val nodeCount: Int = 0,
    val groupCount: Int = 0,
    val traffic: TrafficInfo? = null,
    val lastError: String? = null,
) {
    val isActive: Boolean get() = false
}

@Serializable
data class AppState(
    val feeds: List<FeedState> = emptyList(),
    val activeFeedId: String? = null,
    val mode: String = "rule",
    val selections: Map<String, String> = emptyMap(),
    val logLevel: String = "INFO",
    val latencyMethod: String = "tcp",
    val autoConnect: Boolean = false,
    val allowLan: Boolean = false,
    /** DNS 解析策略：1=完全跟随订阅；2=国内订阅/国外节点；3=全部走节点。 */
    val dnsLevel: Int = 2,
    /** 从 TLS SNI / HTTP Host 恢复域名，让分组规则对自解析（DoH）流量也生效。 */
    val sniffDomains: Boolean = true,
    val systemProxy: Boolean = true,
    val perAppMode: String = "allow",
    val perAppPackages: List<String> = emptyList(),
    val defaultIntervalHours: Int = 5,
)

data class ProxyNode(
    val name: String,
    val type: String,
    val server: String,
    val port: Int,
) {
    val protocol: String get() = protocolLabel(type)
}

/** mihomo 的 type 字段 → 可读的协议名（SS / AnyTLS / VMess ...）。 */
fun protocolLabel(type: String): String = when (type.lowercase()) {
    "ss", "shadowsocks" -> "Shadowsocks"
    "ssr" -> "SSR"
    "vmess" -> "VMess"
    "vless" -> "VLESS"
    "trojan" -> "Trojan"
    "anytls" -> "AnyTLS"
    "hysteria" -> "Hysteria"
    "hysteria2", "hy2" -> "Hysteria2"
    "tuic" -> "TUIC"
    "snell" -> "Snell"
    "wireguard" -> "WireGuard"
    "socks5", "socks" -> "SOCKS5"
    "http" -> "HTTP"
    "direct" -> "DIRECT"
    else -> type.uppercase()
}

data class ProxyGroup(
    val name: String,
    val type: String,
    val members: List<String>,
) {
    val isManual: Boolean get() = type.equals("select", ignoreCase = true)
    val typeLabel: String get() = when {
        type.equals("select", true) -> "SELECT"
        type.equals("url-test", true) -> "URL-TEST"
        type.equals("fallback", true) -> "FALLBACK"
        type.equals("load-balance", true) -> "BALANCE"
        else -> type.uppercase()
    }
}

/** 订阅里的一条规则（保留原文 + 目标分组），用于分组说明。 */
data class ParsedRule(val raw: String, val target: String)

data class ParsedConfig(
    val nodes: List<ProxyNode>,
    val groups: List<ProxyGroup>,
    val mainGroup: String?,
    val rules: List<ParsedRule> = emptyList(),
) {
    fun node(name: String): ProxyNode? = nodes.firstOrNull { it.name == name }

    fun membersOf(group: ProxyGroup): List<ProxyNode> =
        group.members.mapNotNull { name -> node(name) }
}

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
    val intervalHours: Int? = null,
    val lastUpdated: Long? = null,
    val nodeCount: Int = 0,
    val groupCount: Int = 0,
    val traffic: TrafficInfo? = null,
    val lastError: String? = null,
)

@Serializable
data class AppState(
    val feeds: List<FeedState> = emptyList(),
    val activeFeedId: String? = null,
    val mode: String = "rule",
    val selections: Map<String, String> = emptyMap(),
    /** 用户手动选过的主策略组（feedId → 组名）；有记录则作节点页默认入口，不再 pickMain。 */
    val activeGroups: Map<String, String> = emptyMap(),
    val logLevel: String = "INFO",
    val latencyMethod: String = "tcp",
    val autoConnect: Boolean = false,
    val allowLan: Boolean = false,
    /** DNS 覆写：关闭时完全跟随订阅（默认、安全）；开启则用自定义 DNS 覆盖订阅。 */
    val dnsOverride: DnsOverride = DnsOverride(),
    /** 从 TLS SNI / HTTP Host 恢复域名，让分组规则对自解析（DoH）流量也生效。 */
    val sniffDomains: Boolean = true,
    val systemProxy: Boolean = true,
    val perAppMode: String = "allow",
    val perAppPackages: List<String> = emptyList(),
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

/** 指令型成员：不是节点也不是子组，由内核内建处理。 */
private val directiveMembers = setOf("DIRECT", "REJECT", "REJECT-DROP", "PASS", "COMPATIBLE", "BLOCK")

/**
 * 策略组的一个直接成员。保留订阅的原始组结构（组可以套组），而不是展平成叶子节点，
 * 这样手动选择回放给内核的 name 永远是该组的合法直接成员。
 */
sealed interface GroupMember {
    val name: String

    data class Node(val node: ProxyNode) : GroupMember {
        override val name: String get() = node.name
    }

    data class SubGroup(val group: ProxyGroup) : GroupMember {
        override val name: String get() = group.name
    }

    data class Directive(override val name: String) : GroupMember
}

data class ParsedConfig(
    val nodes: List<ProxyNode>,
    val groups: List<ProxyGroup>,
    val mainGroup: String?,
    val rules: List<ParsedRule> = emptyList(),
) {
    fun node(name: String): ProxyNode? = nodes.firstOrNull { it.name == name }

    fun groupOf(name: String): ProxyGroup? = groups.firstOrNull { it.name == name }

    /** 组的直接成员（节点 / 子组 / 指令），保留订阅原始结构，不展平。 */
    fun members(group: ProxyGroup): List<GroupMember> = group.members.map { name ->
        node(name)?.let { return@map GroupMember.Node(it) }
        groupOf(name)?.let { return@map GroupMember.SubGroup(it) }
        GroupMember.Directive(name)
    }

    /** 展平到可达的叶子节点，仅用于「整组测速」。 */
    fun leafNodes(group: ProxyGroup): List<ProxyNode> {
        val result = LinkedHashMap<String, ProxyNode>()
        val visited = mutableSetOf<String>()
        fun walk(name: String, depth: Int) {
            if (depth > 6) return
            node(name)?.let { result[name] = it; return }
            if (name in directiveMembers) return
            val child = groupOf(name) ?: return
            if (!visited.add(name)) return
            child.members.forEach { walk(it, depth + 1) }
        }
        group.members.forEach { walk(it, 0) }
        return result.values.toList()
    }

    /**
     * 沿运行时选择把某个组解析到真正在跑的叶子节点，用于首页显示当前节点与延迟。
     * [selections] 为「组名 → 该组当前直接成员」（内核视角的 live 选择）。
     */
    fun resolveLeaf(startGroup: String, selections: Map<String, String>): ProxyNode? {
        var name = selections[startGroup]
            ?: groupOf(startGroup)?.members?.firstOrNull()
            ?: return null
        repeat(8) {
            node(name)?.let { return it }
            val child = groupOf(name) ?: return null
            name = selections[child.name] ?: child.members.firstOrNull() ?: return null
        }
        return null
    }
}

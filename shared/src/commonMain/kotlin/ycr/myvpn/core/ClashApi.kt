package ycr.myvpn.core

import kotlinx.datetime.Instant
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull

/** 单条活跃连接（来自 `GET /connections`）。 */
data class ConnectionInfo(
    val id: String,
    val host: String,
    val network: String,
    val rule: String,
    val chains: List<String>,
    val upload: Long,
    val download: Long,
    val startMillis: Long?,
    /** 发起进程名（桌面端可解析；Android 下通常为空）。 */
    val process: String,
    /** 该连接实际使用的叶子节点（chains 最后一项）及其协议类型。 */
    val node: String = "",
    val nodeType: String = "",
)

/** Clash / Mihomo REST API 返回值的解析，两端后端共用，保证统计口径一致。 */
object ClashApi {

    /**
     * 解析 `GET /connections`：
     *  - `downloadTotal` / `uploadTotal`：内核启动（即本次连接）以来的累计字节数
     *  - `connections`：当前活跃连接数组，长度即活跃连接数
     */
    fun parseConnections(text: String): TrafficSnapshot? = runCatching {
        val root = Json.parseToJsonElement(text).jsonObject
        TrafficSnapshot(
            downloadTotal = root["downloadTotal"]?.jsonPrimitive?.longOrNull ?: 0L,
            uploadTotal = root["uploadTotal"]?.jsonPrimitive?.longOrNull ?: 0L,
            connections = (root["connections"] as? JsonArray)?.size ?: 0,
        )
    }.getOrNull()

    /**
     * 解析 `GET /proxies` 中每个策略组的当前成员：
     *  - 返回值为组名 → 具体节点名
     *  - 组嵌套组（例如 节点选择 → 自动选择 → 某节点）时沿 `now` 追问到叶子节点，
     *    这样 UI 展示的是真正在跑流量的节点。
     */
    fun parseSelections(text: String): Map<String, String> = runCatching {
        val proxies = Json.parseToJsonElement(text).jsonObject["proxies"]?.jsonObject
            ?: return emptyMap()
        val now = proxies.mapNotNull { (name, element) ->
            val current = (element as? JsonObject)?.get("now")?.jsonPrimitive?.contentOrNull
            if (current.isNullOrBlank()) null else name to current
        }.toMap()
        fun resolve(name: String): String {
            var current = name
            var depth = 0
            while (depth++ < 8) {
                val next = now[current] ?: return current
                if (next == current) return current
                current = next
            }
            return current
        }
        now.mapValues { (_, current) -> resolve(current) }
    }.getOrDefault(emptyMap())

    /** `GET /proxies` → 名称到类型（如 香港2 → "shadowsocks"）。 */
    fun parseProxyTypes(text: String): Map<String, String> = runCatching {
        val proxies = Json.parseToJsonElement(text).jsonObject["proxies"]?.jsonObject
            ?: return emptyMap()
        proxies.mapNotNull { (name, element) ->
            val type = (element as? JsonObject)?.get("type")?.jsonPrimitive?.contentOrNull
            if (type.isNullOrBlank()) null else name to type
        }.toMap()
    }.getOrDefault(emptyMap())

    /** 解析 `GET /connections` 的连接列表，按流量从大到小排序。 */
    fun parseConnectionList(
        text: String,
        proxyTypes: Map<String, String> = emptyMap(),
    ): List<ConnectionInfo> = runCatching {
        val root = Json.parseToJsonElement(text).jsonObject
        val connections = root["connections"] as? JsonArray ?: return emptyList()
        connections.mapNotNull { element ->
            val obj = element as? JsonObject ?: return@mapNotNull null
            val metadata = obj["metadata"] as? JsonObject ?: JsonObject(emptyMap())
            fun field(key: String): String =
                metadata[key]?.jsonPrimitive?.contentOrNull.orEmpty()

            val destination = listOf(field("destinationIP"), field("destinationPort"))
                .filter { it.isNotBlank() }
                .joinToString(":")
            val host = field("sniffHost").ifBlank { field("host") }
                .ifBlank { destination }
                .ifBlank { "UNKNOWN" }
            val chains = (obj["chains"] as? JsonArray)
                ?.mapNotNull { it.jsonPrimitive.contentOrNull }
                .orEmpty()
            val rule = listOf(field("rule"), field("rulePayload"))
                .filter { it.isNotBlank() }
                .joinToString(" ")
            ConnectionInfo(
                id = obj["id"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                host = host,
                network = field("network").uppercase(),
                rule = rule,
                chains = chains,
                upload = obj["upload"]?.jsonPrimitive?.longOrNull ?: 0L,
                download = obj["download"]?.jsonPrimitive?.longOrNull ?: 0L,
                startMillis = obj["start"]?.jsonPrimitive?.contentOrNull?.let {
                    runCatching { Instant.parse(it).toEpochMilliseconds() }.getOrNull()
                },
                process = field("process"),
                // mihomo lists chains from the leaf proxy up to the final selector:
                // ["香港 2 2倍", "节点选择", "GLOBAL"]. The leaf carries the protocol.
                node = chains.firstOrNull().orEmpty(),
                nodeType = chains.firstOrNull()?.let { proxyTypes[it] }.orEmpty(),
            )
        }.sortedWith(compareByDescending { it.upload + it.download })
    }.getOrDefault(emptyList())
}

package ycr.myvpn.core

import com.charleskorn.kaml.Yaml
import com.charleskorn.kaml.YamlList
import com.charleskorn.kaml.YamlMap
import com.charleskorn.kaml.YamlNode
import com.charleskorn.kaml.YamlScalar

/**
 * Parses the subset of a Clash / mihomo config that the UI needs for offline display.
 * Proxy groups are flattened to concrete nodes: subscription groups are presented as
 * manual (select) lists, with automatic groups resolved to their member nodes.
 */
object ClashConfigParser {

    private val infoName = Regex(
        "剩余流量|距离下次|距离下 次|套餐到期|到期时间|重置|官网|官網|訂閱|订阅|放丢失|放丟失|建議|建议|客服|网址|網址|流量|expire|traffic|剩余|距離下次",
        RegexOption.IGNORE_CASE,
    )
    private val directives = setOf("DIRECT", "REJECT", "REJECT-DROP", "PASS", "COMPATIBLE", "BLOCK")

    fun parse(text: String): ParsedConfig {
        val root = Yaml.default.parseToYamlNode(text) as? YamlMap
            ?: error("配置文件不是 YAML 对象")

        val nodes = root.get<YamlList>("proxies")
            ?.items
            .orEmpty()
            .mapNotNull(::parseProxy)
            .filterNot(::isInfoNode)
            .distinctBy { it.name }

        val nodeMap = nodes.associateBy { it.name }
        val rawGroups = root.get<YamlList>("proxy-groups")
            ?.items
            .orEmpty()
            .mapNotNull(::parseGroup)
            .distinctBy { it.name }
        val rawGroupMap = rawGroups.associateBy { it.name }

        // Show every proxy group (select / url-test / fallback / load-balance), like
        // other Clash clients; non-select groups are auto-managed and read-only in UI.
        val groups = rawGroups.mapNotNull { group ->
            val resolved = resolveMembers(group, rawGroupMap, nodeMap)
            if (resolved.isEmpty()) null else group.copy(members = resolved)
        }

        val rules = root.get<YamlList>("rules")
            ?.items
            .orEmpty()
            .mapNotNull { (it as? YamlScalar)?.content }
            .mapNotNull(::parseRule)

        val mainGroup = pickMainGroup(groups)
        Logs.i(
            "yaml",
            "parsed ${nodes.size} nodes / ${groups.size} groups / ${rules.size} rules · main=${mainGroup ?: "-"}",
        )
        return ParsedConfig(nodes = nodes, groups = groups, mainGroup = mainGroup, rules = rules)
    }

    private fun parseProxy(node: YamlNode): ProxyNode? {
        val map = node as? YamlMap ?: return null
        val name = map.getScalar("name")?.content ?: return null
        val type = map.getScalar("type")?.content ?: "unknown"
        val server = map.getScalar("server")?.content.orEmpty()
        val port = map.getScalar("port")?.content?.toIntOrNull() ?: 0
        return ProxyNode(name = name, type = type, server = server, port = port)
    }

    private fun parseGroup(node: YamlNode): ProxyGroup? {
        val map = node as? YamlMap ?: return null
        val name = map.getScalar("name")?.content ?: return null
        val type = map.getScalar("type")?.content ?: "select"
        val members = map.get<YamlList>("proxies")?.items
            .orEmpty()
            .mapNotNull { (it as? YamlScalar)?.content }
        return ProxyGroup(name = name, type = type, members = members)
    }

    private fun resolveMembers(
        group: ProxyGroup,
        groups: Map<String, ProxyGroup>,
        nodes: Map<String, ProxyNode>,
    ): List<String> {
        val result = LinkedHashSet<String>()
        val visited = mutableSetOf<String>()

        fun walk(name: String, depth: Int) {
            if (depth > 6) return
            if (name in nodes) {
                result += name
                return
            }
            if (name in directives) return
            val child = groups[name] ?: return
            if (!visited.add(name)) return
            child.members.forEach { walk(it, depth + 1) }
        }

        group.members.forEach { walk(it, 0) }
        return result.toList()
    }

    private fun pickMainGroup(groups: List<ProxyGroup>): String? {
        if (groups.isEmpty()) return null
        val preferred = listOf("节点选择", "Proxy", "PROXY", "代理", "CyberGuard", "宝可梦", "节点选择")
        groups.firstOrNull { group -> preferred.any { group.name.equals(it, ignoreCase = true) } }?.let {
            return it.name
        }
        return groups.first().name
    }

    /** 规则形如 `TYPE,PAYLOAD,TARGET[,no-resolve]`；逻辑规则（AND/OR/NOT）跳过。 */
    private fun parseRule(raw: String): ParsedRule? {
        val text = raw.trim()
        if (text.isEmpty()) return null
        val parts = text.split(',')
        val type = parts.firstOrNull()?.trim()?.uppercase().orEmpty()
        if (type in setOf("AND", "OR", "NOT", "SUB-RULE")) return null
        val target = when {
            type == "MATCH" -> parts.getOrNull(1)?.trim()
            parts.size >= 3 -> parts[2].trim()
            else -> null
        }
        return target?.takeIf { it.isNotEmpty() }?.let { ParsedRule(text, it) }
    }

    private fun isInfoNode(node: ProxyNode): Boolean =
        node.server.isBlank() ||
            node.port !in 1..65535 ||
            node.name.length > 90 ||
            infoName.containsMatchIn(node.name)
}

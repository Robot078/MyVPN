package ycr.myvpn.core

/**
 * Parses the subset of a Clash / mihomo config that the UI needs for offline display.
 * Proxy groups are flattened to concrete nodes: subscription groups are presented as
 * manual (select) lists, with automatic groups resolved to their member nodes.
 *
 * 底层 YAML 解析通过 [loadYaml]（各平台 snakeyaml）完成，与内核配置生成共用同一口径。
 */
object ClashConfigParser {

    private val infoName = Regex(
        "剩余流量|距离下次|套餐到期|到期时间|重置|官网|官網|訂閱|订阅|建議|建议|客服|网址|網址|流量|expire|traffic|剩余|距離下次",
        RegexOption.IGNORE_CASE,
    )
    private val directives = setOf("DIRECT", "REJECT", "REJECT-DROP", "PASS", "COMPATIBLE", "BLOCK")

    fun parse(text: String): ParsedConfig {
        val root = loadYaml(text) as? Map<*, *>
            ?: error("配置文件不是 YAML 对象")

        val nodes = root.list("proxies")
            .mapNotNull(::parseProxy)
            .filterNot(::isInfoNode)
            .distinctBy { it.name }

        val nodeMap = nodes.associateBy { it.name }
        val rawGroups = root.list("proxy-groups")
            .mapNotNull(::parseGroup)
            .distinctBy { it.name }
        val rawGroupNames = rawGroups.map { it.name }.toSet()

        // 保留每个组的直接成员（节点 / 子组 / 指令），不展平成叶子节点：这样手动选择回放给
        // 内核的 name 永远是该组的合法直接成员，组套组时 PUT /proxies/{group} 不会被 400 拒绝。
        val groups = rawGroups.mapNotNull { group ->
            val members = group.members.filter { member ->
                member in nodeMap || member in rawGroupNames || member in directives
            }
            if (members.isEmpty()) null else group.copy(members = members)
        }

        val rules = root.list("rules")
            .mapNotNull { (it as? String) }
            .mapNotNull(::parseRule)

        val mainGroup = pickMainGroup(groups, rules)
        Logs.i(
            "yaml",
            "parsed ${nodes.size} nodes / ${groups.size} groups / ${rules.size} rules · main=${mainGroup ?: "-"}",
        )
        return ParsedConfig(nodes = nodes, groups = groups, mainGroup = mainGroup, rules = rules)
    }

    private fun Map<*, *>.list(key: String): List<Any?> = (this[key] as? List<*>).orEmpty()

    private fun Map<*, *>.string(key: String): String? = this[key]?.toString()

    private fun parseProxy(node: Any?): ProxyNode? {
        val map = node as? Map<*, *> ?: return null
        val name = map.string("name") ?: return null
        val type = map.string("type") ?: "unknown"
        val server = map.string("server").orEmpty()
        val port = map.string("port")?.toIntOrNull() ?: 0
        return ProxyNode(name = name, type = type, server = server, port = port)
    }

    private fun parseGroup(node: Any?): ProxyGroup? {
        val map = node as? Map<*, *> ?: return null
        val name = map.string("name") ?: return null
        val type = map.string("type") ?: "select"
        val members = map.list("proxies").mapNotNull { it?.toString() }
        return ProxyGroup(name = name, type = type, members = members)
    }

    /**
     * 基于配置结构挑主策略组（而不是猜特定机场的组名），优先级：
     *  1. 规则里最后一条 MATCH / FINAL 指向的组——配置自己声明的兜底出口，最权威；
     *  2. 名字是通用约定（节点选择 / Proxy / 代理）的 select 组；
     *  3. 第一个 select 组（用户可手动切换的组通常就是主组）；
     *  4. 第一个组。
     */
    private fun pickMainGroup(groups: List<ProxyGroup>, rules: List<ParsedRule>): String? {
        if (groups.isEmpty()) return null
        val groupNames = groups.map { it.name }.toSet()

        rules.lastOrNull { it.raw.uppercase().let { r -> r.startsWith("MATCH,") || r.startsWith("FINAL,") } }
            ?.target
            ?.takeIf { it in groupNames }
            ?.let { return it }

        val commonNames = listOf("节点选择", "Proxy", "代理")
        groups.firstOrNull { it.isManual && commonNames.any { name -> it.name.equals(name, ignoreCase = true) } }
            ?.let { return it.name }

        groups.firstOrNull { it.isManual }?.let { return it.name }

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

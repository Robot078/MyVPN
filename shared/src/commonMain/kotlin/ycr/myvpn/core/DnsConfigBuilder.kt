package ycr.myvpn.core

/**
 * 根据 [DnsOverride] 生成 mihomo 的 `dns` 段。两端（Android / 桌面）共用，口径一致。
 * 行为对齐 clash-verge-rev：
 *
 * - 覆写关闭：完全不动订阅的 dns（原样返回）。
 * - 覆写开启：**字段级 merge**（不是整段替换）——取订阅原有 dns，用覆写里「已设置」的字段
 *   逐个覆盖同名键，订阅里存在而覆写没给（或给了空值）的键原样保留。
 *   「已设置」判定（对齐 verge 的 `is_set`）：null / 空串 / 空列表 / 空对象 / **布尔 false** 都算
 *   未设置、不覆盖；非空字符串 / 非空列表 / 非空对象 / 布尔 true 才覆盖。
 *
 * 返回的是可直接塞进 YAML 的 Map / List / 标量结构。
 */
object DnsConfigBuilder {

    fun build(override: DnsOverride, subscriptionDns: Any?): Map<String, Any?>? {
        val subDns = asStringMap(subscriptionDns)
        if (!override.enabled) {
            // 跟随订阅：原样返回（可能为 null，表示订阅没有 dns 段，交给内核默认）。
            return subDns
        }
        // 字段级 merge：订阅 dns 为底，覆写里「已设置」的字段覆盖同名键。
        val dns = LinkedHashMap<String, Any?>()
        subDns?.let { dns.putAll(it) }
        val oldListen = (subDns?.get("listen") as? String)?.trim().orEmpty()
        buildOverride(override).forEach { (key, value) ->
            if (isSet(value)) dns[key] = value
        }
        val newListen = (dns["listen"] as? String)?.trim().orEmpty()
        pruneStaleSelfRef(dns, oldListen, newListen)
        ensureFakeIpRange6(dns)
        return dns
    }

    /**
     * 智能清理自指 DNS：有些订阅把 nameserver 指向内核自己的 DNS 监听端口（如
     * `udp://127.0.0.1:7874`，配合订阅自带的 `listen: 127.0.0.1:7874`）。覆写改了 listen 后，
     * 这些自指项仍指向旧端口，而那里已无服务 → 解析 connection refused → 断网。
     * 因此：当 listen 被覆写改动时，从各 nameserver 列表里剔除指向「旧 listen 端口」的自指项；
     * 剔除后列表为空则删掉该键，交还内核默认行为。
     */
    private fun pruneStaleSelfRef(dns: MutableMap<String, Any?>, oldListen: String, newListen: String) {
        if (oldListen.isBlank() || oldListen == newListen) return
        val stalePort = oldListen.substringAfterLast(':', "").trim()
        if (stalePort.isBlank()) return
        val keys = listOf("proxy-server-nameserver", "nameserver", "fallback", "default-nameserver", "direct-nameserver")
        keys.forEach { key ->
            val list = dns[key] as? List<*> ?: return@forEach
            val kept = list.filterNot { item ->
                val s = (item as? String)?.trim().orEmpty()
                s.isNotEmpty() && isLoopbackPort(s, stalePort)
            }
            if (kept.isEmpty()) dns.remove(key) else dns[key] = kept
        }
    }

    /** 判断一个 nameserver 字符串是否是「指向本机回环的 stalePort 端口」的自指项。 */
    private fun isLoopbackPort(server: String, port: String): Boolean {
        if (!server.contains(":$port")) return false
        val s = server.lowercase()
        return s.contains("127.0.0.1") || s.contains("[::1]") || s.contains("localhost")
    }

    /** 对齐 verge 的 is_set：null / 空串 / 空列表 / 空对象 / 布尔 false 均视为「未设置」。 */
    private fun isSet(value: Any?): Boolean = when (value) {
        null -> false
        is Boolean -> value
        is String -> value.trim().isNotEmpty()
        is List<*> -> value.isNotEmpty()
        is Map<*, *> -> value.isNotEmpty()
        else -> true
    }

    /** 合并后若 ipv6 开 + fake-ip 模式 + fake-ip-range6 缺失，补一个默认值，否则 AAAA 解析会失败。 */
    private fun ensureFakeIpRange6(dns: MutableMap<String, Any?>) {
        val ipv6 = dns["ipv6"] as? Boolean ?: false
        val isFakeIp = (dns["enhanced-mode"] as? String)?.let { it == "fake-ip" } ?: true
        val range6Missing = (dns["fake-ip-range6"] as? String).isNullOrBlank()
        if (ipv6 && isFakeIp && range6Missing) {
            dns["fake-ip-range6"] = "2001:2::0/64"
        }
    }

    @Suppress("UNCHECKED_CAST")
    private fun asStringMap(raw: Any?): LinkedHashMap<String, Any?>? = when (raw) {
        null -> null
        is Map<*, *> -> LinkedHashMap<String, Any?>().apply {
            raw.forEach { (k, v) -> if (k != null) put(k.toString(), v) }
        }
        else -> null
    }

    /**
     * 生成覆写字段的全量 map（对齐 verge 前端「全部字段都产出」），由上面的 [build] 再用
     * [isSet] 过滤决定哪些真正写入。布尔与标量始终产出；列表 / 对象可能为空（空则被过滤）。
     */
    private fun buildOverride(o: DnsOverride): Map<String, Any?> {
        val dns = LinkedHashMap<String, Any?>()
        dns["enable"] = o.enable
        dns["listen"] = o.listen.trim()
        dns["ipv6"] = o.ipv6
        dns["enhanced-mode"] = o.enhancedMode
        if (o.fakeIpRange.isNotBlank()) dns["fake-ip-range"] = o.fakeIpRange.trim()
        if (o.fakeIpRangeV6.isNotBlank()) dns["fake-ip-range6"] = o.fakeIpRangeV6.trim()
        dns["fake-ip-filter-mode"] = o.fakeIpFilterMode
        dns["prefer-h3"] = o.preferH3
        dns["respect-rules"] = o.respectRules
        dns["use-hosts"] = o.useHosts
        dns["use-system-hosts"] = o.useSystemHosts
        dns["direct-nameserver-follow-policy"] = o.directFollowPolicy

        csv(o.defaultNameserver)?.let { dns["default-nameserver"] = it }
        csv(o.nameserver)?.let { dns["nameserver"] = it }
        csv(o.fallback)?.let { dns["fallback"] = it }
        csv(o.proxyServerNameserver)?.let { dns["proxy-server-nameserver"] = it }
        csv(o.directNameserver)?.let { dns["direct-nameserver"] = it }
        csv(o.fakeIpFilter)?.let { dns["fake-ip-filter"] = it }

        nameserverPolicy(o.nameserverPolicy)?.let { dns["nameserver-policy"] = it }
        dns["fallback-filter"] = fallbackFilter(o)
        return dns
    }

    /** 逗号分隔 → 去空白的字符串列表；全空返回 null（表示不写该字段）。 */
    private fun csv(raw: String): List<String>? =
        raw.split(',').map { it.trim() }.filter { it.isNotEmpty() }.ifEmpty { null }

    /** `domain=server1;server2` 逗号分隔多条 → Map<域名, 服务器列表或单串>。 */
    private fun nameserverPolicy(raw: String): Map<String, Any?>? {
        val entries = raw.split(',').map { it.trim() }.filter { it.contains('=') }
        if (entries.isEmpty()) return null
        val map = LinkedHashMap<String, Any?>()
        entries.forEach { entry ->
            val key = entry.substringBefore('=').trim()
            val servers = entry.substringAfter('=').split(';').map { it.trim() }.filter { it.isNotEmpty() }
            if (key.isNotEmpty() && servers.isNotEmpty()) {
                map[key] = if (servers.size == 1) servers[0] else servers
            }
        }
        return map.ifEmpty { null }
    }

    /** 回退过滤：对齐 verge，无条件生成一个非空对象（因此会整体覆盖订阅的 fallback-filter）。 */
    private fun fallbackFilter(o: DnsOverride): Map<String, Any?> {
        val f = LinkedHashMap<String, Any?>()
        f["geoip"] = o.fallbackGeoip
        if (o.fallbackGeoipCode.isNotBlank()) f["geoip-code"] = o.fallbackGeoipCode.trim()
        csv(o.fallbackIpcidr)?.let { f["ipcidr"] = it }
        csv(o.fallbackDomain)?.let { f["domain"] = it }
        return f
    }

    /** 自定义 hosts：`域名=值` 逗号分隔 → Map。值含分号或逗号时拆成列表。 */
    fun buildHosts(raw: String): Map<String, Any?>? {
        val entries = raw.split(',').map { it.trim() }.filter { it.contains('=') }
        if (entries.isEmpty()) return null
        val map = LinkedHashMap<String, Any?>()
        entries.forEach { entry ->
            val key = entry.substringBefore('=').trim()
            val value = entry.substringAfter('=').trim()
            if (key.isNotEmpty() && value.isNotEmpty()) map[key] = value
        }
        return map.ifEmpty { null }
    }
}

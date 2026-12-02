package ycr.myvpn

import org.yaml.snakeyaml.DumperOptions
import org.yaml.snakeyaml.LoaderOptions
import org.yaml.snakeyaml.Yaml
import org.yaml.snakeyaml.constructor.SafeConstructor
import ycr.myvpn.core.Logs

/** Builds the mihomo config used by the Android core process. */
object MihomoConfig {
    fun build(
        raw: String,
        mode: String,
        mixedPort: Int,
        apiPort: Int,
        secret: String,
        allowLan: Boolean,
        logLevel: String,
        dnsLevel: Int = 2,
        sniffDomains: Boolean = true,
    ): String {
        val loaderOptions = LoaderOptions().apply {
            maxAliasesForCollections = 200
            codePointLimit = 32 * 1024 * 1024
        }
        val loaded = Yaml(SafeConstructor(loaderOptions)).load<Any?>(raw)
        val source = loaded as? Map<*, *> ?: error("invalid Clash YAML")
        val map = LinkedHashMap<String, Any?>()
        source.forEach { (key, value) -> if (key is String) map[key] = value }

        listOf(
            "mixed-port", "port", "socks-port", "redir-port", "tproxy-port",
            "external-controller", "secret", "allow-lan", "bind-address",
            "mode", "log-level", "tun", "interface-name", "routing-mark",
        ).forEach(map::remove)

        map["mixed-port"] = mixedPort
        map["allow-lan"] = allowLan
        map["bind-address"] = if (allowLan) "0.0.0.0" else "127.0.0.1"
        map["mode"] = if (mode == "global") "global" else "rule"
        map["log-level"] = when (logLevel.uppercase()) {
            "SILENT" -> "silent"
            "DEBUG" -> "debug"
            "WARN" -> "warning"
            "ERROR" -> "error"
            else -> "info"
        }
        map["external-controller"] = "127.0.0.1:$apiPort"
        map["secret"] = secret

        val groups = map["proxy-groups"] as? List<*>
        val mainGroup = groups?.mapNotNull { group ->
            (group as? Map<*, *>)?.takeIf { it["type"].toString().equals("select", true) }
                ?.get("name") as? String
        }?.firstOrNull()

        // mihomo owns the TUN (see YcrVpnService) and hijacks DNS itself.
        // Level 1: subscription as-is; 2: CN via subscription / foreign via node;
        // 3: everything via the node.
        map["dns"] = buildDns(map["dns"], mainGroup, dnsLevel)
        // Browsers may resolve on their own (secure DNS) and connect by IP;
        // sniffing recovers the domain so domain-based groups still match.
        map["sniffer"] = buildSniffer(map["sniffer"], sniffDomains)
        map["profile"] = buildProfile(map["profile"])

        val rules = (map["rules"] as? List<*>)?.map { it.toString() }?.toMutableList()
            ?: mutableListOf()
        if (rules.isEmpty()) {
            rules.add("GEOIP,CN,DIRECT")
            if (mainGroup != null) rules.add("MATCH,$mainGroup")
        }
        map["rules"] = rules

        val options = DumperOptions().apply {
            defaultFlowStyle = DumperOptions.FlowStyle.BLOCK
            isPrettyFlow = true
            indent = 2
        }
        val text = Yaml(options).dump(map)
        Logs.i("core", "android config built · mixed=$mixedPort api=$apiPort rules=${rules.size}")
        return text
    }

    private fun buildSniffer(raw: Any?, enabled: Boolean): Map<String, Any?> {
        val sniffer = LinkedHashMap<String, Any?>()
        (raw as? Map<*, *>)?.forEach { (key, value) -> if (key is String) sniffer[key] = value }
        sniffer["enable"] = enabled
        if (!enabled) return sniffer
        sniffer["parse-pure-ip"] = true
        if (sniffer["sniff"] == null) {
            sniffer["sniff"] = linkedMapOf(
                "TLS" to linkedMapOf("ports" to listOf(443, 8443)),
                "HTTP" to linkedMapOf("ports" to listOf(80)),
            )
        }
        return sniffer
    }

    /**
     * mihomo 默认把用户在各策略组里点选的节点写进 cache.db，下次启动时覆盖订阅自带的
     * 默认值；订阅换掉节点后，旧选择可能指向已失效的节点，整组域名（如 www.google.com）
     * 就会一直打不开。App 只重放用户显式保存的选择，其余组必须回到订阅默认，所以关掉持久化。
     */
    private fun buildProfile(raw: Any?): Map<String, Any?> {
        val profile = LinkedHashMap<String, Any?>()
        (raw as? Map<*, *>)?.forEach { (key, value) -> if (key is String) profile[key] = value }
        profile["store-selected"] = false
        return profile
    }

    private fun buildDns(raw: Any?, mainGroup: String?, level: Int): Map<String, Any?> {
        val dns = LinkedHashMap<String, Any?>()
        (raw as? Map<*, *>)?.forEach { (key, value) -> if (key is String) dns[key] = value }
        if (dns.isEmpty()) {
            dns["enable"] = true
            dns["enhanced-mode"] = "fake-ip"
            dns["fake-ip-range"] = "198.18.0.1/16"
            dns["default-nameserver"] = listOf("223.5.5.5", "119.29.29.29")
            dns["nameserver"] = listOf("https://doh.pub/dns-query", "https://dns.alidns.com/dns-query")
        } else if (dns["enable"] == null) {
            dns["enable"] = true
        }
        if (level <= 1) return dns // 完全跟随订阅，不做任何改动
        // Node server domains must resolve without the proxy, otherwise resolving the
        // proxy's own DoH upstreams would depend on the proxy.
        if (dns["proxy-server-nameserver"] == null) {
            dns["proxy-server-nameserver"] = listOf("223.5.5.5", "119.29.29.29")
        }
        if (level >= 3 && mainGroup != null) {
            // 全部走节点：所有域名由节点的上游解析。
            dns["nameserver"] = listOf(
                "https://dns.cloudflare.com/dns-query#$mainGroup",
                "https://dns.google/dns-query#$mainGroup",
            )
            dns.remove("fallback")
            dns.remove("fallback-filter")
            return dns
        }
        // 级别 2：国内走订阅 nameserver；订阅自带的 fallback（国外 DoH）经代理查询，
        // 否则直连会超时，fallback 形同失效。
        val fallback = (dns["fallback"] as? List<*>)
            ?.mapNotNull { it as? String }
            ?.map { server ->
                if (mainGroup != null && server.contains("://") && !server.contains('#')) {
                    "$server#$mainGroup"
                } else {
                    server
                }
            }
        if (!fallback.isNullOrEmpty()) dns["fallback"] = fallback
        return dns
    }
}
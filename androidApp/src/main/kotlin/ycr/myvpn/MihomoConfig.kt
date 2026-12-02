package ycr.myvpn

import org.yaml.snakeyaml.DumperOptions
import org.yaml.snakeyaml.LoaderOptions
import org.yaml.snakeyaml.Yaml
import org.yaml.snakeyaml.constructor.SafeConstructor
import ycr.myvpn.core.ClashConfigParser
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

        // 复用 UI 侧的解析器挑主策略组，和展示 / GLOBAL 回放口径一致，避免 DNS 绑到错误的组。
        val mainGroup = ClashConfigParser.parse(raw).mainGroup

        // mihomo owns the TUN (see YcrVpnService) and hijacks DNS itself.
        // Level 1: subscription as-is; 2: CN via subscription / foreign via node;
        // 3: everything via the node.
        map["dns"] = buildDns(map["dns"], mainGroup, dnsLevel)
        // Browsers may resolve on their own (secure DNS) and connect by IP;
        // sniffing recovers the domain so domain-based groups still match.
        map["sniffer"] = buildSniffer(map["sniffer"], sniffDomains)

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

        // 打破 DNS 自举死锁：解析「代理节点的服务器域名」必须直连、不经节点，否则
        //「解析节点域名」依赖「连上节点」、而连节点又要先解析它的域名，互相等待。mihomo
        // 为此提供了 proxy-server-nameserver（专门直连解析节点域名）这一例外通道，但订阅
        // 常把它设成 udp://127.0.0.1:xxxx（指向内核自己 → 又绕回节点）而使例外失效。只有在
        // 它缺失或被设成这种自指值时才覆盖为可直连的公共 DNS，否则尊重订阅自己的配置。
        if (isSelfReferential(dns["proxy-server-nameserver"])) {
            dns["proxy-server-nameserver"] = listOf("223.5.5.5", "119.29.29.29")
        }
        // 同理 default-nameserver 是最底层 bootstrap（解析其他 DoH 服务器的域名），按 mihomo
        // 规范必须是纯 IP、直连；缺失时补一个公共 IP，使 nameserver 里的 DoH 域名能被解析出来。
        if ((dns["default-nameserver"] as? List<*>).isNullOrEmpty()) {
            dns["default-nameserver"] = listOf("223.5.5.5", "119.29.29.29")
        }

        if (level >= 3 && mainGroup != null) {
            // 全部走节点：给订阅自己的 nameserver 加上 #组，让普通域名经节点解析（不改服务器，
            // 避免写死 IP）。节点域名的解析已由上面的 proxy-server-nameserver 直连兜底，不会死锁。
            dns["nameserver"] = viaGroup(dns["nameserver"], mainGroup)
            dns.remove("fallback")
            dns.remove("fallback-filter")
            return dns
        }
        // 级别 2：国内走订阅 nameserver；订阅自带的 fallback（国外 DoH）经代理查询，
        // 否则直连会超时，fallback 形同失效。
        val fallback = viaGroup(dns["fallback"], mainGroup)
        if (!fallback.isNullOrEmpty()) dns["fallback"] = fallback
        return dns
    }

    /** 给一组 DoH/DoT nameserver 追加 `#组`，使其经该策略组解析；非 URL 形式或已带 # 的保持原样。 */
    private fun viaGroup(raw: Any?, group: String?): List<String>? =
        (raw as? List<*>)
            ?.mapNotNull { it as? String }
            ?.map { server ->
                if (group != null && server.contains("://") && !server.contains('#')) {
                    "$server#$group"
                } else {
                    server
                }
            }

    /** proxy-server-nameserver 是否缺失或自指（指向 127.0.0.1 / localhost → 绕回内核自己）。 */
    private fun isSelfReferential(raw: Any?): Boolean {
        val list = (raw as? List<*>)?.mapNotNull { it as? String }
        if (list.isNullOrEmpty()) return true
        return list.any { it.contains("127.0.0.1") || it.contains("::1") || it.contains("localhost") }
    }
}
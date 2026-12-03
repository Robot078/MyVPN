package ycr.myvpn

import org.yaml.snakeyaml.DumperOptions
import org.yaml.snakeyaml.LoaderOptions
import org.yaml.snakeyaml.Yaml
import org.yaml.snakeyaml.constructor.SafeConstructor
import ycr.myvpn.core.ClashConfigParser
import ycr.myvpn.core.DnsConfigBuilder
import ycr.myvpn.core.DnsOverride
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
        dns: DnsOverride = DnsOverride(),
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

        // 复用 UI 侧的解析器挑主策略组，用于缺省 rules 兜底。
        val mainGroup = ClashConfigParser.parse(raw).mainGroup

        // DNS：覆写关闭时跟随订阅原值，开启时用自定义配置整体覆盖。
        DnsConfigBuilder.build(dns, map["dns"])?.let { map["dns"] = it }
        if (dns.enabled) {
            DnsConfigBuilder.buildHosts(dns.hosts)?.let { map["hosts"] = it }
        }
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
}
package ycr.myvpn.core

import kotlinx.serialization.Serializable

/**
 * DNS 覆写配置，对标 Clash Verge 的「DNS 覆写」。
 *
 * [enabled] 为总开关：关闭时**完全跟随订阅自带的 DNS**（与主流 clash 客户端的默认行为一致，
 * 也最安全）；开启后，用下面这套字段生成的 `dns` 段**整体覆盖**订阅的 dns 配置。
 * 每个字段的含义见 UI 页的详细说明。空字符串 / 空列表表示「该项不写入，交给内核用默认值」。
 *
 * 字段默认值取自 mihomo / Clash Verge 的常见推荐配置。
 */
@Serializable
data class DnsOverride(
    /** 总开关。false=跟随订阅不覆写；true=用本配置覆盖订阅的 dns 段。 */
    val enabled: Boolean = false,

    /** 是否启用内核 DNS 服务（对应 dns.enable）。 */
    val enable: Boolean = true,
    /** DNS 监听地址（dns.listen），如 `:53`；留空则不写。 */
    val listen: String = ":53",
    /** 增强模式（dns.enhanced-mode）：normal / fake-ip / redir-host。 */
    val enhancedMode: String = "fake-ip",
    /** Fake-IP 地址池（dns.fake-ip-range），仅 fake-ip 模式有效。 */
    val fakeIpRange: String = "198.18.0.1/16",
    /** Fake-IP IPv6 地址池（dns.fake-ip-range6），留空则不写。 */
    val fakeIpRangeV6: String = "fdfe:dcba:9876::1/64",
    /** Fake-IP 过滤模式（dns.fake-ip-filter-mode）：blacklist / whitelist。 */
    val fakeIpFilterMode: String = "blacklist",
    /** 是否启用 IPv6 DNS 解析（dns.ipv6）。 */
    val ipv6: Boolean = true,
    /** DoH 优先用 HTTP/3（dns.prefer-h3）。 */
    val preferH3: Boolean = false,

    /** DNS 连接是否遵循路由规则（dns.respect-rules）。 */
    val respectRules: Boolean = false,
    /** 启用配置文件里的 hosts 解析（dns.use-hosts）。 */
    val useHosts: Boolean = false,
    /** 启用系统 hosts 文件解析（dns.use-system-hosts）。 */
    val useSystemHosts: Boolean = false,
    /** 直连域名服务器是否遵循 nameserver-policy（dns.direct-nameserver-follow-policy）。 */
    val directFollowPolicy: Boolean = false,

    /** 默认域名服务器（dns.default-nameserver）：用于解析其他 DNS 服务器的域名，须为纯 IP / system。逗号分隔。 */
    val defaultNameserver: String = "system, 223.6.6.6, 8.8.8.8, 2400:3200::1, 2001:4860:4860::8888",
    /** 主域名服务器（dns.nameserver）：默认的域名解析服务器。逗号分隔。 */
    val nameserver: String = "8.8.8.8, https://doh.pub/dns-query, https://dns.alidns.com/dns-query",
    /** 回退服务器（dns.fallback）：配合回退过滤，用于解析可能被污染的域名。逗号分隔。 */
    val fallback: String = "",
    /** 代理节点 DNS（dns.proxy-server-nameserver）：仅用于解析代理节点自身的域名。留空则沿用订阅。逗号分隔。 */
    val proxyServerNameserver: String = "",
    /** 直连域名服务器（dns.direct-nameserver）：直连出口的域名解析，支持 system。留空则沿用订阅。逗号分隔。 */
    val directNameserver: String = "",

    /** Fake-IP 过滤（dns.fake-ip-filter）：这些域名跳过 fake-ip、返回真实 IP。逗号分隔。 */
    val fakeIpFilter: String = "*.lan, *.local, *.arpa, time.*.com, ntp.*.com, +.market.xiaomi.com, localhost.ptlogin2.qq.com, *.msftncsi.com, www.msftconnecttest.com",
    /** 域名服务器策略（dns.nameserver-policy）：特定域名用指定 DNS。格式 `domain=server1;server2`，逗号分隔多条。 */
    val nameserverPolicy: String = "",

    /** 回退过滤开关：按 GeoIP 判断是否采用回退结果（dns.fallback-filter.geoip）。 */
    val fallbackGeoip: Boolean = true,
    /** 回退 GeoIP 国家代码（dns.fallback-filter.geoip-code），如 CN。 */
    val fallbackGeoipCode: String = "CN",
    /** 不使用回退结果的 IP 段（dns.fallback-filter.ipcidr）。逗号分隔。 */
    val fallbackIpcidr: String = "240.0.0.0/4, 0.0.0.0/32",
    /** 强制使用回退服务器的域名（dns.fallback-filter.domain）。逗号分隔。 */
    val fallbackDomain: String = "+.google.com, +.facebook.com, +.youtube.com",

    /** 自定义 hosts（dns 同级的 hosts）：`域名=IP或域名`，逗号分隔多条。 */
    val hosts: String = "",
)

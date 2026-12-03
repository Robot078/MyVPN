package ycr.myvpn.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ycr.myvpn.core.DnsOverride
import ycr.myvpn.ui.Symbols
import ycr.myvpn.ui.components.AppCard
import ycr.myvpn.ui.components.ButtonKind
import ycr.myvpn.ui.components.HackField
import ycr.myvpn.ui.components.Micro
import ycr.myvpn.ui.components.NoticeCard
import ycr.myvpn.ui.components.ScreenHeader
import ycr.myvpn.ui.components.SectionLabel
import ycr.myvpn.ui.components.YcrButton
import ycr.myvpn.ui.components.YcrIcon
import ycr.myvpn.ui.components.YcrSwitch
import ycr.myvpn.ui.theme.Mono
import ycr.myvpn.ui.theme.Ycr

/**
 * DNS 覆写设置页，对标 Clash Verge 的「DNS 覆写」，但每一项都给出详细中文说明。
 * 本地编辑一份草稿，点「保存」才写回并（若已连接）重建隧道。
 */
@Composable
fun DnsOverrideScreen(
    dns: DnsOverride,
    onSave: (DnsOverride) -> Unit,
    onBack: () -> Unit,
    wide: Boolean,
) {
    var draft by remember { mutableStateOf(dns) }

    Column(Modifier.fillMaxSize()) {
        ScreenHeader(
            title = "DNS 覆写",
            subtitle = "DNS OVERRIDE // 自定义解析",
            onBack = onBack,
            actions = {
                YcrButton(
                    "重置默认",
                    { draft = DnsOverride(enabled = draft.enabled) },
                    kind = ButtonKind.Ghost,
                    compact = true,
                )
            },
        )
        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            NoticeCard(
                "如果你不清楚这些设置的含义，请保持「启用 DNS 覆写」关闭。关闭时完全跟随订阅自带的 DNS 配置，" +
                    "这也是大多数 clash 客户端的默认行为，最稳定。只有当订阅自带 DNS 有问题（如域名解析异常、" +
                    "被污染）时，才需要开启并自定义。",
            )

            // ── 总开关 ──────────────────────────────────────────────
            DnsSwitch(
                title = "启用 DNS 覆写",
                desc = "关闭 = 完全跟随订阅（推荐）；开启 = 用下面的配置整体覆盖订阅的 DNS 段。",
                checked = draft.enabled,
                onChange = { draft = draft.copy(enabled = it) },
            )

            if (draft.enabled) {
                DnsBody(draft) { draft = it }
            }

            YcrButton(
                "保存并应用",
                { onSave(draft); onBack() },
                kind = ButtonKind.Primary,
                icon = Symbols.Check,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(8.dp))
        }
    }
}

/** 带标题 + 说明 + 开关的一行。 */
@Composable
private fun DnsSwitch(title: String, desc: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    AppCard(Modifier.fillMaxWidth(), padding = 12.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, color = Ycr.Ink, fontFamily = Mono, fontSize = 11.sp)
                Spacer(Modifier.height(4.dp))
                Text(desc, color = Ycr.Faint, fontFamily = Mono, fontSize = 8.5.sp, lineHeight = 13.sp)
            }
            Spacer(Modifier.width(10.dp))
            YcrSwitch(checked, onCheckedChange = onChange)
        }
    }
}

/** 带标题 + 说明的输入框。 */
@Composable
private fun DnsInput(
    title: String,
    desc: String,
    value: String,
    placeholder: String = "",
    singleLine: Boolean = true,
    onChange: (String) -> Unit,
) {
    AppCard(Modifier.fillMaxWidth(), padding = 12.dp) {
        Text(title, color = Ycr.Ink, fontFamily = Mono, fontSize = 11.sp)
        Spacer(Modifier.height(4.dp))
        Text(desc, color = Ycr.Faint, fontFamily = Mono, fontSize = 8.5.sp, lineHeight = 13.sp)
        Spacer(Modifier.height(8.dp))
        HackField(label = "", value = value, onValueChange = onChange, placeholder = placeholder, singleLine = singleLine)
    }
}

/** 带标题 + 说明的单选（枚举）。 */
@Composable
private fun DnsEnum(
    title: String,
    desc: String,
    options: List<Pair<String, String>>, // value to label
    selected: String,
    onChange: (String) -> Unit,
) {
    AppCard(Modifier.fillMaxWidth(), padding = 12.dp) {
        Text(title, color = Ycr.Ink, fontFamily = Mono, fontSize = 11.sp)
        Spacer(Modifier.height(4.dp))
        Text(desc, color = Ycr.Faint, fontFamily = Mono, fontSize = 8.5.sp, lineHeight = 13.sp)
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            options.forEach { (value, label) ->
                val on = value == selected
                Box(
                    Modifier
                        .background(if (on) Color(0x1400F5A0) else Color.Transparent)
                        .border(1.dp, if (on) Ycr.Green else Ycr.Line)
                        .clickable { onChange(value) }
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        label,
                        color = if (on) Ycr.Green else Ycr.Dim,
                        fontFamily = Mono,
                        fontSize = 9.sp,
                    )
                }
            }
        }
    }
}

/** 覆写开启后的所有字段。 */
@Composable
private fun DnsBody(d: DnsOverride, set: (DnsOverride) -> Unit) {
    SectionLabel("DNS 设置 // BASIC")

    DnsSwitch(
        "启用 DNS",
        "打开内核内置 DNS 服务器。关闭后内核不处理 DNS，由系统/应用自行解析，通常会导致分流与防污染失效。一般保持开启。",
        d.enable,
    ) { set(d.copy(enable = it)) }

    DnsInput(
        "DNS 监听地址",
        "内核 DNS 服务器监听的地址:端口。如 `:53` 表示监听所有网卡的 53 端口。Android TUN 模式下内核会劫持 53 端口的 DNS，通常留默认即可，不懂请留空。",
        d.listen,
        placeholder = ":53",
    ) { set(d.copy(listen = it)) }

    DnsEnum(
        "增强模式",
        "fake-ip（推荐）：给每个域名分配一个虚拟 IP，应用拿到假 IP 后连接时内核再按域名分流，能避免 DNS 泄漏、提升速度。redir-host：内核真实解析出 IP 再按 IP 路由，兼容性好但可能泄漏域名、也更易被污染。normal：仅作普通 DNS 服务器，不做增强。",
        listOf("fake-ip" to "fake-ip", "redir-host" to "redir-host", "normal" to "normal"),
        d.enhancedMode,
    ) { set(d.copy(enhancedMode = it)) }

    if (d.enhancedMode == "fake-ip") {
        DnsInput(
            "Fake-IP 地址池",
            "分配假 IP 用的网段，必须是一段不会和真实网络冲突的保留地址。默认 198.18.0.1/16。除非和你的局域网冲突，否则不要改。",
            d.fakeIpRange,
            placeholder = "198.18.0.1/16",
        ) { set(d.copy(fakeIpRange = it)) }

        DnsInput(
            "Fake-IP 地址池 (IPv6)",
            "IPv6 版本的假 IP 网段，仅在启用 IPv6 解析时有意义。不需要可留空。",
            d.fakeIpRangeV6,
            placeholder = "fdfe:dcba:9876::1/64",
        ) { set(d.copy(fakeIpRangeV6 = it)) }

        DnsEnum(
            "Fake-IP 过滤模式",
            "决定「Fake-IP 过滤」列表的含义。blacklist（黑名单，推荐）：列表里的域名不分配假 IP、走真实解析，其余都用假 IP。whitelist（白名单）：反过来，只有列表里的才用假 IP。",
            listOf("blacklist" to "黑名单", "whitelist" to "白名单"),
            d.fakeIpFilterMode,
        ) { set(d.copy(fakeIpFilterMode = it)) }
    }

    DnsSwitch(
        "IPv6 解析",
        "是否允许返回 IPv6（AAAA）解析结果。很多代理节点对 IPv6 支持不稳定，关闭可避免部分网站走 IPv6 卡顿/超时。不确定就关闭。",
        d.ipv6,
    ) { set(d.copy(ipv6 = it)) }

    DnsSwitch(
        "优先使用 HTTP/3",
        "向 DoH（DNS over HTTPS）服务器请求时优先用 HTTP/3(QUIC) 协议。更快但部分网络会屏蔽 QUIC，导致 DNS 失败。不确定就关闭。",
        d.preferH3,
    ) { set(d.copy(preferH3 = it)) }

    SectionLabel("行为开关 // BEHAVIOR")

    DnsSwitch(
        "遵循路由规则",
        "开启后，DNS 请求本身也按分流规则走（哪些 DNS 走代理、哪些直连）。关闭则 DNS 不受规则约束，直接用下面配置的服务器。开启更精细但配置不当易出问题，一般关闭。",
        d.respectRules,
    ) { set(d.copy(respectRules = it)) }

    DnsSwitch(
        "使用 Hosts",
        "启用本页最下方「自定义 Hosts」里配置的域名→IP 映射。",
        d.useHosts,
    ) { set(d.copy(useHosts = it)) }

    DnsSwitch(
        "使用系统 Hosts",
        "额外读取操作系统的 hosts 文件（如 /etc/hosts）参与解析。",
        d.useSystemHosts,
    ) { set(d.copy(useSystemHosts = it)) }

    DnsSwitch(
        "直连域名服务器遵循策略",
        "「直连域名服务器」是否也遵守下面的「域名服务器策略」。关闭时直连解析固定用直连服务器、不受策略影响。不确定就关闭。",
        d.directFollowPolicy,
    ) { set(d.copy(directFollowPolicy = it)) }

    SectionLabel("DNS 服务器 // SERVERS")

    DnsInput(
        "默认域名服务器",
        "最底层的 bootstrap 服务器：专门用来解析「其他 DNS 服务器的域名」（比如下面写了 https://dns.google，就得先知道 dns.google 的 IP）。因此这里只能填纯 IP 或 system，不能填域名。system 表示用系统 DNS。逗号分隔。",
        d.defaultNameserver,
        placeholder = "system, 223.6.6.6, 8.8.8.8",
    ) { set(d.copy(defaultNameserver = it)) }

    DnsInput(
        "域名服务器",
        "主力 DNS：绝大多数域名用这里的服务器解析。支持 UDP(8.8.8.8)、DoH(https://...)、DoT(tls://...)。可在末尾加 #策略组名 指定这条 DNS 走哪个代理组查询。逗号分隔。",
        d.nameserver,
        placeholder = "https://doh.pub/dns-query, https://dns.alidns.com/dns-query",
        singleLine = false,
    ) { set(d.copy(nameserver = it)) }

    DnsInput(
        "回退服务器",
        "配合下方「回退过滤」使用：当主服务器的解析结果被判定为「可能被污染」时，改用这里的（通常是国外 DoH）重新解析。留空则不启用回退。逗号分隔。",
        d.fallback,
        placeholder = "https://dns.google/dns-query, https://cloudflare-dns.com/dns-query",
        singleLine = false,
    ) { set(d.copy(fallback = it)) }

    DnsInput(
        "代理节点 DNS",
        "专门用来解析「代理节点自己的域名」的服务器，且这条解析走直连（不经节点）。这是打破「要连节点得先解析节点域名、解析又想走节点」死循环的关键，应填可直连的国内 DNS。逗号分隔。",
        d.proxyServerNameserver,
        placeholder = "https://doh.pub/dns-query, tls://223.5.5.5",
        singleLine = false,
    ) { set(d.copy(proxyServerNameserver = it)) }

    DnsInput(
        "直连域名服务器",
        "被判定为「直连」的流量，其域名用这里的服务器解析（通常是国内 DNS，解析到就近的国内 IP）。支持 system。逗号分隔。",
        d.directNameserver,
        placeholder = "system, 223.6.6.6",
    ) { set(d.copy(directNameserver = it)) }


    if (d.enhancedMode == "fake-ip") {
        DnsInput(
            "Fake-IP 过滤",
            "这些域名跳过 fake-ip、返回真实 IP。一般放：局域网域名、需要真实 IP 的服务（测速、STUN、部分 App 的连通性检测）。逗号分隔，支持 * 和 + 通配。",
            d.fakeIpFilter,
            placeholder = "*.lan, *.local, time.*.com, +.market.xiaomi.com",
            singleLine = false,
        ) { set(d.copy(fakeIpFilter = it)) }
    }

    DnsInput(
        "域名服务器策略",
        "给特定域名指定专用 DNS，优先级最高。格式 `域名=服务器`，多个服务器用分号(;)分隔，多条规则用逗号分隔。例：+.google.com=https://dns.google/dns-query",
        d.nameserverPolicy,
        placeholder = "+.arpa=10.0.0.1, rule-set:cn=https://doh.pub/dns-query",
        singleLine = false,
    ) { set(d.copy(nameserverPolicy = it)) }

    SectionLabel("回退过滤 // FALLBACK FILTER")

    NoticeCard("「回退过滤」决定主服务器的结果何时被判为「被污染」而改用回退服务器。只有上面配置了「回退服务器」时才生效。")

    DnsSwitch(
        "GeoIP 过滤",
        "开启后：主服务器解析出的 IP 若不属于下面的「GeoIP 国家代码」(如非 CN)，就认为可能被污染，改用回退服务器的结果。这是经典的「国内 DNS 给国内 IP 就用，给了国外 IP 就怀疑被污染」策略。",
        d.fallbackGeoip,
    ) { set(d.copy(fallbackGeoip = it)) }

    DnsInput(
        "GeoIP 国家代码",
        "GeoIP 过滤的基准国家。国内用户填 CN：解析结果是 CN 的 IP 就直接采用，非 CN 则走回退。",
        d.fallbackGeoipCode,
        placeholder = "CN",
    ) { set(d.copy(fallbackGeoipCode = it)) }

    DnsInput(
        "回退 IP CIDR",
        "命中这些 IP 段的解析结果，强制判为「被污染」、改用回退服务器。常用于屏蔽运营商/墙返回的特定假 IP 段。逗号分隔。",
        d.fallbackIpcidr,
        placeholder = "240.0.0.0/4, 0.0.0.0/32",
        singleLine = false,
    ) { set(d.copy(fallbackIpcidr = it)) }

    DnsInput(
        "回退域名",
        "这些域名直接强制用回退服务器解析，不经 GeoIP 判断。通常放确定被污染、必须用国外 DNS 的域名。逗号分隔，支持 + 通配。",
        d.fallbackDomain,
        placeholder = "+.google.com, +.facebook.com, +.youtube.com",
        singleLine = false,
    ) { set(d.copy(fallbackDomain = it)) }

    SectionLabel("Hosts // 自定义映射")

    DnsInput(
        "自定义 Hosts",
        "手动把域名映射到指定 IP 或另一个域名（需上面「使用 Hosts」开启才生效）。格式 `域名=值`，逗号分隔多条。例：test.com=1.1.1.1, baidu.com=google.com",
        d.hosts,
        placeholder = "test.com=1.1.1.1, *.clash.dev=127.0.0.1",
        singleLine = false,
    ) { set(d.copy(hosts = it)) }
}

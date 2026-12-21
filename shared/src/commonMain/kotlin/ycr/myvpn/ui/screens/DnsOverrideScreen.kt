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
import androidx.compose.runtime.mutableStateMapOf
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
    val editing = draft != dns

    Column(Modifier.fillMaxSize()) {
        ScreenHeader(
            title = "DNS 覆写",
            subtitle = "DNS OVERRIDE // 自定义解析",
            onBack = onBack,
            actions = {
                when {
                    // 有未保存改动：显示「保存」
                    editing -> YcrButton(
                        "保存",
                        { onSave(draft); onBack() },
                        kind = ButtonKind.Primary,
                        icon = Symbols.Check,
                        compact = true,
                    )
                    // 无改动 + 覆写开启：显示「重置默认」
                    draft.enabled -> YcrButton(
                        "重置默认",
                        { draft = DnsOverride(enabled = true) },
                        kind = ButtonKind.Ghost,
                        compact = true,
                    )
                    // 无改动 + 覆写关闭：右上角不展示任何按钮
                }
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

            Spacer(Modifier.height(8.dp))
        }
    }
}

/** 可折叠分组：标题行（点击展开/收起）+ 内容。默认展开。 */
@Composable
private fun CollapsibleSection(
    title: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    content: @Composable () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable { onToggle() }
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SectionLabel(title, Modifier.weight(1f))
        YcrIcon(
            if (expanded) Symbols.Arrowup else Symbols.Arrowdown,
            Ycr.Faint,
            14.dp,
        )
    }
    if (expanded) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            content()
        }
    }
}

/** 说明块：一句主描述 + 可选的要点列表（每条带 · 前缀、独立成行、悬挂缩进）。 */
@Composable
private fun DescBlock(desc: String, points: List<String> = emptyList()) {
    if (desc.isNotBlank()) {
        Text(desc, color = Ycr.Faint, fontFamily = Mono, fontSize = 8.5.sp, lineHeight = 14.sp)
    }
    points.forEach { point ->
        Spacer(Modifier.height(3.dp))
        Row {
            Text("·", color = Ycr.Dim, fontFamily = Mono, fontSize = 8.5.sp, lineHeight = 14.sp)
            Spacer(Modifier.width(5.dp))
            Text(point, color = Ycr.Faint, fontFamily = Mono, fontSize = 8.5.sp, lineHeight = 14.sp)
        }
    }
}

/** 带标题 + 说明 + 开关的一行。 */
@Composable
private fun DnsSwitch(
    title: String,
    desc: String,
    checked: Boolean,
    points: List<String> = emptyList(),
    onChange: (Boolean) -> Unit,
) {
    AppCard(Modifier.fillMaxWidth(), padding = 12.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, color = Ycr.Ink, fontFamily = Mono, fontSize = 11.sp)
                Spacer(Modifier.height(5.dp))
                DescBlock(desc, points)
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
    points: List<String> = emptyList(),
    onChange: (String) -> Unit,
) {
    AppCard(Modifier.fillMaxWidth(), padding = 12.dp) {
        Text(title, color = Ycr.Ink, fontFamily = Mono, fontSize = 11.sp)
        Spacer(Modifier.height(5.dp))
        DescBlock(desc, points)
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
    points: List<String> = emptyList(),
    onChange: (String) -> Unit,
) {
    AppCard(Modifier.fillMaxWidth(), padding = 12.dp) {
        Text(title, color = Ycr.Ink, fontFamily = Mono, fontSize = 11.sp)
        Spacer(Modifier.height(5.dp))
        DescBlock(desc, points)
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
    // 各分组的展开状态（UI 状态，默认展开）。
    val expanded = remember { mutableStateMapOf("basic" to true, "behavior" to true, "servers" to true, "fallback" to true, "hosts" to true) }
    fun toggle(key: String) { expanded[key] = !(expanded[key] ?: true) }

    CollapsibleSection("DNS 设置 // BASIC", expanded["basic"] == true, { toggle("basic") }) {
    DnsSwitch(
        "启用 DNS",
        "打开内核内置 DNS 服务器。",
        d.enable,
        points = listOf(
            "关闭后内核不处理 DNS，由系统 / 应用自行解析",
            "通常会导致分流与防污染失效，一般保持开启",
        ),
    ) { set(d.copy(enable = it)) }

    DnsInput(
        "DNS 监听地址",
        "内核 DNS 服务器监听的「地址:端口」。",
        d.listen,
        placeholder = ":53",
        points = listOf(
            "如 :53 表示监听所有网卡的 53 端口",
            "Android TUN 模式下内核会劫持 53 端口 DNS，通常留默认即可",
            "不懂请留空（留空时沿用订阅自带的监听地址）",
        ),
    ) { set(d.copy(listen = it)) }

    DnsEnum(
        "增强模式",
        "决定内核如何把域名交给应用：",
        listOf("fake-ip" to "fake-ip", "redir-host" to "redir-host", "normal" to "normal"),
        d.enhancedMode,
        points = listOf(
            "fake-ip（推荐）：给每个域名分配一个虚拟 IP，应用连接时内核再按域名分流，避免 DNS 泄漏、速度快",
            "redir-host：内核真实解析出 IP 再按 IP 路由，兼容性好，但可能泄漏域名、也更易被污染",
            "normal：仅作普通 DNS 服务器，不做增强",
        ),
    ) { set(d.copy(enhancedMode = it)) }

    if (d.enhancedMode == "fake-ip") {
        DnsInput(
            "Fake-IP 地址池",
            "分配虚拟 IP 用的网段，必须是不会和真实网络冲突的保留地址。",
            d.fakeIpRange,
            placeholder = "198.18.0.1/16",
            points = listOf(
                "默认 198.18.0.1/16",
                "除非和你的局域网网段冲突，否则不要改",
            ),
        ) { set(d.copy(fakeIpRange = it)) }

        DnsInput(
            "Fake-IP 地址池 (IPv6)",
            "IPv6 版本的虚拟 IP 网段，仅在启用「IPv6 解析」时有意义。",
            d.fakeIpRangeV6,
            placeholder = "fdfe:dcba:9876::1/64",
            points = listOf("不需要 IPv6 可留空"),
        ) { set(d.copy(fakeIpRangeV6 = it)) }

        DnsEnum(
            "Fake-IP 过滤模式",
            "决定「Fake-IP 过滤」列表的含义：",
            listOf("blacklist" to "黑名单", "whitelist" to "白名单"),
            d.fakeIpFilterMode,
            points = listOf(
                "黑名单（推荐）：列表里的域名走真实解析，其余都用虚拟 IP",
                "白名单：反过来，只有列表里的域名才用虚拟 IP",
            ),
        ) { set(d.copy(fakeIpFilterMode = it)) }
    }

    DnsSwitch(
        "IPv6 解析",
        "是否允许返回 IPv6（AAAA）解析结果。",
        d.ipv6,
        points = listOf(
            "很多代理节点对 IPv6 支持不稳定",
            "关闭可避免部分网站走 IPv6 卡顿 / 超时，不确定就关闭",
        ),
    ) { set(d.copy(ipv6 = it)) }

    DnsSwitch(
        "优先使用 HTTP/3",
        "向 DoH 服务器请求时优先用 HTTP/3 (QUIC) 协议。",
        d.preferH3,
        points = listOf(
            "更快，但部分网络会屏蔽 QUIC，导致 DNS 失败",
            "不确定就关闭",
        ),
    ) { set(d.copy(preferH3 = it)) }
    }

    CollapsibleSection("行为开关 // BEHAVIOR", expanded["behavior"] == true, { toggle("behavior") }) {
    DnsSwitch(
        "遵循路由规则",
        "DNS 请求本身是否也按分流规则走。",
        d.respectRules,
        points = listOf(
            "开启：哪些 DNS 走代理、哪些直连，都按规则判定，更精细",
            "关闭：DNS 不受规则约束，直接用下面配置的服务器",
            "配置不当易出问题，一般关闭",
        ),
    ) { set(d.copy(respectRules = it)) }

    DnsSwitch(
        "使用 Hosts",
        "启用本页最下方「自定义 Hosts」里配置的「域名 → IP」映射。",
        d.useHosts,
    ) { set(d.copy(useHosts = it)) }

    DnsSwitch(
        "使用系统 Hosts",
        "额外读取操作系统的 hosts 文件（如 /etc/hosts）参与解析。",
        d.useSystemHosts,
    ) { set(d.copy(useSystemHosts = it)) }

    DnsSwitch(
        "直连域名服务器遵循策略",
        "「直连域名服务器」是否也遵守下面的「域名服务器策略」。",
        d.directFollowPolicy,
        points = listOf(
            "关闭：直连解析固定用直连服务器，不受策略影响",
            "不确定就关闭",
        ),
    ) { set(d.copy(directFollowPolicy = it)) }
    }

    CollapsibleSection("DNS 服务器 // SERVERS", expanded["servers"] == true, { toggle("servers") }) {

    DnsInput(
        "默认域名服务器",
        "最底层的 bootstrap 服务器，专门用来解析「其他 DNS 服务器的域名」。",
        d.defaultNameserver,
        placeholder = "system, 223.6.6.6, 8.8.8.8",
        singleLine = false,
        points = listOf(
            "例：下面填了 https://dns.google，就得先知道 dns.google 的 IP",
            "只能填纯 IP 或 system，不能填域名",
            "system 表示用系统 DNS；多个用逗号分隔",
        ),
    ) { set(d.copy(defaultNameserver = it)) }

    DnsInput(
        "域名服务器",
        "主力 DNS：绝大多数域名用这里的服务器解析。",
        d.nameserver,
        placeholder = "https://doh.pub/dns-query, https://dns.alidns.com/dns-query",
        singleLine = false,
        points = listOf(
            "支持 UDP (8.8.8.8)、DoH (https://...)、DoT (tls://...)",
            "可在末尾加 #策略组名，指定这条 DNS 走哪个代理组查询",
            "多个用逗号分隔",
        ),
    ) { set(d.copy(nameserver = it)) }

    DnsInput(
        "回退服务器",
        "配合下方「回退过滤」使用：主服务器结果被判为「可能被污染」时，改用这里的（通常是国外 DoH）重新解析。",
        d.fallback,
        placeholder = "https://dns.google/dns-query, https://cloudflare-dns.com/dns-query",
        singleLine = false,
        points = listOf("留空则不启用回退；多个用逗号分隔"),
    ) { set(d.copy(fallback = it)) }

    DnsInput(
        "代理节点 DNS",
        "专门解析「代理节点自己的域名」的服务器，且这条解析走直连（不经节点）。",
        d.proxyServerNameserver,
        placeholder = "https://doh.pub/dns-query, tls://223.5.5.5",
        singleLine = false,
        points = listOf(
            "打破「连节点要先解析节点域名、解析又想走节点」死循环的关键",
            "应填可直连的国内 DNS；多个用逗号分隔",
            "留空时：若订阅自带的值指向内核旧监听端口（改了 DNS 监听地址后会失效），本应用会自动剔除该失效项，改由「默认域名服务器」解析节点域名，避免断网",
        ),
    ) { set(d.copy(proxyServerNameserver = it)) }

    DnsInput(
        "直连域名服务器",
        "被判定为「直连」的流量，其域名用这里的服务器解析（通常是国内 DNS，解析到就近的国内 IP）。",
        d.directNameserver,
        placeholder = "system, 223.6.6.6",
        points = listOf("支持 system；多个用逗号分隔"),
    ) { set(d.copy(directNameserver = it)) }


    if (d.enhancedMode == "fake-ip") {
        DnsInput(
            "Fake-IP 过滤",
            "这些域名跳过虚拟 IP、返回真实 IP。",
            d.fakeIpFilter,
            placeholder = "*.lan, *.local, time.*.com, +.market.xiaomi.com",
            singleLine = false,
            points = listOf(
                "一般放：局域网域名、需要真实 IP 的服务（测速、STUN、连通性检测）",
                "支持 * 和 + 通配；多个用逗号分隔",
            ),
        ) { set(d.copy(fakeIpFilter = it)) }
    }

    DnsInput(
        "域名服务器策略",
        "给特定域名指定专用 DNS，优先级最高。",
        d.nameserverPolicy,
        placeholder = "+.arpa=10.0.0.1, rule-set:cn=https://doh.pub/dns-query",
        singleLine = false,
        points = listOf(
            "格式：域名=服务器",
            "一条里多个服务器用分号 ; 分隔",
            "多条规则用逗号分隔",
            "例：+.google.com=https://dns.google/dns-query",
        ),
    ) { set(d.copy(nameserverPolicy = it)) }
    }

    CollapsibleSection("回退过滤 // FALLBACK FILTER", expanded["fallback"] == true, { toggle("fallback") }) {

    NoticeCard("「回退过滤」决定主服务器的结果何时被判为「被污染」而改用回退服务器。只有上面配置了「回退服务器」时才生效。")

    DnsSwitch(
        "GeoIP 过滤",
        "按解析结果的归属地判断是否可能被污染。",
        d.fallbackGeoip,
        points = listOf(
            "开启后：主服务器解析出的 IP 若不属于下面的「GeoIP 国家代码」（如非 CN），就改用回退服务器",
            "即经典的「国内 DNS 给国内 IP 就用，给了国外 IP 就怀疑被污染」策略",
        ),
    ) { set(d.copy(fallbackGeoip = it)) }

    DnsInput(
        "GeoIP 国家代码",
        "GeoIP 过滤的基准国家。",
        d.fallbackGeoipCode,
        placeholder = "CN",
        points = listOf("国内用户填 CN：解析结果是 CN 的 IP 就直接采用，非 CN 则走回退"),
    ) { set(d.copy(fallbackGeoipCode = it)) }

    DnsInput(
        "回退 IP CIDR",
        "命中这些 IP 段的解析结果，强制判为「被污染」、改用回退服务器。",
        d.fallbackIpcidr,
        placeholder = "240.0.0.0/4, 0.0.0.0/32",
        singleLine = false,
        points = listOf(
            "常用于屏蔽运营商 / 墙返回的特定假 IP 段",
            "多个用逗号分隔",
        ),
    ) { set(d.copy(fallbackIpcidr = it)) }

    DnsInput(
        "回退域名",
        "这些域名直接强制用回退服务器解析，不经 GeoIP 判断。",
        d.fallbackDomain,
        placeholder = "+.google.com, +.facebook.com, +.youtube.com",
        singleLine = false,
        points = listOf(
            "通常放确定被污染、必须用国外 DNS 的域名",
            "支持 + 通配；多个用逗号分隔",
        ),
    ) { set(d.copy(fallbackDomain = it)) }
    }

    CollapsibleSection("Hosts // 自定义映射", expanded["hosts"] == true, { toggle("hosts") }) {

    DnsInput(
        "自定义 Hosts",
        "手动把域名映射到指定 IP 或另一个域名（需上面「使用 Hosts」开启才生效）。",
        d.hosts,
        placeholder = "test.com=1.1.1.1, *.clash.dev=127.0.0.1",
        singleLine = false,
        points = listOf(
            "格式：域名=值；多条用逗号分隔",
            "例：test.com=1.1.1.1, baidu.com=google.com",
        ),
    ) { set(d.copy(hosts = it)) }
    }
}

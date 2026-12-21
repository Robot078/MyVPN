package ycr.myvpn.ui.screens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import ycr.myvpn.core.AppRepository
import ycr.myvpn.core.AppState
import ycr.myvpn.core.GroupMember
import ycr.myvpn.core.Logs
import ycr.myvpn.core.ParsedConfig
import ycr.myvpn.core.ProxyGroup
import ycr.myvpn.core.ProxyNode
import ycr.myvpn.ui.Symbols
import ycr.myvpn.ui.components.AppCard
import ycr.myvpn.ui.components.BottomSheetPanel
import ycr.myvpn.ui.components.CountryBadge
import ycr.myvpn.ui.components.DialogPanel
import ycr.myvpn.ui.components.DottedDivider
import ycr.myvpn.ui.components.KeyValue
import ycr.myvpn.ui.components.LatencyBars
import ycr.myvpn.ui.components.Micro
import ycr.myvpn.ui.components.NoticeCard
import ycr.myvpn.ui.components.OverlayScrim
import ycr.myvpn.ui.components.ScreenHeader
import ycr.myvpn.ui.components.SectionLabel
import ycr.myvpn.ui.components.YcrButton
import ycr.myvpn.ui.components.ButtonKind
import ycr.myvpn.ui.components.YcrChip
import ycr.myvpn.ui.components.YcrIcon
import ycr.myvpn.ui.components.YcrIconButton
import ycr.myvpn.ui.components.latencyLevel
import ycr.myvpn.ui.components.nodeLatencyText
import ycr.myvpn.ui.theme.Mono
import ycr.myvpn.ui.theme.Ycr

@Composable
fun NodesScreen(
    repository: AppRepository,
    state: AppState,
    config: ParsedConfig?,
    latencies: Map<String, Int?>,
    wide: Boolean,
    onOpenFeeds: () -> Unit,
) {
    val groups = config?.groups.orEmpty()
    val feedId = state.activeFeedId
    // 默认入口：优先用户上次手动选过的主组（effectiveMainGroup），否则解析器挑的 mainGroup。
    var groupName by rememberSaveable(feedId) { mutableStateOf<String?>(repository.effectiveMainGroup(feedId)) }
    var query by rememberSaveable { mutableStateOf("") }
    var sortByLatency by rememberSaveable { mutableStateOf(false) }
    var sheetNode by remember { mutableStateOf<ProxyNode?>(null) }
    var infoGroup by remember { mutableStateOf<ProxyGroup?>(null) }
    var testing by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current

    LaunchedEffect(config) {
        if (groups.isNotEmpty() && groups.none { it.name == groupName }) {
            groupName = repository.effectiveMainGroup(feedId) ?: groups.first().name
        }
    }
    val group = groups.firstOrNull { it.name == groupName } ?: groups.firstOrNull()
    val members = group?.let { config?.members(it) }.orEmpty()
        .filter { query.isBlank() || it.name.contains(query, ignoreCase = true) }
    val sorted = if (sortByLatency) {
        members.sortedWith(compareBy { latencies[it.name] ?: Int.MAX_VALUE })
    } else {
        members
    }
    // Observe the selection flows directly: a row tap updates the choice without any
    // other state change on this screen, so reading repository.state.value once would
    // leave the CURRENT/SELECTED markers stale until the screen is re-entered.
    val appState by repository.state.collectAsState()
    val liveSelections by repository.liveSelections.collectAsState()
    val selected = group?.let { g ->
        appState.selections[g.name]?.takeIf { it in g.members }
            ?: liveSelections[g.name]?.takeIf { it in g.members }
            ?: g.members.firstOrNull().orEmpty()
    }
    val selectedNode = selected?.let { config?.node(it) }
    val detail = sheetNode ?: selectedNode

    // Apply a direct member (leaf node or sub-group) to a manual group. The name is always
    // a legal direct member of the group, so PUT /proxies/{group} is never rejected.
    fun apply(memberName: String) {
        val current = group ?: return
        if (!current.isManual) return // url-test / fallback are auto-managed by the core
        repository.setSelection(current.name, memberName)
        Logs.i("proxy", "applied [$memberName] to group [${current.name}]")
        sheetNode = null
    }

    // Tap handling differs by member kind and group kind:
    //  - manual group: tapping any member selects it (node or sub-group)
    //  - auto group: tapping a node shows its detail; tapping a sub-group drills into it
    fun onMemberTap(member: GroupMember) {
        when (member) {
            is GroupMember.SubGroup ->
                if (group?.isManual == true) apply(member.name) else groupName = member.name
            is GroupMember.Node ->
                if (group?.isManual == true) apply(member.name) else sheetNode = member.node
            is GroupMember.Directive ->
                if (group?.isManual == true) apply(member.name)
        }
    }

    fun testGroup() {
        if (group == null || testing) return
        testing = true
        scope.launch {
            repository.testNodes(config?.leafNodes(group).orEmpty())
            testing = false
        }
    }

    Column(Modifier.fillMaxSize()) {
        ScreenHeader(
            title = "节点",
            subtitle = "GROUPS // ${groups.size.toString().padStart(2, '0')} · ${(config?.nodes?.size ?: 0)} NODES",
        )
        if (config == null || groups.isEmpty()) {
            EmptyNodes(onOpenFeeds)
            return@Column
        }
        if (wide) {
            Row(Modifier.fillMaxSize().padding(18.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SearchBar(query) { query = it }
                    Column(
                        Modifier
                            .weight(1f)
                            .pointerInput(Unit) {
                                awaitEachGesture {
                                    awaitFirstDown(requireUnconsumed = false)
                                    focusManager.clearFocus()
                                }
                            },
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        GroupChips(groups, group?.name) { groupName = it; feedId?.let { id -> repository.setActiveGroup(id, it) } }
                        GroupCard(group, members.size, selected, onInfo = { infoGroup = group })
                        MemberListHeader(
                            count = members.size,
                            sortByLatency = sortByLatency,
                            testing = testing,
                            onToggleSort = { sortByLatency = !sortByLatency },
                            onTest = ::testGroup,
                        )
                        MemberList(
                            members = sorted,
                            selected = selected,
                            latencies = latencies,
                            onSelect = ::onMemberTap,
                        )
                    }
                }
                Column(Modifier.width(320.dp).fillMaxHeight()) {
                    DetailPane(group, detail, latencies, canApply = group?.isManual == true, onApply = { detail?.let { apply(it.name) } }, onTest = { detail?.let { node -> scope.launch { repository.testNode(node) } } })
                }
            }
        } else {
            Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SearchBar(query) { query = it }
                Column(
                    Modifier
                        .weight(1f)
                        .pointerInput(Unit) {
                            awaitEachGesture {
                                awaitFirstDown(requireUnconsumed = false)
                                focusManager.clearFocus()
                            }
                        },
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    GroupChips(groups, group?.name) { groupName = it; feedId?.let { id -> repository.setActiveGroup(id, it) } }
                    GroupCard(group, members.size, selected, onInfo = { infoGroup = group })
                    MemberListHeader(
                        count = members.size,
                        sortByLatency = sortByLatency,
                        testing = testing,
                        onToggleSort = { sortByLatency = !sortByLatency },
                        onTest = ::testGroup,
                    )
                    Box(Modifier.weight(1f)) {
                        MemberList(
                            members = sorted,
                            selected = selected,
                            latencies = latencies,
                            onSelect = ::onMemberTap,
                        )
                    }
                }
                Text(
                    "成员切换只影响当前分组 · 默认第一个成员",
                    color = Ycr.Faint,
                    fontFamily = Mono,
                    fontSize = 8.5.sp,
                    letterSpacing = 0.8.sp,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }

    infoGroup?.let { info ->
        val groupRules = config?.rules.orEmpty().filter { it.target == info.name }
        OverlayScrim(onDismiss = { infoGroup = null }) {
            DialogPanel(
                title = "[ GROUP INFO // 分组说明 ]",
                onClose = { infoGroup = null },
                modifier = Modifier.widthIn(max = 440.dp),
                footer = {
                    Row(Modifier.fillMaxWidth().padding(14.dp)) {
                        YcrButton("关闭", { infoGroup = null }, kind = ButtonKind.Primary, modifier = Modifier.weight(1f))
                    }
                },
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        info.name,
                        color = Ycr.Ink,
                        fontFamily = Mono,
                        fontSize = 12.5.sp,
                        modifier = Modifier.weight(1f),
                    )
                    YcrChip("${info.typeLabel} · ${info.members.size}", selected = true)
                }
                Text(
                    groupMeaning(info),
                    color = Ycr.Dim,
                    fontFamily = Mono,
                    fontSize = 9.sp,
                    lineHeight = 15.sp,
                )
                if (groupRules.any { it.raw.uppercase().startsWith("MATCH,") }) {
                    NoticeCard("兜底分组：订阅规则的最后一条 MATCH 指向这里，所有未被前面规则命中的流量都会走它。")
                }
                Text(
                    "引用此分组的规则 · ${groupRules.size}",
                    color = Ycr.Green,
                    fontFamily = Mono,
                    fontSize = 9.sp,
                    letterSpacing = 0.8.sp,
                )
                if (groupRules.isEmpty()) {
                    Text(
                        "没有规则直接引用该分组。它通常作为其他分组的成员（例如「节点选择」里的自动选择），由内核按延迟/可用性自动挑选。",
                        color = Ycr.Faint,
                        fontFamily = Mono,
                        fontSize = 8.5.sp,
                        lineHeight = 14.sp,
                    )
                } else {
                    LazyColumn(Modifier.fillMaxWidth().heightIn(max = 260.dp)) {
                        items(groupRules) { rule ->
                            Text(
                                rule.raw,
                                color = Ycr.Faint,
                                fontFamily = Mono,
                                fontSize = 8.5.sp,
                                lineHeight = 13.sp,
                                modifier = Modifier.padding(vertical = 2.dp),
                            )
                        }
                    }
                }
            }
        }
    }

    if (!wide && sheetNode != null) {
        OverlayScrim(onDismiss = { sheetNode = null }, alignment = Alignment.BottomCenter) {
            BottomSheetPanel(
                onClose = { sheetNode = null },
                modifier = Modifier.widthIn(max = 390.dp),
            ) {
                Box(Modifier.align(Alignment.CenterHorizontally).width(40.dp).height(3.dp).background(Color(0xFF5A746D)))
                Spacer(Modifier.height(12.dp))
                NodeDetailContent(
                    group = group,
                    node = sheetNode,
                    latency = latencies[sheetNode?.name],
                    tested = sheetNode?.name?.let { latencies.containsKey(it) } == true,
                    canApply = group?.isManual == true,
                    onApply = { sheetNode?.let { apply(it.name) } },
                    onTest = {
                        scope.launch {
                            sheetNode?.let { repository.testNode(it) }
                        }
                    },
                    onClose = { sheetNode = null },
                )
            }
        }
    }
}

@Composable
private fun EmptyNodes(onOpenFeeds: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            "NO ACTIVE FEED",
            color = Ycr.Ink,
            fontFamily = Mono,
            fontSize = 17.sp,
            letterSpacing = 1.8.sp,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            "导入 Clash 订阅链接以加载分组与节点",
            color = Ycr.Faint,
            fontFamily = Mono,
            fontSize = 10.sp,
        )
        Spacer(Modifier.height(14.dp))
        YcrButton("导入订阅链接", onOpenFeeds, kind = ButtonKind.Primary, icon = Symbols.Add)
    }
}

@Composable
private fun SearchBar(query: String, onChange: (String) -> Unit) {
    val state = rememberTextFieldState(query)
    LaunchedEffect(state) {
        snapshotFlow { state.text.toString() }.collect { if (it != query) onChange(it) }
    }
    LaunchedEffect(query) {
        if (query != state.text.toString()) state.setTextAndPlaceCursorAtEnd(query)
    }
    Row(
        Modifier
            .fillMaxWidth()
            .height(38.dp)
            .background(Color(0xFF050A0B))
            .border(1.dp, Ycr.Line)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        YcrIcon(Symbols.Search, Ycr.Faint, 14.dp)
        Spacer(Modifier.width(8.dp))
        BasicTextField(
            state = state,
            lineLimits = TextFieldLineLimits.SingleLine,
            textStyle = TextStyle(color = Ycr.Ink, fontFamily = Mono, fontSize = 10.5.sp),
            cursorBrush = SolidColor(Ycr.Green),
            modifier = Modifier.weight(1f),
            decorator = { inner ->
                if (state.text.isEmpty()) {
                    Text(
                        "搜索节点 / 分组 / 协议…",
                        color = Ycr.Faint,
                        fontFamily = Mono,
                        fontSize = 9.5.sp,
                    )
                }
                inner()
            },
        )
        if (state.text.isNotEmpty()) {
            Spacer(Modifier.width(6.dp))
            YcrIconButton(Symbols.Close, { state.clearText() }, tint = Ycr.Faint)
        }
    }
}

@Composable
private fun GroupChips(groups: List<ProxyGroup>, selected: String?, onSelect: (String) -> Unit) {
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        groups.forEachIndexed { index, group ->
            YcrChip(
                text = "${(index + 1).toString().padStart(2, '0')} ${group.name}",
                selected = group.name == selected,
                onClick = { onSelect(group.name) },
            )
        }
    }
}

@Composable
private fun GroupCard(
    group: ProxyGroup?,
    count: Int,
    selected: String?,
    onInfo: () -> Unit,
) {
    if (group == null) return
    AppCard(Modifier.fillMaxWidth(), padding = 11.dp) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Micro("GROUP · ${group.typeLabel} · ${count} MEMBERS")
                Spacer(Modifier.height(3.dp))
                Text(
                    group.name,
                    color = Ycr.Ink,
                    fontFamily = Mono,
                    fontSize = 15.sp,
                    letterSpacing = 1.4.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Micro("CURRENT")
                Spacer(Modifier.height(3.dp))
                Text(
                    selected ?: "—",
                    color = if (selected == null) Ycr.Faint else Ycr.Green,
                    fontFamily = Mono,
                    fontSize = 10.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.widthIn(max = 160.dp),
                )
            }
            Spacer(Modifier.width(6.dp))
            GroupInfoMark(onInfo)
        }
        if (!group.isManual) {
            Spacer(Modifier.height(6.dp))
            Micro("AUTO · 由内核自动选择，不可手动切换")
        }
    }
}

@Composable
private fun MemberListHeader(
    count: Int,
    sortByLatency: Boolean,
    testing: Boolean,
    onToggleSort: () -> Unit,
    onTest: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().height(36.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Micro("MEMBERS // 成员 · $count")
        Spacer(Modifier.weight(1f))
        YcrIconButton(
            Symbols.Sort,
            onClick = onToggleSort,
            tint = if (sortByLatency) Ycr.Green else Ycr.Dim,
            active = sortByLatency,
        )
        Spacer(Modifier.width(6.dp))
        val spin = if (testing) {
            val transition = rememberInfiniteTransition(label = "testing")
            transition.animateFloat(
                initialValue = 0f,
                targetValue = 360f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 900, easing = LinearEasing),
                    repeatMode = RepeatMode.Restart,
                ),
                label = "testing-spin",
            ).value
        } else {
            0f
        }
        YcrIconButton(
            if (testing) Symbols.Refresh else Symbols.Speed,
            onClick = onTest,
            tint = if (testing) Ycr.Amber else Ycr.Green,
            active = true,
            enabled = !testing,
            iconRotation = spin,
        )
    }
}

@Composable
private fun MemberList(
    members: List<GroupMember>,
    selected: String?,
    latencies: Map<String, Int?>,
    onSelect: (GroupMember) -> Unit,
) {
    // 把连续的节点成员打包成「两列一行」；子组 / 指令各占整行。
    val rows = remember(members) { packRows(members) }
    LazyColumn(
        Modifier
            .fillMaxWidth()
            .fillMaxHeight()
            .border(1.dp, Ycr.Line)
            .background(Color(0x05000000)),
    ) {
        if (members.isEmpty()) {
            item {
                Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                    Text("NO MATCHING NODES", color = Ycr.Faint, fontFamily = Mono, fontSize = 9.5.sp)
                }
            }
        }
        items(rows, key = { it.key }) { row ->
            when (row) {
                is MemberRow.NodePair -> Row(Modifier.fillMaxWidth()) {
                    NodeCell(
                        member = row.left,
                        isSelected = row.left.name == selected,
                        latencies = latencies,
                        onClick = { onSelect(row.left) },
                        modifier = Modifier.weight(1f),
                    )
                    if (row.right != null) {
                        NodeCell(
                            member = row.right,
                            isSelected = row.right.name == selected,
                            latencies = latencies,
                            onClick = { onSelect(row.right) },
                            modifier = Modifier.weight(1f),
                        )
                    } else {
                        Spacer(Modifier.weight(1f))
                    }
                }
                is MemberRow.Sub -> {
                    SubGroupRow(
                        group = row.member.group,
                        isSelected = row.member.name == selected,
                        onClick = { onSelect(row.member) },
                    )
                    DottedDivider()
                }
                is MemberRow.Dir -> {
                    DirectiveRow(
                        name = row.member.name,
                        isSelected = row.member.name == selected,
                        onClick = { onSelect(row.member) },
                    )
                    DottedDivider()
                }
            }
        }
    }
}

/** 列表行模型：节点两两配对成一行；子组 / 指令各占整行。 */
private sealed interface MemberRow {
    val key: String
    data class NodePair(val left: GroupMember.Node, val right: GroupMember.Node?) : MemberRow {
        override val key: String get() = "pair:${left.name}|${right?.name ?: ""}"
    }
    data class Sub(val member: GroupMember.SubGroup) : MemberRow {
        override val key: String get() = "sub:${member.name}"
    }
    data class Dir(val member: GroupMember.Directive) : MemberRow {
        override val key: String get() = "dir:${member.name}"
    }
}

/** 保序打包：连续节点两两配对，子组 / 指令打断配对、各占整行。 */
private fun packRows(members: List<GroupMember>): List<MemberRow> {
    val rows = mutableListOf<MemberRow>()
    var pendingNode: GroupMember.Node? = null
    fun flush() {
        pendingNode?.let { rows += MemberRow.NodePair(it, null) }
        pendingNode = null
    }
    members.forEach { m ->
        when (m) {
            is GroupMember.Node ->
                if (pendingNode == null) pendingNode = m
                else { rows += MemberRow.NodePair(pendingNode!!, m); pendingNode = null }
            is GroupMember.SubGroup -> { flush(); rows += MemberRow.Sub(m) }
            is GroupMember.Directive -> { flush(); rows += MemberRow.Dir(m) }
        }
    }
    flush()
    return rows
}

/** 两列网格里的节点格子：国旗 + 名称（2 行居中省略号）+ 延迟。 */
@Composable
private fun NodeCell(
    member: GroupMember.Node,
    isSelected: Boolean,
    latencies: Map<String, Int?>,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val node = member.node
    val tested = latencies.containsKey(node.name)
    val latency = latencies[node.name]
    val (level, color) = latencyLevel(latency)
    Column(
        modifier
            .background(if (isSelected) Color(0x1400F5A0) else Color.Transparent)
            .then(
                if (isSelected) Modifier.border(1.dp, Ycr.LineStrong)
                else Modifier.border(1.dp, Ycr.LineFaint),
            )
            .clickable { onClick() }
            .padding(horizontal = 8.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        CountryBadge(node.name, Modifier.size(28.dp))
        Spacer(Modifier.height(6.dp))
        Text(
            node.name,
            color = Ycr.Ink,
            fontFamily = Mono,
            fontSize = 10.sp,
            lineHeight = 13.sp,
            textAlign = TextAlign.Center,
            minLines = 2,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (isSelected) {
                YcrChip("SELECTED", selected = true)
                Spacer(Modifier.width(6.dp))
            }
            Text(
                if (!tested) "--" else nodeLatencyText(latency),
                color = if (!tested) Ycr.Faint else color,
                fontFamily = Mono,
                fontSize = 10.sp,
            )
        }
    }
}

/** 子组成员行：点击进入该子组（auto 组）或选中它（manual 组）。 */
@Composable
private fun SubGroupRow(
    group: ProxyGroup,
    isSelected: Boolean,
    onClick: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(if (isSelected) Color(0x1400F5A0) else Color.Transparent)
            .then(
                if (isSelected) Modifier.border(1.dp, Ycr.LineStrong)
                else Modifier.border(1.dp, Color.Transparent),
            )
            .clickable { onClick() }
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(30.dp).background(Color(0x0800F5A0)).border(1.dp, Ycr.Line),
            contentAlignment = Alignment.Center,
        ) {
            Text("⋮⋮", color = Ycr.Dim, fontFamily = Mono, fontSize = 11.sp)
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    group.name,
                    color = Ycr.Ink,
                    fontFamily = Mono,
                    fontSize = 11.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (isSelected) {
                    Spacer(Modifier.width(6.dp))
                    YcrChip("SELECTED", selected = true)
                }
            }
            Text(
                "${group.typeLabel} · ${group.members.size} MEMBERS",
                color = Ycr.Faint,
                fontFamily = Mono,
                fontSize = 8.5.sp,
                letterSpacing = 0.7.sp,
            )
        }
        Text("›", color = Ycr.Dim, fontFamily = Mono, fontSize = 16.sp)
    }
}

/** 指令成员行（DIRECT / REJECT 等），仅在 manual 组里可选。 */
@Composable
private fun DirectiveRow(
    name: String,
    isSelected: Boolean,
    onClick: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(if (isSelected) Color(0x1400F5A0) else Color.Transparent)
            .then(
                if (isSelected) Modifier.border(1.dp, Ycr.LineStrong)
                else Modifier.border(1.dp, Color.Transparent),
            )
            .clickable { onClick() }
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(30.dp).background(Color(0x08FFFFFF)).border(1.dp, Ycr.Line),
            contentAlignment = Alignment.Center,
        ) {
            Text("#", color = Ycr.Faint, fontFamily = Mono, fontSize = 12.sp)
        }
        Spacer(Modifier.width(10.dp))
        Text(
            name,
            color = Ycr.Dim,
            fontFamily = Mono,
            fontSize = 11.sp,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (isSelected) YcrChip("SELECTED", selected = true)
    }
}

@Composable
private fun DetailPane(
    group: ProxyGroup?,
    node: ProxyNode?,
    latencies: Map<String, Int?>,
    canApply: Boolean,
    onApply: () -> Unit,
    onTest: () -> Unit,
) {
    if (node == null) {
        AppCard(Modifier.fillMaxSize(), padding = 14.dp) {
            Micro("NODE INSPECTOR")
            Spacer(Modifier.height(10.dp))
            Text(
                "选择左侧成员查看详情",
                color = Ycr.Faint,
                fontFamily = Mono,
                fontSize = 8.sp,
            )
        }
        return
    }
    val tested = latencies.containsKey(node.name)
    val latency = latencies[node.name]
    val (level, color) = latencyLevel(latency)
    AppCard(Modifier.fillMaxSize(), padding = 14.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            CountryBadge(node.name, Modifier.size(38.dp))
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    node.name,
                    color = Ycr.Ink,
                    fontFamily = Mono,
                    fontSize = 12.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    "${node.protocol} · ${group?.name ?: ""}",
                    color = Ycr.Faint,
                    fontFamily = Mono,
                    fontSize = 8.5.sp,
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            KeyValue("SERVER", node.server, Modifier.weight(1f))
            KeyValue("PORT", node.port.toString(), Modifier.weight(1f))
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            KeyValue("PROTOCOL", node.protocol, Modifier.weight(1f))
            KeyValue("GROUP", group?.name ?: "—", Modifier.weight(1f))
        }
        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                if (!tested) "--" else nodeLatencyText(latency),
                color = if (!tested) Ycr.Faint else color,
                fontFamily = Mono,
                fontSize = 24.sp,
            )
            Spacer(Modifier.width(10.dp))
            LatencyBars(if (tested) level else 0, if (tested) color else Ycr.Faint)
            Spacer(Modifier.weight(1f))
            YcrIconButton(Symbols.Speed, onTest, tint = Ycr.Green, active = true)
        }
        Spacer(Modifier.height(12.dp))
        if (canApply) {
            YcrButton(
                "APPLY → ${group?.name ?: "GROUP"}",
                onApply,
                kind = ButtonKind.Primary,
                icon = Symbols.Check,
                modifier = Modifier.fillMaxWidth(),
            )
        } else {
            Micro("AUTO GROUP · 由内核自动选择，无需手动应用")
        }
        Spacer(Modifier.height(6.dp))
        Text(
            "> endpoint ${node.server}:${node.port}",
            color = Ycr.Faint,
            fontFamily = Mono,
            fontSize = 8.5.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun NodeDetailContent(
    group: ProxyGroup?,
    node: ProxyNode?,
    latency: Int?,
    tested: Boolean,
    canApply: Boolean,
    onApply: () -> Unit,
    onTest: () -> Unit,
    onClose: () -> Unit,
) {
    if (node == null) return
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        CountryBadge(node.name, Modifier.size(34.dp))
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(
                node.name,
                color = Ycr.Ink,
                fontFamily = Mono,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                "${node.protocol} · ${group?.name ?: ""}",
                color = Ycr.Faint,
                fontFamily = Mono,
                fontSize = 8.5.sp,
            )
        }
        YcrIconButton(Symbols.Close, onClose)
    }
    Spacer(Modifier.height(10.dp))
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        YcrChip("GROUP · ${group?.name ?: "—"}", selected = true)
        Spacer(Modifier.weight(1f))
        Micro(if (canApply) "APPLY TARGET" else "AUTO GROUP")
    }
    Spacer(Modifier.height(10.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(1.dp)) {
        KeyValue("SERVER", node.server, Modifier.weight(1f))
        KeyValue("PORT", node.port.toString(), Modifier.weight(1f))
    }
    Spacer(Modifier.height(10.dp))
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            if (!tested) "--" else nodeLatencyText(latency),
            color = if (!tested) Ycr.Faint else latencyLevel(latency).second,
            fontFamily = Mono,
            fontSize = 24.sp,
        )
        Spacer(Modifier.width(10.dp))
        LatencyBars(
            if (tested) latencyLevel(latency).first else 0,
            if (tested) latencyLevel(latency).second else Ycr.Faint,
        )
        Spacer(Modifier.weight(1f))
        YcrIconButton(Symbols.Speed, onTest, tint = Ycr.Green, active = true)
    }
    Spacer(Modifier.height(12.dp))
    if (canApply) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            YcrButton("COPY", { }, compact = true, icon = Symbols.Copy, modifier = Modifier.weight(1f))
            YcrButton(
                "APPLY → ${group?.name ?: "GROUP"}",
                onApply,
                kind = ButtonKind.Primary,
                icon = Symbols.Check,
                modifier = Modifier.weight(1f),
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(
            "> apply replaces the current member of this group only",
            color = Ycr.Faint,
            fontFamily = Mono,
            fontSize = 8.5.sp,
        )
    } else {
        Text(
            "> 该分组由内核按延迟自动选择（URL-TEST / FALLBACK），不能手动指定成员。",
            color = Ycr.Faint,
            fontFamily = Mono,
            fontSize = 8.5.sp,
            lineHeight = 13.sp,
        )
    }
}


@Composable
private fun GroupInfoMark(onClick: () -> Unit) {
    Box(
        Modifier
            .size(30.dp)
            .background(Color(0x0800F5A0))
            .border(1.dp, Ycr.Line)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text("?", color = Ycr.Dim, fontFamily = Mono, fontSize = 14.sp)
    }
}

private fun groupMeaning(group: ProxyGroup): String = when (group.type.lowercase()) {
    "select" -> "手动选择分组（SELECT）：规则命中此分组时，使用你在成员列表里选中的节点；可以随时手动切换。"
    "url-test" -> "自动测速分组（URL-TEST）：内核按固定间隔测试成员延迟，自动使用延迟最低的成员；不能手动指定。"
    "fallback" -> "故障转移分组（FALLBACK）：按成员顺序使用，前一个不可用时自动切到下一个；不能手动指定。"
    "load-balance" -> "负载均衡分组（LOAD-BALANCE）：按策略把连接分散到多个成员；不能手动指定。"
    "relay" -> "链式代理分组（RELAY）：按顺序串联多个代理。"
    else -> "分组类型：${group.typeLabel}。"
}

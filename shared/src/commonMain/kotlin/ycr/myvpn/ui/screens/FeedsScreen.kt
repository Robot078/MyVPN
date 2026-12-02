package ycr.myvpn.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds
import ycr.myvpn.core.AppRepository
import ycr.myvpn.core.AppState
import ycr.myvpn.core.FeedState
import ycr.myvpn.core.LogLevel
import ycr.myvpn.core.Logs
import ycr.myvpn.core.TrafficInfo
import ycr.myvpn.platform.formatDate
import ycr.myvpn.ui.Symbols
import ycr.myvpn.ui.components.AppCard
import ycr.myvpn.ui.components.ButtonKind
import ycr.myvpn.ui.components.DialogPanel
import ycr.myvpn.ui.components.HackField
import ycr.myvpn.ui.components.Micro
import ycr.myvpn.ui.components.NoticeCard
import ycr.myvpn.ui.components.OptionRow
import ycr.myvpn.ui.components.OverlayScrim
import ycr.myvpn.ui.components.ScreenHeader
import ycr.myvpn.ui.components.SectionLabel
import ycr.myvpn.ui.components.TrafficBar
import ycr.myvpn.ui.components.YcrButton
import ycr.myvpn.ui.components.YcrChip
import ycr.myvpn.ui.components.YcrIcon
import ycr.myvpn.ui.components.YcrIconButton
import ycr.myvpn.ui.components.formatBytes
import ycr.myvpn.ui.components.intervalLabel
import ycr.myvpn.ui.components.maskUrl
import ycr.myvpn.ui.components.relativeTime
import ycr.myvpn.ui.theme.Mono
import ycr.myvpn.ui.theme.Ycr

private val intervals: List<Pair<Int?, String>> = listOf(
    null to "不自动更新",
    1 to "每 1 小时",
    2 to "每 2 小时",
    5 to "每 5 小时",
    24 to "每 1 天",
    168 to "每 1 周",
)

@Composable
fun FeedsScreen(
    repository: AppRepository,
    state: AppState,
    wide: Boolean,
    onImported: () -> Unit,
) {
    val busy by repository.busy.collectAsState()
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current
    var showAdd by remember { mutableStateOf(false) }
    var intervalFeed by remember { mutableStateOf<FeedState?>(null) }
    var deleteFeed by remember { mutableStateOf<FeedState?>(null) }
    var renameFeed by remember { mutableStateOf<FeedState?>(null) }
    var editUrlFeed by remember { mutableStateOf<FeedState?>(null) }
    var copiedFeedId by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(copiedFeedId) {
        val copied = copiedFeedId ?: return@LaunchedEffect
        delay(1600.milliseconds)
        if (copiedFeedId == copied) copiedFeedId = null
    }

    Column(Modifier.fillMaxSize()) {
        ScreenHeader(
            title = "订阅",
            subtitle = "FEEDS // ${state.feeds.size.toString().padStart(2, '0')} ACTIVE",
            actions = {
                if (busy != null) {
                    YcrChip("SYNCING…", selected = true)
                }
                YcrIconButton(Symbols.Add, { showAdd = true }, active = true, tint = Ycr.Green)
            },
        )
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            Column(
                Modifier
                    .widthIn(max = 820.dp)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                TrafficSummary(state)
                state.feeds.forEach { feed ->
                    FeedCard(
                        feed = feed,
                        active = state.activeFeedId == feed.id,
                        busy = busy == feed.id,
                        copied = copiedFeedId == feed.id,
                        onUpdate = { scope.launch { repository.updateFeed(feed.id) } },
                        onActivate = { repository.setActiveFeed(feed.id) },
                        onInterval = { intervalFeed = feed },
                        onDelete = { deleteFeed = feed },
                        onRename = { renameFeed = feed },
                        onEditUrl = { editUrlFeed = feed },
                        onCopyUrl = {
                            clipboard.setText(AnnotatedString(feed.url))
                            copiedFeedId = feed.id
                        },
                    )
                }
                if (state.feeds.isEmpty()) {
                    EmptyFeeds { showAdd = true }
                } else {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .border(1.dp, Ycr.LineStrong)
                            .clickable { showAdd = true }
                            .padding(vertical = 14.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            YcrIcon(Symbols.Add, Ycr.Green, 14.dp)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                "导入订阅链接",
                                color = Ycr.Green,
                                fontFamily = Mono,
                                fontSize = 10.5.sp,
                                letterSpacing = 0.9.sp,
                            )
                            Spacer(Modifier.width(8.dp))
                            Micro("IMPORT FEED")
                        }
                    }
                    Text(
                        "兼容 CLASH / CLASH.META / YAML 订阅 · 自动解析节点、分组与流量",
                        color = Ycr.Faint,
                        fontFamily = Mono,
                        fontSize = 8.5.sp,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }

    if (showAdd) {
        AddFeedDialog(
            busy = busy != null,
            onClose = { showAdd = false },
            repository = repository,
            onImported = {
                showAdd = false
                onImported()
            },
        )
    }

    intervalFeed?.let { feed ->
        IntervalDialog(
            selected = feed.intervalHours,
            onClose = { intervalFeed = null },
            onConfirm = { hours ->
                repository.setInterval(feed.id, hours)
                intervalFeed = null
            },
        )
    }

    deleteFeed?.let { feed ->
        OverlayScrim(onDismiss = { deleteFeed = null }) {
            DialogPanel(
                title = "[ PURGE FEED ]",
                onClose = { deleteFeed = null },
                danger = true,
                modifier = Modifier.widthIn(max = 350.dp),
                footer = {
                    Row(Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        YcrButton("取消", { deleteFeed = null }, modifier = Modifier.weight(1f))
                        YcrButton(
                            "删除",
                            {
                                val target = feed
                                deleteFeed = null
                                scope.launch { repository.deleteFeed(target.id) }
                            },
                            kind = ButtonKind.Danger,
                            icon = Symbols.Del,
                            modifier = Modifier.weight(1f),
                        )
                    }
                },
            ) {
                Text(
                    "确定删除订阅「${feed.name}」？",
                    color = Ycr.Ink,
                    fontFamily = Mono,
                    fontSize = 13.sp,
                )
                Text(
                    "节点缓存、测速记录与更新计划将一并清除，此操作不可撤销。",
                    color = Ycr.Faint,
                    fontFamily = Mono,
                    fontSize = 9.5.sp,
                    lineHeight = 16.sp,
                )
                Row(
                    Modifier.fillMaxWidth().border(1.dp, Color(0x55FF4D6D)).padding(10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(feed.name, color = Ycr.Ink, fontFamily = Mono, fontSize = 10.5.sp)
                    Micro("${feed.nodeCount} NODES", color = Ycr.Red)
                }
            }
        }
    }

    renameFeed?.let { feed ->
        EditFeedDialog(
            title = "EDIT NAME // 编辑名称",
            label = "DISPLAY NAME // 订阅名称",
            placeholder = "填写订阅名称",
            initial = feed.name,
            note = "> 仅修改本地显示名称，不影响订阅链接。",
            onClose = { renameFeed = null },
            onConfirm = { name ->
                repository.setFeedName(feed.id, name)
                renameFeed = null
            },
        )
    }

    editUrlFeed?.let { feed ->
        EditFeedDialog(
            title = "EDIT URL // 编辑链接",
            label = "SUBSCRIPTION URL // 订阅链接",
            placeholder = "https://…/subscribe?token=…",
            initial = feed.url,
            note = "> 保存后点击「立即更新」重新拉取节点与流量。",
            onClose = { editUrlFeed = null },
            onConfirm = { url ->
                repository.setFeedUrl(feed.id, url)
                editUrlFeed = null
            },
        )
    }
}

@Composable
private fun EditFeedDialog(
    title: String,
    label: String,
    placeholder: String,
    initial: String,
    note: String,
    onClose: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var value by remember(initial) { mutableStateOf(initial) }
    OverlayScrim(onDismiss = onClose) {
        DialogPanel(
            title = title,
            onClose = onClose,
            modifier = Modifier.widthIn(max = 380.dp),
            footer = {
                Row(Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    YcrButton("取消", onClose, modifier = Modifier.weight(1f))
                    YcrButton(
                        "保存",
                        { if (value.isNotBlank()) onConfirm(value) },
                        kind = ButtonKind.Primary,
                        icon = Symbols.Check,
                        enabled = value.isNotBlank() && value != initial,
                        modifier = Modifier.weight(1f),
                    )
                }
            },
        ) {
            HackField(
                label = label,
                value = value,
                onValueChange = { value = it },
                placeholder = placeholder,
            )
            Text(
                note,
                color = Ycr.Faint,
                fontFamily = Mono,
                fontSize = 8.5.sp,
                lineHeight = 14.sp,
            )
        }
    }
}

@Composable
private fun TrafficSummary(state: AppState) {
    val feeds = state.feeds
    val traffic = feeds.mapNotNull { it.traffic }
    val upload = traffic.sumOf { it.upload }
    val download = traffic.sumOf { it.download }
    val total = traffic.maxOfOrNull { it.total } ?: 0L
    val expire = feeds.mapNotNull { it.traffic?.expireSeconds }.minOrNull()
    val used = upload + download
    val fraction = if (total <= 0) 0f else (used.toDouble() / total).toFloat().coerceIn(0f, 1f)
    val next = feeds.mapNotNull { it.intervalHours }.minOrNull()
    AppCard(Modifier.fillMaxWidth(), padding = 12.dp) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Micro("订阅流量额度 · PROVIDER QUOTA")
            Micro(if (next != null) "MIN INTERVAL ${intervalLabel(next)}" else "AUTO SYNC OFF", color = Ycr.Green)
        }
        Spacer(Modifier.height(4.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                if (total > 0) formatBytes(used) else "NO DATA",
                color = Ycr.Ink,
                fontFamily = Mono,
                fontSize = 23.sp,
            )
            if (total > 0) {
                Text(
                    " / ${formatBytes(total)}",
                    color = Ycr.Faint,
                    fontFamily = Mono,
                    fontSize = 9.sp,
                    modifier = Modifier.padding(bottom = 3.dp),
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        TrafficBar(fraction)
        Spacer(Modifier.height(5.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Micro("↑ 上传 ${formatBytes(upload)}")
                Micro("↓ 下载 ${formatBytes(download)}")
            }
            Text(
                expire?.let { "EXPIRES ${formatDate(it)}" } ?: "—",
                color = Ycr.Amber,
                fontFamily = Mono,
                fontSize = 8.sp,
                letterSpacing = 0.6.sp,
            )
        }
        Spacer(Modifier.height(4.dp))
        Micro("由订阅服务商统计，与首页本次连接的会话流量无关")
    }
}

@Composable
private fun FeedCard(
    feed: FeedState,
    active: Boolean,
    busy: Boolean,
    copied: Boolean,
    onUpdate: () -> Unit,
    onActivate: () -> Unit,
    onInterval: () -> Unit,
    onDelete: () -> Unit,
    onRename: () -> Unit,
    onEditUrl: () -> Unit,
    onCopyUrl: () -> Unit,
) {
    val traffic = feed.traffic
    AppCard(
        Modifier.fillMaxWidth(),
        padding = 0.dp,
        borderColor = if (active) Ycr.LineStrong else Ycr.Line,
    ) {
        Row(
            Modifier.fillMaxWidth().padding(start = 8.dp, end = 8.dp, top = 7.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Box(
                Modifier
                    .size(40.dp)
                    .clickable(onClick = onCopyUrl),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    Modifier
                        .background(if (feed.lastError == null) Color(0x0D00F5A0) else Color(0x12FF4D6D))
                        .border(1.dp, if (feed.lastError == null) Ycr.LineStrong else Color(0x55FF4D6D))
                        .padding(7.dp),
                ) {
                    YcrIcon(Symbols.Cloud, if (feed.lastError == null) Ycr.Green else Ycr.Red, 15.dp)
                }
            }
            Spacer(Modifier.width(6.dp))
            Column(Modifier.weight(1f)) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 40.dp)
                        .clickable(onClick = onRename),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        feed.name,
                        color = Ycr.Ink,
                        fontFamily = Mono,
                        fontSize = 12.sp,
                        letterSpacing = 0.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    Spacer(Modifier.width(5.dp))
                    YcrIcon(Symbols.Edit, Ycr.Faint, 11.dp)
                    if (active) {
                        Spacer(Modifier.width(6.dp))
                        YcrChip("ACTIVE", selected = true)
                    }
                    if (copied) {
                        Spacer(Modifier.width(6.dp))
                        YcrChip("COPIED", selected = true)
                    }
                }
                Row(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 40.dp)
                        .clickable(onClick = onEditUrl),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        maskUrl(feed.url),
                        color = Ycr.Faint,
                        fontFamily = Mono,
                        fontSize = 8.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    YcrIcon(Symbols.Edit, Ycr.Faint, 10.dp)
                }
            }
            YcrIconButton(
                if (active) Symbols.Check else Symbols.Play,
                onActivate,
                tint = if (active) Ycr.Green else Ycr.Faint,
                active = active,
                touchTarget = 40.dp,
            )
        }
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "${feed.nodeCount} NODES",
                color = Ycr.Faint,
                fontFamily = Mono,
                fontSize = 8.sp,
                letterSpacing = 0.7.sp,
            )
            Spacer(Modifier.width(8.dp))
            Text("·", color = Ycr.Faint, fontSize = 8.sp)
            Spacer(Modifier.width(8.dp))
            Text(
                if (feed.lastError != null) "SYNC FAILED" else "SYNC ${relativeTime(feed.lastUpdated)}",
                color = if (feed.lastError != null) Ycr.Red else Ycr.Faint,
                fontFamily = Mono,
                fontSize = 8.sp,
                letterSpacing = 0.5.sp,
            )
            Spacer(Modifier.weight(1f))
            YcrChip("AUTO · ${intervalLabel(feed.intervalHours)}", selected = feed.intervalHours != null, onClick = onInterval)
            Spacer(Modifier.width(6.dp))
            Micro("${feed.groupCount} GROUPS")
        }
        if (traffic != null) {
            TrafficBar(
                traffic.fraction,
                Modifier.padding(horizontal = 12.dp),
                if (traffic.fraction > 0.9f) Ycr.Red else Ycr.Green,
            )
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 5.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Micro("订阅流量 ${formatBytes(traffic.used)} / ${formatBytes(traffic.total)}")
                Text(
                    traffic.expireSeconds?.let { "EXP ${formatDate(it)}" } ?: "—",
                    color = Ycr.Amber,
                    fontFamily = Mono,
                    fontSize = 8.sp,
                    letterSpacing = 0.5.sp,
                )
            }
        }
        if (feed.lastError != null) {
            Box(Modifier.padding(horizontal = 12.dp, vertical = 4.dp)) {
                NoticeCard("HTTP/解析失败 · ${feed.lastError} · 保留上次缓存节点", danger = true)
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(start = 12.dp, end = 8.dp, top = 4.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            YcrButton(
                if (busy) "SYNCING…" else "立即更新",
                onUpdate,
                compact = true,
                icon = Symbols.Refresh,
                enabled = !busy,
            )
            Spacer(Modifier.weight(1f))
            YcrIconButton(Symbols.Del, onDelete, danger = true, touchTarget = 40.dp)
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(Ycr.LineFaint))
    }
}

@Composable
private fun EmptyFeeds(onAdd: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().padding(vertical = 50.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        YcrIcon(Symbols.Cloud, Ycr.Faint, 36.dp)
        Spacer(Modifier.height(10.dp))
        Text("NO ACTIVE FEED", color = Ycr.Ink, fontFamily = Mono, fontSize = 16.sp, letterSpacing = 1.8.sp)
        Spacer(Modifier.height(6.dp))
        Text("尚未导入订阅 · 粘贴 Clash 订阅链接即可开始", color = Ycr.Faint, fontFamily = Mono, fontSize = 10.sp)
        Spacer(Modifier.height(14.dp))
        YcrButton("导入订阅链接", onAdd, kind = ButtonKind.Primary, icon = Symbols.Add)
    }
}

@Composable
private fun AddFeedDialog(
    busy: Boolean,
    onClose: () -> Unit,
    repository: AppRepository,
    onImported: () -> Unit,
) {
    var url by rememberSaveable { mutableStateOf("") }
    var name by rememberSaveable { mutableStateOf("") }
    var interval by rememberSaveable { mutableStateOf<Int?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    OverlayScrim(onDismiss = onClose) {
        DialogPanel(
            title = "[ IMPORT FEED ]",
            onClose = onClose,
            modifier = Modifier.widthIn(max = 380.dp),
            footer = {
                Row(Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    YcrButton("取消", onClose, modifier = Modifier.weight(1f))
                    YcrButton(
                        if (busy) "PARSING…" else "IMPORT",
                        {
                            if (url.isBlank()) {
                                error = "订阅链接不能为空"
                            } else {
                                error = null
                                scope.launch {
                                    val result = repository.importFeed(url, name, interval)
                                    result.onSuccess { feed ->
                                        repository.setActiveFeed(feed.id)
                                        onImported()
                                    }.onFailure {
                                        error = it.message ?: "导入失败"
                                    }
                                }
                            }
                        },
                        kind = ButtonKind.Primary,
                        icon = Symbols.Link,
                        enabled = !busy,
                        modifier = Modifier.weight(1f),
                    )
                }
            },
        ) {
            Text(
                "IMPORT A CLASH-COMPATIBLE SUBSCRIPTION",
                color = Ycr.Faint,
                fontFamily = Mono,
                fontSize = 8.5.sp,
                letterSpacing = 1.1.sp,
            )
            HackField(
                label = "SUBSCRIPTION URL // 订阅链接",
                value = url,
                onValueChange = { url = it },
                placeholder = "https://…/subscribe?token=…",
            )
            HackField(
                label = "DISPLAY NAME // 名称（可选）",
                value = name,
                onValueChange = { name = it },
                placeholder = "留空则自动识别",
            )
            Column {
                Micro("AUTO UPDATE // 更新周期")
                Spacer(Modifier.height(6.dp))
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    intervals.forEach { (hours, label) ->
                        YcrChip(label, selected = interval == hours, onClick = { interval = hours })
                    }
                }
            }
            if (error != null) {
                NoticeCard(error ?: "", danger = true)
            }
            Text(
                "> parse target · yaml_mapping v2 · subscription-userinfo\n> 兼容 Clash / Clash.Meta / 通用 YAML",
                color = Ycr.Faint,
                fontFamily = Mono,
                fontSize = 8.5.sp,
                lineHeight = 14.sp,
            )
        }
    }
}

@Composable
private fun IntervalDialog(
    selected: Int?,
    onClose: () -> Unit,
    onConfirm: (Int?) -> Unit,
) {
    var value by remember { mutableStateOf(selected) }
    OverlayScrim(onDismiss = onClose) {
        DialogPanel(
            title = "UPDATE INTERVAL // 更新周期",
            onClose = onClose,
            modifier = Modifier.widthIn(max = 350.dp),
            footer = {
                Row(Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    YcrButton("取消", onClose, modifier = Modifier.weight(1f))
                    YcrButton("确定", { onConfirm(value) }, kind = ButtonKind.Primary, icon = Symbols.Check, modifier = Modifier.weight(1f))
                }
            },
        ) {
            Column(
                Modifier.fillMaxWidth().background(Color(0xFF050A0B)).border(1.dp, Ycr.Line).padding(horizontal = 10.dp),
            ) {
                intervals.forEach { (hours, label) ->
                    OptionRow(
                        label = label,
                        meta = if (hours == null) "OFF" else intervalLabel(hours) + ":00:00",
                        selected = value == hours,
                        onClick = { value = hours },
                    )
                }
            }
            Text(
                "仅对当前订阅生效；全局默认周期在「设置 · 订阅」修改。",
                color = Ycr.Faint,
                fontFamily = Mono,
                fontSize = 8.5.sp,
                lineHeight = 14.sp,
            )
        }
    }
}

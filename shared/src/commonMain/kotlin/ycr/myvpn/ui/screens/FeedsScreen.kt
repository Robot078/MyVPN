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
import ycr.myvpn.ui.theme.YcrType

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
            subtitle = "${state.feeds.size} 个订阅",
            actions = {
                if (busy != null) {
                    YcrChip("同步中…", selected = true)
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
                title = "删除订阅",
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
                    style = YcrType.ItemTitle,
                )
                Text(
                    "节点缓存、测速记录与更新计划将一并清除，此操作不可撤销。",
                    color = Ycr.Dim,
                    style = YcrType.BodySmall,
                )
                Row(
                    Modifier.fillMaxWidth().border(1.dp, Ycr.Red.copy(alpha = 0.4f)).padding(10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(feed.name, color = Ycr.Ink, style = YcrType.MonoBody)
                    Micro("${feed.nodeCount} 个节点", color = Ycr.Red)
                }
            }
        }
    }

    renameFeed?.let { feed ->
        EditFeedDialog(
            title = "编辑订阅名称",
            label = "订阅名称",
            placeholder = "填写订阅名称",
            initial = feed.name,
            note = "仅修改本地显示名称，不影响订阅链接。",
            onClose = { renameFeed = null },
            onConfirm = { name ->
                repository.setFeedName(feed.id, name)
                renameFeed = null
            },
        )
    }

    editUrlFeed?.let { feed ->
        EditFeedDialog(
            title = "编辑订阅链接",
            label = "订阅链接",
            placeholder = "https://…/subscribe?token=…",
            initial = feed.url,
            note = "保存后点击「立即更新」重新拉取节点与流量。",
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
                style = YcrType.Caption,
            )
        }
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
                        .background(if (feed.lastError == null) Ycr.SelectedBg else Ycr.Red.copy(alpha = 0.12f))
                        .border(1.dp, if (feed.lastError == null) Ycr.SelectedBorder else Ycr.Red.copy(alpha = 0.55f))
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
                        style = YcrType.MonoTitle,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    Spacer(Modifier.width(5.dp))
                    YcrIcon(Symbols.Edit, Ycr.Faint, 11.dp)
                    if (active) {
                        Spacer(Modifier.width(6.dp))
                        YcrChip("使用中", selected = true)
                    }
                    if (copied) {
                        Spacer(Modifier.width(6.dp))
                        YcrChip("已复制", selected = true)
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
                        style = YcrType.MonoCaption,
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
                "${feed.nodeCount} 个节点",
                color = Ycr.Faint,
                style = YcrType.Caption,
            )
            Spacer(Modifier.width(8.dp))
            Text("·", color = Ycr.Faint, style = YcrType.Caption)
            Spacer(Modifier.width(8.dp))
            Text(
                if (feed.lastError != null) "同步失败" else relativeTime(feed.lastUpdated),
                color = if (feed.lastError != null) Ycr.Red else Ycr.Faint,
                style = YcrType.Caption,
            )
            Spacer(Modifier.weight(1f))
            YcrChip("自动 · ${intervalLabel(feed.intervalHours)}", selected = feed.intervalHours != null, onClick = onInterval)
            Spacer(Modifier.width(6.dp))
            Micro("${feed.groupCount} 个分组")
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
                Micro("流量 ${formatBytes(traffic.used)} / ${formatBytes(traffic.total)}")
                Text(
                    traffic.expireSeconds?.let { "到期 ${formatDate(it)}" } ?: "—",
                    color = Ycr.Amber,
                    style = YcrType.MonoCaption,
                )
            }
        }
        if (feed.lastError != null) {
            Box(Modifier.padding(horizontal = 12.dp, vertical = 4.dp)) {
                NoticeCard("同步失败 · ${feed.lastError} · 保留上次缓存节点", danger = true)
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(start = 12.dp, end = 8.dp, top = 4.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            YcrButton(
                if (busy) "同步中…" else "立即更新",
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
        Text("暂无订阅", color = Ycr.Ink, style = YcrType.CardTitle)
        Spacer(Modifier.height(6.dp))
        Text("导入 Clash 订阅链接，即可加载分组与节点", color = Ycr.Dim, style = YcrType.BodySmall)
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
            title = "导入订阅",
            onClose = onClose,
            modifier = Modifier.widthIn(max = 380.dp),
            footer = {
                Row(Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    YcrButton("取消", onClose, modifier = Modifier.weight(1f))
                    YcrButton(
                        if (busy) "解析中…" else "导入",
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
                "支持 Clash 兼容的订阅链接，并按 subscription-userinfo 读取流量信息。",
                color = Ycr.Dim,
                style = YcrType.BodySmall,
            )
            HackField(
                label = "订阅链接",
                value = url,
                onValueChange = { url = it },
                placeholder = "https://…/subscribe?token=…",
            )
            HackField(
                label = "名称（可选）",
                value = name,
                onValueChange = { name = it },
                placeholder = "留空则自动识别",
            )
            Column {
                Micro("自动更新")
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
                "兼容 Clash / Clash.Meta / 通用 YAML 配置。",
                color = Ycr.Faint,
                style = YcrType.Caption,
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
            title = "更新周期",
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
                        meta = if (hours == null) "不自动" else intervalLabel(hours),
                        selected = value == hours,
                        onClick = { value = hours },
                    )
                }
            }
            Text(
                "仅对当前订阅生效。",
                color = Ycr.Faint,
                style = YcrType.Caption,
            )
        }
    }
}

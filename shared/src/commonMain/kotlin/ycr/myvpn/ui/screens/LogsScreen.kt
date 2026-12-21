package ycr.myvpn.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okio.FileSystem
import okio.buffer
import ycr.myvpn.core.LogEntry
import ycr.myvpn.core.LogLevel
import ycr.myvpn.core.Logs
import ycr.myvpn.platform.AppPaths
import ycr.myvpn.platform.formatLogTime
import ycr.myvpn.platform.nowMillis
import ycr.myvpn.ui.Symbols
import ycr.myvpn.ui.components.Micro
import ycr.myvpn.ui.components.NoticeCard
import ycr.myvpn.ui.components.ScreenHeader
import ycr.myvpn.ui.components.YcrChip
import ycr.myvpn.ui.components.YcrIconButton
import ycr.myvpn.ui.theme.Mono
import ycr.myvpn.ui.theme.Ycr
import ycr.myvpn.ui.theme.YcrType

@Composable
fun LogsScreen(onBack: () -> Unit, wide: Boolean) {
    val all by Logs.entries.collectAsState()
    var filter by remember { mutableStateOf<LogLevel?>(null) }
    var autoScroll by remember { mutableStateOf(true) }
    var exported by remember { mutableStateOf<String?>(null) }
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val entries = if (filter == null) all else all.filter { it.level == filter }

    LaunchedEffect(entries.size, autoScroll) {
        if (autoScroll && entries.isNotEmpty()) {
            listState.animateScrollToItem(entries.lastIndex)
        }
    }

    fun export() {
        val text = entries.joinToString("\n") { entry ->
            "${formatLogTime(entry.time)}  ${entry.level.letter}/${entry.tag}: ${entry.message}"
        }
        scope.launch {
            val file = withContext(Dispatchers.IO) {
                runCatching {
                    FileSystem.SYSTEM.createDirectories(AppPaths.logDir)
                    val target = AppPaths.logDir / "export-${nowMillis()}.log"
                    FileSystem.SYSTEM.sink(target).buffer().use { it.writeUtf8(text) }
                    target
                }.onFailure { Logs.e("log", "export failed: ${it.message}") }.getOrNull()
            }
            if (file != null) {
                exported = file.toString()
                Logs.i("log", "exported ${entries.size} lines → $file")
            }
        }
    }

    Column(Modifier.fillMaxSize()) {
        ScreenHeader(
            title = "日志",
            subtitle = "控制台 · ${if (autoScroll) "实时" else "已暂停"}",
            onBack = if (wide) null else onBack,
            actions = {
                YcrIconButton(
                    Symbols.Pause,
                    onClick = { autoScroll = !autoScroll },
                    tint = if (autoScroll) Ycr.Green else Ycr.Amber,
                    active = !autoScroll,
                )
                YcrIconButton(Symbols.Del, onClick = { Logs.clear() }, danger = true)
                YcrIconButton(Symbols.Export, onClick = ::export)
            },
        )
        Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f).horizontalScroll(rememberScrollState()),
                ) {
                    YcrChip("全部", filter == null, { filter = null })
                    LogLevel.entries.forEach { level ->
                        YcrChip(level.name, filter == level, { filter = level })
                    }
                }
                YcrChip(if (autoScroll) "自动滚动 ●" else "已暂停", selected = autoScroll, onClick = { autoScroll = !autoScroll })
            }
            Box(
                Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .background(Color(0xFF030706))
                    .border(1.dp, Ycr.Line),
            ) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize().padding(horizontal = 9.dp, vertical = 7.dp),
                    verticalArrangement = Arrangement.spacedBy(1.dp),
                ) {
                    if (entries.isEmpty()) {
                        item {
                            Text(
                                "暂无匹配的日志",
                                color = Ycr.Faint,
                                style = YcrType.BodySmall,
                            )
                        }
                    }
                    items(entries, key = { "${it.time}-${it.tag}-${it.message}" }) { entry ->
                        LogLine(entry)
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Row {
                    Micro("自动滚动")
                    Spacer(Modifier.width(6.dp))
                    Text(
                        if (autoScroll) "开" else "关",
                        color = if (autoScroll) Ycr.Green else Ycr.Amber,
                        style = YcrType.Caption,
                        fontWeight = FontWeight.Medium,
                    )
                }
                Micro("缓存上限 4096")
                Text("${entries.size} 行", color = Ycr.Green, style = YcrType.Caption)
            }
            if (exported != null) {
                NoticeCard("日志已导出 → $exported")
            }
        }
    }
}

@Composable
private fun LogLine(entry: LogEntry) {
    val color = when (entry.level) {
        LogLevel.DEBUG -> Ycr.Cyan
        LogLevel.INFO -> Ycr.Green
        LogLevel.WARN -> Ycr.Amber
        LogLevel.ERROR -> Ycr.Red
    }
    Row(Modifier.fillMaxWidth()) {
        Text(
            formatLogTime(entry.time),
            color = Ycr.Faint,
            style = YcrType.MonoSmall,
            modifier = Modifier.width(112.dp),
        )
        Text(
            entry.level.letter.toString(),
            color = color,
            style = YcrType.MonoSmall,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.width(18.dp),
        )
        Text(
            entry.tag,
            color = Ycr.Dim,
            style = YcrType.MonoSmall,
            modifier = Modifier.width(66.dp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            entry.message,
            color = when (entry.level) {
                LogLevel.WARN -> Ycr.Amber
                LogLevel.ERROR -> Color(0xFFFF9AAE)
                LogLevel.DEBUG -> Ycr.Dim
                LogLevel.INFO -> Ycr.Ink
            },
            style = YcrType.MonoSmall,
            maxLines = 4,
        )
    }
}

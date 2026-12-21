package ycr.myvpn.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import ycr.myvpn.core.ConnectionInfo
import ycr.myvpn.core.protocolLabel
import ycr.myvpn.ui.theme.Mono
import ycr.myvpn.ui.theme.Ycr
import ycr.myvpn.ui.theme.YcrType
import kotlin.time.Duration.Companion.seconds

/**
 * 活跃连接面板：每秒从内核 `/connections` 拉一次明细。
 *
 * 注意：Android 上受限的 /proc/net 使内核拿不到发起方的 UID / 包名，因此 APP
 * 列通常显示 “—”；桌面端由 mihomo 解析进程名后可正常展示。
 */
@Composable
fun ConnectionsDialog(
    load: suspend () -> List<ConnectionInfo>,
    onClose: () -> Unit,
    showApp: Boolean,
) {
    var connections by remember { mutableStateOf<List<ConnectionInfo>>(emptyList()) }
    var sampled by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        while (true) {
            val latest = runCatching { load() }.getOrDefault(emptyList())
            connections = latest
            sampled = true
            delay(1.seconds)
        }
    }

    val uploadTotal = connections.sumOf { it.upload }
    val downloadTotal = connections.sumOf { it.download }

    OverlayScrim(onDismiss = onClose) {
        DialogPanel(
            title = "活跃连接 · ${connections.size}",
            onClose = onClose,
            modifier = Modifier.widthIn(max = 640.dp),
            footer = {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Micro("每秒刷新")
                    Text(
                        "↑ ${formatBytes(uploadTotal)}   ↓ ${formatBytes(downloadTotal)}",
                        color = Ycr.Green,
                        style = YcrType.MonoCaption,
                    )
                }
            },
        ) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF070D0F))
                    .border(1.dp, Ycr.LineFaint)
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (showApp) Micro("应用", Modifier.width(70.dp))
                Micro("目标 / 节点", Modifier.weight(1f))
                Text(
                    "上传 / 下载",
                    color = Ycr.Faint,
                    style = YcrType.Label,
                    textAlign = TextAlign.End,
                    modifier = Modifier.width(96.dp),
                )
            }
            if (connections.isEmpty()) {
                Text(
                    if (sampled) "暂无活跃连接" else "正在采集…",
                    color = Ycr.Faint,
                    style = YcrType.BodySmall,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp),
                    textAlign = TextAlign.Center,
                )
            } else {
                LazyColumn(Modifier.fillMaxWidth().heightIn(max = 360.dp)) {
                    items(connections, key = { it.id }) { connection ->
                        ConnectionRow(connection, showApp)
                    }
                }
            }
        }
    }
}

@Composable
private fun ConnectionRow(connection: ConnectionInfo, showApp: Boolean) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(Ycr.Panel)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.Top,
    ) {
        if (showApp) {
            Text(
                connection.process.ifBlank { "—" },
                color = if (connection.process.isBlank()) Ycr.Faint else Ycr.Dim,
                style = YcrType.MonoCaption,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.width(70.dp),
            )
        }
        Column(Modifier.weight(1f).padding(horizontal = 6.dp)) {
            Text(
                connection.host,
                color = Ycr.Ink,
                style = YcrType.MonoBody,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                listOfNotNull(
                    protocolLabel(connection.nodeType).takeIf { connection.nodeType.isNotBlank() },
                    connection.node.takeIf { it.isNotBlank() },
                ).joinToString(" · ").ifBlank { "—" },
                color = Ycr.Faint,
                style = YcrType.Caption,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Column(Modifier.width(96.dp), horizontalAlignment = Alignment.End) {
            TrafficLine("↑", connection.upload, Ycr.Cyan)
            TrafficLine("↓", connection.download, Ycr.Green)
        }
    }
}

@Composable
private fun TrafficLine(arrow: String, bytes: Long, accent: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(arrow, color = accent, style = YcrType.MonoCaption)
        Spacer(Modifier.width(4.dp))
        Text(
            formatBytes(bytes),
            color = Ycr.Dim,
            style = YcrType.MonoCaption,
            maxLines = 1,
        )
    }
}

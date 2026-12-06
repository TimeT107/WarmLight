package com.limelight.ui.pc

import android.graphics.BitmapFactory
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Help
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lan
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Mouse
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.NetworkCheck
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import com.limelight.ui.components.Md3eLoadingIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.limelight.nvstream.http.ComputerDetails

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun PcScreen(state: PcUiState, actions: PcActions) {
    Scaffold(
        containerColor = MaterialTheme.colorScheme.surface,
        topBar = {
            LargeTopAppBar(
                title = {
                    Column {
                        Text("WarmLight", fontWeight = FontWeight.Bold)
                        Text(
                            "串流你的电脑",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                navigationIcon = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(start = 6.dp),
                    ) {
                        Icon(
                            Icons.Rounded.Lan,
                            contentDescription = "Tailscale",
                            tint = if (state.tailscaleEnabled) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                        )
                        Switch(
                            checked = state.tailscaleEnabled,
                            onCheckedChange = { actions.onToggleTailscale() },
                            modifier = Modifier.scale(0.82f),
                        )
                    }
                },
                actions = {
                    IconButton(onClick = { actions.onOpenTailscale() }) {
                        Icon(Icons.Rounded.Lan, contentDescription = "Tailscale")
                    }
                    IconButton(onClick = { actions.onOpenFileTransfer() }) {
                        Icon(Icons.Rounded.SwapHoriz, contentDescription = "文件传输")
                    }
                    IconButton(onClick = { actions.onRefresh() }) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "刷新")
                    }
                    IconButton(onClick = { actions.onOpenSettings() }) {
                        Icon(Icons.Rounded.Settings, contentDescription = "设置")
                    }
                    IconButton(onClick = { actions.onOpenHelp() }) {
                        Icon(Icons.Rounded.Help, contentDescription = "帮助")
                    }
                },
                colors = TopAppBarDefaults.largeTopAppBarColors(
                    containerColor = Color.Transparent,
                    scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                ),
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { actions.onAddHost() },
                icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                text = { Text("添加主机") },
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            )
        },
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .background(
                    Brush.verticalGradient(
                        listOf(
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f),
                            MaterialTheme.colorScheme.surface,
                        )
                    )
                )
        ) {
            if (state.items.isEmpty() && state.tailscaleDevices.isEmpty()) {
                EmptyPcState(searching = state.searching)
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 300.dp),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    items(state.items, key = { it.uuid }) { item ->
                        PcCard(item, state, actions)
                    }
                    if (state.tailscaleDevices.isNotEmpty()) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            Text(
                                "Tailscale 电脑",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(top = 8.dp, start = 4.dp),
                            )
                        }
                    }
                    items(state.tailscaleDevices, key = { "tailscale-" + it.host }) { device ->
                        TailscaleDeviceCard(device, actions)
                    }
                }
            }
        }
    }

    state.pairingPin?.let { pin ->
        AlertDialog(
            onDismissRequest = {},
            title = { Text("配对电脑") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("请在电脑端的 PIN 输入框中输入以下数字：")
                    Text(
                        pin,
                        style = MaterialTheme.typography.displayMedium,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 12.sp,
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Md3eLoadingIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        Text("等待电脑确认… (・ω・)?", style = MaterialTheme.typography.bodyMedium)
                    }
                }
            },
            confirmButton = {},
            shape = RoundedCornerShape(28.dp),
        )
    }

    state.detailsDialog?.let { dialog ->
        AlertDialog(
            onDismissRequest = { state.detailsDialog = null },
            title = { Text(dialog.title) },
            text = { Text(dialog.text, style = MaterialTheme.typography.bodyMedium) },
            confirmButton = {
                TextButton(onClick = { state.detailsDialog = null }) { Text("关闭") }
            },
            shape = RoundedCornerShape(28.dp),
        )
    }
}

@Composable
private fun EmptyPcState(searching: Boolean) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primaryContainer,
            modifier = Modifier.size(96.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    Icons.Rounded.Computer,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(44.dp),
                )
            }
        }
        Spacer(Modifier.height(24.dp))
        if (searching) {
            Md3eLoadingIndicator(modifier = Modifier.size(32.dp))
            Spacer(Modifier.height(16.dp))
            Text("正在搜索同一网络中的电脑… (๑•̀ㅂ•́)و✧", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            Text(
                "请确保电脑已安装并运行 Sunshine 或 GeForce Experience",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            Text("未发现电脑… (・_・;)", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            Text(
                "点击右下角“添加主机”手动输入 IP 地址，或检查 Tailscale 是否开启",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PcCard(item: PcItem, state: PcUiState, actions: PcActions) {
    var menuOpen by remember { mutableStateOf(false) }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(
                onClick = {
                    when {
                        item.state != ComputerDetails.State.ONLINE -> menuOpen = true
                        !item.paired -> actions.onPair(item.uuid)
                        else -> actions.onOpenAppList(item.uuid, false)
                    }
                },
                onLongClick = { menuOpen = true },
            ),
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        ),
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            val thumbnail = remember(item.thumbnailPath) {
                item.thumbnailPath?.let { path ->
                    runCatching { BitmapFactory.decodeFile(path) }.getOrNull()
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(20.dp))
                    .background(
                        Brush.linearGradient(
                            listOf(
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                                MaterialTheme.colorScheme.surfaceContainerHighest,
                            )
                        )
                    ),
                contentAlignment = Alignment.Center,
            ) {
                if (thumbnail != null) {
                    Image(
                        bitmap = thumbnail.asImageBitmap(),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Icon(
                        Icons.Rounded.Computer,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(40.dp),
                    )
                }
            }
            Spacer(Modifier.height(16.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = CircleShape,
                    color = statusColor(item.state),
                    modifier = Modifier.size(12.dp),
                ) {}
                Spacer(Modifier.size(12.dp))
                Text(
                    item.name,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Box {
                    IconButton(onClick = { menuOpen = true }) {
                        Icon(Icons.Rounded.MoreVert, contentDescription = "更多")
                    }
                    PcDropdownMenu(item, menuOpen, state, actions) { menuOpen = false }
                }
            }

            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatusChip(
                    text = when (item.state) {
                        ComputerDetails.State.ONLINE -> if (item.paired) "已配对" else "未配对"
                        ComputerDetails.State.OFFLINE -> "离线"
                        ComputerDetails.State.UNKNOWN -> "检测中"
                    },
                    container = when (item.state) {
                        ComputerDetails.State.ONLINE -> MaterialTheme.colorScheme.secondaryContainer
                        ComputerDetails.State.OFFLINE -> MaterialTheme.colorScheme.surfaceVariant
                        ComputerDetails.State.UNKNOWN -> MaterialTheme.colorScheme.tertiaryContainer
                    },
                    content = when (item.state) {
                        ComputerDetails.State.ONLINE -> MaterialTheme.colorScheme.onSecondaryContainer
                        ComputerDetails.State.OFFLINE -> MaterialTheme.colorScheme.onSurfaceVariant
                        ComputerDetails.State.UNKNOWN -> MaterialTheme.colorScheme.onTertiaryContainer
                    },
                )
                if (item.runningGameId != 0) {
                    StatusChip(
                        text = "游戏运行中",
                        container = MaterialTheme.colorScheme.primaryContainer,
                        content = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
                if (item.tailscaleOnline) {
                    StatusChip(
                        text = "Tailscale 在线",
                        container = MaterialTheme.colorScheme.primaryContainer,
                        content = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
            }

            Spacer(Modifier.height(20.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (item.host.isNotBlank() &&
                    (item.state == ComputerDetails.State.ONLINE || item.tailscaleOnline)) {
                    TextButton(onClick = { actions.onOpenFiles(item.uuid) }) {
                        Icon(Icons.Rounded.Folder, contentDescription = null)
                        Spacer(Modifier.size(6.dp))
                        Text("文件")
                    }
                    Spacer(Modifier.weight(1f))
                }
                when {
                    item.state != ComputerDetails.State.ONLINE -> {
                        TextButton(onClick = { actions.onWakeOnLan(item.uuid) }) {
                            Icon(Icons.Rounded.PowerSettingsNew, contentDescription = null)
                            Spacer(Modifier.size(6.dp))
                            Text("唤醒")
                        }
                    }
                    !item.paired -> {
                        FilledTonalButton(onClick = { actions.onPair(item.uuid) }) {
                            Text("配对")
                        }
                    }
                    item.runningGameId != 0 -> {
                        FilledTonalButton(onClick = { actions.onResume(item.uuid) }) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                            Spacer(Modifier.size(6.dp))
                            Text("回到串流")
                        }
                    }
                    else -> {
                        FilledTonalButton(onClick = { actions.onOpenAppList(item.uuid, false) }) {
                            Icon(Icons.Rounded.Apps, contentDescription = null)
                            Spacer(Modifier.size(6.dp))
                            Text("查看应用")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TailscaleDeviceCard(device: TailscaleDeviceUi, actions: PcActions) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        ),
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(48.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.Rounded.Lan,
                            contentDescription = null,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                }
                Spacer(Modifier.size(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        device.name,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        device.host,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                StatusChip(
                    text = if (device.online) "Tailscale 在线" else "Tailscale 离线",
                    container = if (device.online) {
                        MaterialTheme.colorScheme.secondaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant
                    },
                    content = if (device.online) {
                        MaterialTheme.colorScheme.onSecondaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }

            Spacer(Modifier.height(12.dp))
            Text(
                "Tailscale 中的电脑，可直接浏览和下载文件",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(Modifier.height(16.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                TextButton(
                    enabled = device.online,
                    onClick = { actions.onOpenFilesByHost(device.host, device.name) },
                ) {
                    Icon(Icons.Rounded.Folder, contentDescription = null)
                    Spacer(Modifier.size(6.dp))
                    Text("文件")
                }
            }
        }
    }
}

@Composable
private fun PcDropdownMenu(
    item: PcItem,
    expanded: Boolean,
    state: PcUiState,
    actions: PcActions,
    dismiss: () -> Unit,
) {
    DropdownMenu(expanded = expanded, onDismissRequest = dismiss) {
        when {
            item.state != ComputerDetails.State.ONLINE -> {
                Item("唤醒电脑", Icons.Rounded.PowerSettingsNew) { dismiss(); actions.onWakeOnLan(item.uuid) }
            }
            !item.paired -> {
                Item("配对电脑", Icons.Rounded.Wifi) { dismiss(); actions.onPair(item.uuid) }
            }
            else -> {
                if (item.runningGameId != 0) {
                    Item("回到串流", Icons.Rounded.PlayArrow) { dismiss(); actions.onResume(item.uuid) }
                    Item("退出游戏", Icons.Rounded.Stop) { dismiss(); actions.onQuit(item.uuid) }
                }
                Item("查看所有应用", Icons.Rounded.Apps) { dismiss(); actions.onOpenAppList(item.uuid, true) }
                Item("鼠标模式", Icons.Rounded.Mouse) { dismiss(); actions.onOpenMouseMode(item.uuid) }
            }
        }
        if (item.nvidiaServer) {
            Item("GameStream 停止服务说明", Icons.Rounded.Help) { dismiss(); actions.onGameStreamEol() }
        }
        Item("网络测试", Icons.Rounded.NetworkCheck) { dismiss(); actions.onTestNetwork() }
        Item("主机详情", Icons.Rounded.Info) {
            dismiss()
            state.detailsDialog = PcDetailsDialog("主机详情", buildDetailsText(item))
        }
        Item("删除主机", Icons.Rounded.Delete) { dismiss(); actions.onDelete(item.uuid) }
    }
}

@Composable
private fun Item(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit) {
    DropdownMenuItem(
        text = { Text(label) },
        leadingIcon = { Icon(icon, contentDescription = null) },
        onClick = onClick,
    )
}

@Composable
private fun StatusChip(text: String, container: Color, content: Color) {
    Surface(shape = RoundedCornerShape(50), color = container, contentColor = content) {
        Text(
            text,
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
        )
    }
}

@Composable
private fun statusColor(state: ComputerDetails.State): Color = when (state) {
    ComputerDetails.State.ONLINE -> MaterialTheme.colorScheme.primary
    ComputerDetails.State.OFFLINE -> MaterialTheme.colorScheme.outline
    ComputerDetails.State.UNKNOWN -> MaterialTheme.colorScheme.tertiary
}

private fun buildDetailsText(item: PcItem): String = buildString {
    appendLine("名称：${item.name}")
    appendLine("UUID：${item.uuid}")
    appendLine("状态：${item.state}")
    append("已配对：${if (item.paired) "是" else "否"}")
}

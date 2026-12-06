package com.limelight.ui.overlay

import android.view.View
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Mouse
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.limelight.ui.theme.MoonlightTheme
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * 鼠标模式的界面状态。按键编号与 MouseButtonPacket 保持一致：
 * 1 = 左键，2 = 中键，3 = 右键。
 */
class MouseModeState {
    var gyroEnabled by mutableStateOf(false)
    var gyroSensitivity by mutableStateOf(100)
    var shortcuts by mutableStateOf<List<MouseShortcutUi>>(emptyList())
    var allShortcuts by mutableStateOf<List<MouseShortcutUi>>(emptyList())
    var shortcutSizePercent by mutableStateOf(40)
    var regionOrder by mutableStateOf(listOf("buttons", "shortcuts", "touchpad"))
    var message by mutableStateOf<String?>(null)
}

data class MouseShortcutUi(val id: String, val label: String)

interface MouseModeActions {
    fun onMouseMove(dx: Float, dy: Float)

    /** 滚动量，正数向上、负数向下，120 代表一格滚轮。 */
    fun onScroll(amount: Int)

    /** button：1 左键、2 中键、3 右键。 */
    fun onButton(button: Int, down: Boolean)

    fun onSetGyroEnabled(enabled: Boolean)

    fun onSetGyroSensitivity(percent: Int)

    fun onShortcut(id: String)

    fun onSetShortcuts(ids: List<String>)

    fun onSetShortcutSize(percent: Int)

    fun onSetRegionOrder(order: List<String>)

    fun onExitMouseMode()
}

object MouseModeHost {
    @JvmStatic
    fun create(
        activity: ComponentActivity,
        state: MouseModeState,
        actions: MouseModeActions,
    ): View {
        val view = ComposeView(activity)
        // 兜底吞掉落空区域的触摸，避免事件穿透到下面的串流画面
        view.isClickable = true
        view.setOnTouchListener { _, _ -> true }
        view.setContent {
            MoonlightTheme(darkTheme = true, dynamicColor = false) {
                MouseModeScreen(state = state, actions = actions)
            }
        }
        return view
    }
}

@Composable
private fun MouseModeScreen(state: MouseModeState, actions: MouseModeActions) {
    var layoutOpen by remember { mutableStateOf(false) }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "鼠标模式",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        "不显示电脑画面 · 陀螺仪与触控板控制",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = { layoutOpen = true }) {
                    Icon(Icons.Rounded.Tune, contentDescription = "布局设置")
                }
                IconButton(onClick = { actions.onExitMouseMode() }) {
                    Icon(Icons.Rounded.Close, contentDescription = "退出鼠标模式")
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                state.regionOrder.forEach { region ->
                    when (region) {
                        "buttons" -> MouseControlsRow(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(132.dp),
                            actions = actions,
                        )
                        "shortcuts" -> ShortcutCard(
                            state = state,
                            actions = actions,
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(state.shortcutSizePercent / 100f),
                        )
                        "touchpad" -> Touchpad(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f - state.shortcutSizePercent / 100f),
                            actions = actions,
                        )
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "陀螺仪控制",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                "倾斜手机即可移动光标",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = state.gyroEnabled,
                            onCheckedChange = { actions.onSetGyroEnabled(it) },
                        )
                    }
                    if (state.gyroEnabled) {
                        Spacer(Modifier.height(8.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "灵敏度",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Slider(
                                value = state.gyroSensitivity.toFloat(),
                                onValueChange = { actions.onSetGyroSensitivity(it.roundToInt()) },
                                valueRange = 20f..300f,
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(horizontal = 12.dp),
                            )
                            Text(
                                "${state.gyroSensitivity}%",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.widthIn(min = 44.dp),
                                textAlign = TextAlign.End,
                            )
                        }
                    }
                    state.message?.let {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            it,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }

            Text(
                "触控板：单指拖动移动光标，轻点左键，双指上下滚动。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }

    if (layoutOpen) {
        MouseModeLayoutDialog(
            state = state,
            actions = actions,
            onDismiss = { layoutOpen = false },
        )
    }
}

private fun regionLabel(id: String): String = when (id) {
    "buttons" -> "鼠标按键区"
    "shortcuts" -> "快捷键区"
    "touchpad" -> "触控板区"
    else -> id
}

@Composable
private fun MouseModeLayoutDialog(
    state: MouseModeState,
    actions: MouseModeActions,
    onDismiss: () -> Unit,
) {
    var order by remember { mutableStateOf(state.regionOrder) }
    var sizePercent by remember { mutableStateOf(state.shortcutSizePercent) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("布局设置") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    "区域顺序",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                order.forEachIndexed { index, id ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            regionLabel(id),
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        IconButton(
                            enabled = index > 0,
                            onClick = {
                                order = order.toMutableList().also {
                                    val item = it.removeAt(index)
                                    it.add(index - 1, item)
                                }
                            },
                        ) {
                            Icon(Icons.Rounded.KeyboardArrowUp, contentDescription = "上移")
                        }
                        IconButton(
                            enabled = index < order.lastIndex,
                            onClick = {
                                order = order.toMutableList().also {
                                    val item = it.removeAt(index)
                                    it.add(index + 1, item)
                                }
                            },
                        ) {
                            Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "下移")
                        }
                    }
                }

                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "快捷键区高度",
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        "${sizePercent}%",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                Slider(
                    value = sizePercent.toFloat(),
                    onValueChange = { sizePercent = it.roundToInt() },
                    valueRange = 25f..70f,
                    steps = 44,
                )
                Text(
                    "触控板区自动占用剩余空间；拖动滑杆即可调整两块区域大小。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                actions.onSetRegionOrder(order)
                actions.onSetShortcutSize(sizePercent)
                onDismiss()
            }) {
                Text("保存")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("取消")
            }
        },
    )
}

@Composable
private fun MouseControlsRow(modifier: Modifier = Modifier, actions: MouseModeActions) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        MouseButton(
            label = "左键",
            hint = "按住拖动",
            button = 1,
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
            actions = actions,
        )
        ScrollWheel(
            modifier = Modifier
                .width(92.dp)
                .fillMaxHeight(),
            actions = actions,
        )
        MouseButton(
            label = "右键",
            hint = "长按菜单",
            button = 3,
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
            actions = actions,
        )
    }
}

@Composable
private fun MouseButton(
    label: String,
    hint: String,
    button: Int,
    modifier: Modifier = Modifier,
    actions: MouseModeActions,
) {
    var pressed by remember { mutableStateOf(false) }

    Surface(
        shape = RoundedCornerShape(28.dp),
        color = if (pressed) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerHighest
        },
        contentColor = if (pressed) {
            MaterialTheme.colorScheme.onPrimaryContainer
        } else {
            MaterialTheme.colorScheme.onSurface
        },
        modifier = modifier.pointerInput(button) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                down.consume()
                pressed = true
                actions.onButton(button, true)
                try {
                    while (true) {
                        val event = awaitPointerEvent()
                        if (event.changes.none { it.pressed }) {
                            break
                        }
                        event.changes.forEach { it.consume() }
                    }
                } finally {
                    pressed = false
                    actions.onButton(button, false)
                }
            }
        },
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.fillMaxSize(),
        ) {
            Text(
                label,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                hint,
                style = MaterialTheme.typography.labelSmall,
                color = if (pressed) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
        }
    }
}

@Composable
private fun ScrollWheel(modifier: Modifier = Modifier, actions: MouseModeActions) {
    var dragAccumulator by remember { mutableStateOf(0f) }
    val shape = RoundedCornerShape(28.dp)

    Column(
        modifier = modifier
            .background(MaterialTheme.colorScheme.surfaceContainerHighest, shape)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        IconButton(onClick = { actions.onScroll(120) }) {
            Icon(Icons.Rounded.KeyboardArrowUp, contentDescription = "向上滚动")
        }

        Column(
            modifier = Modifier
                .width(52.dp)
                .weight(1f)
                .padding(horizontal = 8.dp)
                .background(MaterialTheme.colorScheme.surfaceContainerLow, RoundedCornerShape(20.dp))
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(20.dp))
                .pointerInput(Unit) {
                    detectVerticalDragGestures { change, dragAmount ->
                        change.consume()
                        dragAccumulator += dragAmount
                        val step = 18.dp.toPx()
                        while (abs(dragAccumulator) >= step) {
                            // 手指向上拖（负值）对应滚轮向上
                            actions.onScroll(if (dragAccumulator < 0) 120 else -120)
                            dragAccumulator -= if (dragAccumulator < 0) -step else step
                        }
                    }
                },
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            repeat(3) {
                Box(
                    modifier = Modifier
                        .padding(vertical = 3.dp)
                        .width(24.dp)
                        .height(3.dp)
                        .background(MaterialTheme.colorScheme.onSurfaceVariant, RoundedCornerShape(2.dp)),
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(
                "滚轮",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        IconButton(onClick = { actions.onScroll(-120) }) {
            Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "向下滚动")
        }
    }
}

@Composable
private fun ShortcutButton(
    shortcut: MouseShortcutUi,
    modifier: Modifier = Modifier,
    actions: MouseModeActions,
) {
    Surface(
        onClick = { actions.onShortcut(shortcut.id) },
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        modifier = modifier.fillMaxHeight(),
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                shortcut.label,
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun Touchpad(modifier: Modifier = Modifier, actions: MouseModeActions) {
    val shape = RoundedCornerShape(28.dp)

    Box(
        modifier = modifier
            .background(MaterialTheme.colorScheme.surfaceContainerLow, shape)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()

                    var lastX = down.position.x
                    var lastY = down.position.y
                    var lastAverageY = down.position.y
                    var previousCount = 1
                    var maxCount = 1
                    var movedDistance = 0f
                    var scrollAccumulator = 0f
                    var endTime = down.uptimeMillis

                    while (true) {
                        val event = awaitPointerEvent()
                        val pressedChanges = event.changes.filter { it.pressed }
                        if (pressedChanges.isEmpty()) {
                            endTime = event.changes.firstOrNull()?.uptimeMillis ?: down.uptimeMillis
                            break
                        }

                        val count = pressedChanges.size
                        if (count >= 2) {
                            val averageY = pressedChanges.map { it.position.y }.average().toFloat()
                            if (previousCount < 2) {
                                lastAverageY = averageY
                            }
                            scrollAccumulator += averageY - lastAverageY
                            lastAverageY = averageY

                            val step = 24.dp.toPx()
                            while (abs(scrollAccumulator) >= step) {
                                // 双指向上滑（负值）对应滚轮向上
                                actions.onScroll(if (scrollAccumulator < 0) 120 else -120)
                                scrollAccumulator -= if (scrollAccumulator < 0) -step else step
                            }
                            pressedChanges.forEach { it.consume() }
                        } else {
                            val change = pressedChanges.first()
                            if (previousCount >= 2) {
                                lastX = change.position.x
                                lastY = change.position.y
                            }
                            val dx = change.position.x - lastX
                            val dy = change.position.y - lastY
                            lastX = change.position.x
                            lastY = change.position.y
                            movedDistance += abs(dx) + abs(dy)
                            if (dx != 0f || dy != 0f) {
                                actions.onMouseMove(dx, dy)
                            }
                            change.consume()
                        }

                        previousCount = count
                        maxCount = maxOf(maxCount, count)
                    }

                    val isTap = maxCount == 1 &&
                            movedDistance < viewConfiguration.touchSlop * 2 &&
                            endTime - down.uptimeMillis < 350
                    if (isTap) {
                        actions.onButton(1, true)
                        actions.onButton(1, false)
                    }
                }
            },
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
        ) {
            Icon(
                Icons.Rounded.Mouse,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                modifier = Modifier.size(46.dp),
            )
            Spacer(Modifier.height(8.dp))
            Text(
                "触控板",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                "单指拖动移动 · 轻点左键 · 双指滚动",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
            )
        }
    }
}

@Composable
private fun ShortcutCard(
    state: MouseModeState,
    actions: MouseModeActions,
    modifier: Modifier = Modifier,
) {
    var manageOpen by remember { mutableStateOf(false) }
    val pages = remember(state.shortcuts) {
        if (state.shortcuts.isEmpty()) listOf(emptyList()) else state.shortcuts.chunked(6)
    }
    val pagerState = rememberPagerState(pageCount = { pages.size })

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "快捷键",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        "点按即可发送到电脑",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                TextButton(onClick = { manageOpen = true }) {
                    Text("管理")
                }
            }

            if (state.shortcuts.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        "还没有快捷键，点“管理”添加。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center,
                ) {
                    HorizontalPager(
                        state = pagerState,
                        modifier = Modifier.fillMaxWidth(),
                    ) { page ->
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.Center,
                        ) {
                            val rows = pages[page].chunked(3).let {
                                if (it.size < 2) it + listOf(emptyList()) else it.take(2)
                            }
                            rows.forEach { rowItems ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(54.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    rowItems.forEach { shortcut ->
                                        ShortcutButton(
                                            shortcut = shortcut,
                                            modifier = Modifier.weight(1f),
                                            actions = actions,
                                        )
                                    }
                                    repeat(3 - rowItems.size) {
                                        Spacer(Modifier.weight(1f))
                                    }
                                }
                                Spacer(Modifier.height(8.dp))
                            }
                        }
                    }
                }
                if (pages.size > 1) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        repeat(pages.size) { index ->
                            Box(
                                modifier = Modifier
                                    .padding(3.dp)
                                    .size(6.dp)
                                    .background(
                                        if (pagerState.currentPage == index) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.outlineVariant
                                        },
                                        CircleShape,
                                    ),
                            )
                        }
                    }
                }
            }
        }
    }

    if (manageOpen) {
        var selected by remember { mutableStateOf(state.shortcuts.map { it.id }.toSet()) }
        AlertDialog(
            onDismissRequest = { manageOpen = false },
            title = { Text("选择快捷键") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    state.allShortcuts.forEach { shortcut ->
                        val checked = shortcut.id in selected
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    selected = if (checked) {
                                        selected - shortcut.id
                                    } else {
                                        selected + shortcut.id
                                    }
                                }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = { value ->
                                    selected = if (value) {
                                        selected + shortcut.id
                                    } else {
                                        selected - shortcut.id
                                    }
                                },
                            )
                            Text(
                                shortcut.label,
                                modifier = Modifier.padding(start = 8.dp),
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    actions.onSetShortcuts(
                        state.allShortcuts.filter { it.id in selected }.map { it.id },
                    )
                    manageOpen = false
                }) {
                    Text("保存")
                }
            },
            dismissButton = {
                TextButton(onClick = { manageOpen = false }) {
                    Text("取消")
                }
            },
        )
    }
}

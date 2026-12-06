package com.limelight.ui.overlay

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Gamepad
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.Mouse
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.limelight.nvstream.input.ControllerPacket
import com.limelight.preferences.PreferenceConfiguration

data class QualityUi(
    val resolution: String = "1280x720",
    val fps: Int = 60,
    val bitrateKbps: Int = 20000,
    val hdr: Boolean = false,
    val videoFormat: String = "auto",
    val stretch: Boolean = true,
)

data class BindingItem(
    val elementId: Int,
    val label: String,
    val keyFlag: Int,
)

data class OscStyleUi(
    val bg: Int = 0,
    val pbg: Int = 0,
    val bd: Int = 0,
    val pbd: Int = 0,
    val tx: Int = 0,
    val ptx: Int = 0,
    val bw: Int = -1,
    val cr: Int = -1,
    val op: Int = 100,
)

data class OscElementUi(
    val id: Int,
    val label: String,
    val type: String,
    val typeLabel: String,
    val keyFlag: Int,
    val keyCode: Int,
    val style: OscStyleUi,
)

data class OscLayoutUi(
    val id: String,
    val name: String,
)

class StreamOverlayState {
    var quality by mutableStateOf(QualityUi())
    var perfEnabled by mutableStateOf(false)
    var oscEnabled by mutableStateOf(false)
    var oscOpacity by mutableStateOf(90)
    var muted by mutableStateOf(false)
    var editMode by mutableStateOf(false)
    var perfText by mutableStateOf("")
    var bindings by mutableStateOf<List<BindingItem>>(emptyList())
    var layouts by mutableStateOf<List<OscLayoutUi>>(emptyList())
    var activeLayoutId by mutableStateOf("")
    var activeLayoutName by mutableStateOf("")
    var elements by mutableStateOf<List<OscElementUi>>(emptyList())
    var mouseSensitivity by mutableStateOf(100)
    var streamVolume by mutableStateOf(100)
    var touchMode by mutableStateOf("trackpad")
    var localSuperResolution by mutableStateOf(false)
    var localFrameInterpolation by mutableStateOf(false)
    var gyroMouseEnabled by mutableStateOf(false)
    var gyroMouseSensitivity by mutableStateOf(100)
    var message by mutableStateOf<String?>(null)
}

interface StreamOverlayActions {
    fun onClosePanel()
    fun onApplyQuality(quality: QualityUi)
    fun onReconnect()
    fun onToggleKeyboard()
    fun onSetPerfOverlay(enabled: Boolean)
    fun onSetOscEnabled(enabled: Boolean)
    fun onSetOscOpacity(opacity: Int)
    fun onEnterLayoutEdit()
    fun onExitLayoutEdit()
    fun onRebind(elementId: Int, keyFlag: Int)
    fun onResetLayout()
    fun onSelectLayout(layoutId: String)
    fun onCreateLayout(name: String)
    fun onCopyLayout(name: String)
    fun onRenameLayout(name: String)
    fun onDeleteLayout()
    fun onAddGamepadButton(keyFlag: Int, label: String)
    fun onAddAnalogStick(left: Boolean)
    fun onAddKeyboardKey(keyCode: Int, label: String)
    fun onAddKeyStick(arrows: Boolean)
    fun onDeleteElement(elementId: Int)
    fun onApplyTheme(preset: Int)
    fun onApplyElementStyle(elementId: Int, style: OscStyleUi)
    fun onSetMouseSensitivity(percent: Int)
    fun onSetStreamVolume(percent: Int)
    fun onSetTouchMode(mode: String)
    fun onSetLocalSuperResolution(enabled: Boolean)
    fun onSetLocalFrameInterpolation(enabled: Boolean)
    fun onSetGyroMouseEnabled(enabled: Boolean)
    fun onSetGyroMouseSensitivity(percent: Int)
    fun onEnterMouseMode()
    fun onSetMuted(muted: Boolean)
    fun onScreenshot()
    fun onEnterPip()
    fun onExitStream()
}

private val resolutionOptions = listOf(
    "native" to "本设备分辨率",
    "640x360" to "640 × 360",
    "854x480" to "854 × 480",
    "1280x720" to "1280 × 720",
    "1920x1080" to "1920 × 1080",
    "2560x1440" to "2560 × 1440",
    "2560x1600" to "2560 × 1600",
    "2160x1440" to "2160 × 1440",
    "3840x2160" to "3840 × 2160",
)

private val fpsOptions = listOf(30, 60, 90, 120, 144)

private val formatOptions = listOf(
    "auto" to "自动",
    "forceav1" to "AV1",
    "forceh265" to "HEVC",
    "neverh265" to "H.264",
)

private val bindingActions = listOf(
    "A" to ControllerPacket.A_FLAG,
    "B" to ControllerPacket.B_FLAG,
    "X" to ControllerPacket.X_FLAG,
    "Y" to ControllerPacket.Y_FLAG,
    "LB" to ControllerPacket.LB_FLAG,
    "RB" to ControllerPacket.RB_FLAG,
    "Start" to ControllerPacket.PLAY_FLAG,
    "Back" to ControllerPacket.BACK_FLAG,
    "左摇杆按下 L3" to ControllerPacket.LS_CLK_FLAG,
    "右摇杆按下 R3" to ControllerPacket.RS_CLK_FLAG,
    "Guide" to ControllerPacket.SPECIAL_BUTTON_FLAG,
    "方向上" to ControllerPacket.UP_FLAG,
    "方向下" to ControllerPacket.DOWN_FLAG,
    "方向左" to ControllerPacket.LEFT_FLAG,
    "方向右" to ControllerPacket.RIGHT_FLAG,
)

private val themePresetNames = listOf("经典", "深色", "高对比", "半透明", "霓虹")

private val keyboardKeyChoices: List<Pair<String, Int>> = buildList {
    add("Esc" to android.view.KeyEvent.KEYCODE_ESCAPE)
    add("Tab" to android.view.KeyEvent.KEYCODE_TAB)
    add("Caps Lock" to android.view.KeyEvent.KEYCODE_CAPS_LOCK)
    add("左 Shift" to android.view.KeyEvent.KEYCODE_SHIFT_LEFT)
    add("左 Ctrl" to android.view.KeyEvent.KEYCODE_CTRL_LEFT)
    add("左 Alt" to android.view.KeyEvent.KEYCODE_ALT_LEFT)
    add("Space" to android.view.KeyEvent.KEYCODE_SPACE)
    add("Enter" to android.view.KeyEvent.KEYCODE_ENTER)
    add("Backspace" to android.view.KeyEvent.KEYCODE_DEL)
    add("Delete" to android.view.KeyEvent.KEYCODE_FORWARD_DEL)
    add("↑" to android.view.KeyEvent.KEYCODE_DPAD_UP)
    add("↓" to android.view.KeyEvent.KEYCODE_DPAD_DOWN)
    add("←" to android.view.KeyEvent.KEYCODE_DPAD_LEFT)
    add("→" to android.view.KeyEvent.KEYCODE_DPAD_RIGHT)
    for (i in 1..12) {
        add("F$i" to (android.view.KeyEvent.KEYCODE_F1 + i - 1))
    }
    for (c in 'A'..'Z') {
        add(c.toString() to (android.view.KeyEvent.KEYCODE_A + (c - 'A')))
    }
    for (d in '0'..'9') {
        add(d.toString() to (android.view.KeyEvent.KEYCODE_0 + (d - '0')))
    }
}

@Composable
fun StreamFab(onClick: () -> Unit) {
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.92f),
        contentColor = MaterialTheme.colorScheme.onPrimary,
        shadowElevation = 10.dp,
        modifier = Modifier
            .size(56.dp)
            .clickable(onClick = onClick),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.Tune, contentDescription = "串流控制", modifier = Modifier.size(26.dp))
        }
    }
}

private enum class NameDialogMode { New, Copy, Rename }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StreamPanel(state: StreamOverlayState, actions: StreamOverlayActions) {
    val context = LocalContext.current
    val nativeSize = remember { PreferenceConfiguration.getNativeResolution(context) }
    val nativeLabel = "本设备分辨率 (${nativeSize[0]} × ${nativeSize[1]})"
    var visible by remember { mutableStateOf(false) }
    var listDialog by remember { mutableStateOf<ListDialog?>(null) }
    var bindingTarget by remember { mutableStateOf<BindingItem?>(null) }
    var layoutDialog by remember { mutableStateOf(false) }
    var themeDialog by remember { mutableStateOf(false) }
    var addGamepadDialog by remember { mutableStateOf(false) }
    var addKeyboardDialog by remember { mutableStateOf(false) }
    var addStickDialog by remember { mutableStateOf(false) }
    var styleTarget by remember { mutableStateOf<OscElementUi?>(null) }
    var nameMode by remember { mutableStateOf<NameDialogMode?>(null) }
    var nameInput by remember { mutableStateOf("") }

    LaunchedEffect(Unit) { visible = true }

    Box(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.45f))
                .clickable { actions.onClosePanel() }
        )

        AnimatedVisibility(
            visible = visible,
            modifier = Modifier.align(Alignment.CenterEnd),
            enter = slideInHorizontally(initialOffsetX = { it }, animationSpec = tween(240)) + fadeIn(),
            exit = slideOutHorizontally(targetOffsetX = { it }) + fadeOut(),
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxHeight()
                    .widthIn(max = 392.dp)
                    .fillMaxWidth(0.94f),
                shape = RoundedCornerShape(topStart = 32.dp, bottomStart = 32.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
            ) {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 24.dp, end = 12.dp, top = 18.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "串流控制",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                "画面、按键与工具",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        IconButton(onClick = { actions.onClosePanel() }) {
                            Icon(Icons.Rounded.Close, contentDescription = "关闭")
                        }
                    }

                    LazyColumn(
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        item {
                            OverlaySection("快捷工具", initiallyExpanded = true) {
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    ToolButton("键盘", Icons.Rounded.Keyboard, Modifier.weight(1f)) {
                                        actions.onToggleKeyboard()
                                    }
                                    ToolButton(
                                        "性能",
                                        Icons.Rounded.Speed,
                                        Modifier.weight(1f),
                                        active = state.perfEnabled,
                                    ) { actions.onSetPerfOverlay(!state.perfEnabled) }
                                    ToolButton("截图", Icons.Rounded.CameraAlt, Modifier.weight(1f)) {
                                        actions.onScreenshot()
                                    }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    ToolButton("小窗", Icons.Rounded.PictureInPictureAlt, Modifier.weight(1f)) {
                                        actions.onEnterPip()
                                    }
                                    ToolButton(
                                        if (state.muted) "取消静音" else "静音",
                                        if (state.muted) Icons.Rounded.VolumeOff else Icons.Rounded.VolumeUp,
                                        Modifier.weight(1f),
                                        active = state.muted,
                                    ) { actions.onSetMuted(!state.muted) }
                                    ToolButton(
                                        "退出",
                                        Icons.Rounded.PowerSettingsNew,
                                        Modifier.weight(1f),
                                        danger = true,
                                    ) { actions.onExitStream() }
                                }
                                ToolButton(
                                    "鼠标模式 / 触控板",
                                    Icons.Rounded.Mouse,
                                    Modifier.fillMaxWidth(),
                                ) { actions.onEnterMouseMode() }
                                if (state.perfEnabled && state.perfText.isNotEmpty()) {
                                    Text(
                                        state.perfText,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }

                        item {
                            OverlaySection("声音") {
                                VolumeRow(
                                    value = state.streamVolume,
                                    onChange = { actions.onSetStreamVolume(it) },
                                )
                                Text(
                                    "只调整串流音频音量，不改变手机的系统媒体音量。",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        item {
                            OverlaySection("画面质量") {
                                QualityEditor(
                                    quality = state.quality,
                                    onChange = { state.quality = it },
                                    onPickResolution = {
                                        listDialog = ListDialog(
                                            title = "分辨率",
                                            options = resolutionOptions.map { (key, label) ->
                                                SettingChoice(
                                                    if (key == "native") nativeLabel else label,
                                                    key,
                                                )
                                            },
                                            selected = state.quality.resolution,
                                        ) { value ->
                                            state.quality = state.quality.copy(resolution = value)
                                        }
                                    },
                                    onPickFps = {
                                        listDialog = ListDialog(
                                            title = "帧率",
                                            options = fpsOptions.map { SettingChoice("$it FPS", it.toString()) },
                                            selected = state.quality.fps.toString(),
                                        ) { value ->
                                            state.quality = state.quality.copy(fps = value.toInt())
                                        }
                                    },
                                    onPickFormat = {
                                        listDialog = ListDialog(
                                            title = "视频格式",
                                            options = formatOptions.map { SettingChoice(it.second, it.first) },
                                            selected = state.quality.videoFormat,
                                        ) { value ->
                                            state.quality = state.quality.copy(videoFormat = value)
                                        }
                                    },
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Button(
                                        onClick = { actions.onApplyQuality(state.quality) },
                                        modifier = Modifier.weight(1f),
                                    ) { Text("应用设置") }
                                    FilledTonalButton(
                                        onClick = { actions.onReconnect() },
                                        modifier = Modifier.weight(1f),
                                    ) { Text("重新连接") }
                                }
                                Text(
                                    "分辨率、帧率、码率与 HDR 需重新连接才生效，点按“应用设置”后会自动重连",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(top = 6.dp),
                                )
                            }
                        }

                        item {
                            OverlaySection("本地增强（实验）") {
                                ToggleRow(
                                    title = "本地超分（GPU 放大 + 锐化）",
                                    checked = state.localSuperResolution,
                                    onCheckedChange = { actions.onSetLocalSuperResolution(it) },
                                )
                                ToggleRow(
                                    title = "本地补帧（帧混合，低延迟）",
                                    checked = state.localFrameInterpolation,
                                    onCheckedChange = { actions.onSetLocalFrameInterpolation(it) },
                                )
                                Text(
                                    "需重新连接后生效；HDR 串流会自动禁用。补帧在中高刷屏效果更明显。",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        item {
                            OverlaySection("虚拟按键") {
                                ToggleRow(
                                    title = "显示屏幕虚拟手柄",
                                    checked = state.oscEnabled,
                                    onCheckedChange = { actions.onSetOscEnabled(it) },
                                )
                                SliderRow(
                                    title = "按键不透明度",
                                    value = state.oscOpacity.toFloat(),
                                    text = "${state.oscOpacity}%",
                                ) { actions.onSetOscOpacity(it.toInt()) }

                                ValueRow("当前布局", state.activeLayoutName.ifBlank { "布局" }) {
                                    layoutDialog = true
                                }
                                Text(
                                    "布局在所有串流中共用，串流过程中也能随时切换。",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )

                                FilledTonalButton(
                                    onClick = {
                                        if (state.editMode) actions.onExitLayoutEdit()
                                        else actions.onEnterLayoutEdit()
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                    enabled = state.oscEnabled,
                                ) {
                                    Icon(Icons.Rounded.Gamepad, contentDescription = null)
                                    Spacer(Modifier.size(6.dp))
                                    Text(if (state.editMode) "完成布局" else "编辑布局（移动/缩放）")
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    TextButton(
                                        onClick = { addGamepadDialog = true },
                                        enabled = state.oscEnabled,
                                        modifier = Modifier.weight(1f),
                                    ) { Text("添加手柄键") }
                                    TextButton(
                                        onClick = { addKeyboardDialog = true },
                                        enabled = state.oscEnabled,
                                        modifier = Modifier.weight(1f),
                                    ) { Text("添加键盘键") }
                                }
                                TextButton(
                                    onClick = { addStickDialog = true },
                                    enabled = state.oscEnabled,
                                    modifier = Modifier.fillMaxWidth(),
                                ) { Text("添加摇杆键（WASD / 方向键）") }

                                ValueRow("外观主题", "选择预设") { themeDialog = true }

                                if (state.elements.isNotEmpty()) {
                                    Text(
                                        "元件可单独调整外观或删除：",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    state.elements.forEach { element ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(element.label.ifBlank { element.typeLabel })
                                                Text(
                                                    element.typeLabel,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                            TextButton(onClick = { styleTarget = element }) { Text("外观") }
                                            TextButton(onClick = { actions.onDeleteElement(element.id) }) { Text("删除") }
                                        }
                                    }
                                }

                                if (state.bindings.isNotEmpty()) {
                                    Text(
                                        "点按手柄按键可重新绑定功能。",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    state.bindings.forEach { binding ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable { bindingTarget = binding }
                                                .padding(vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Text(
                                                binding.label,
                                                style = MaterialTheme.typography.bodyLarge,
                                                modifier = Modifier.width(72.dp),
                                            )
                                            Text(
                                                actionLabel(binding.keyFlag),
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.weight(1f),
                                            )
                                            Text(
                                                "更改",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                }

                                TextButton(
                                    onClick = { actions.onResetLayout() },
                                    enabled = state.oscEnabled,
                                ) { Text("恢复当前布局默认") }
                            }
                        }

                        item {
                            OverlaySection("触摸与鼠标") {
                                ToggleRow("陀螺仪控制鼠标", state.gyroMouseEnabled) {
                                    actions.onSetGyroMouseEnabled(it)
                                }
                                if (state.gyroMouseEnabled) {
                                    SliderRow(
                                        title = "陀螺仪灵敏度",
                                        value = state.gyroMouseSensitivity.toFloat(),
                                        text = "${state.gyroMouseSensitivity}%",
                                        range = 20f..300f,
                                        steps = 279,
                                    ) { actions.onSetGyroMouseSensitivity(it.toInt()) }
                                    Text(
                                        "倾斜手机即可移动光标，鼠标模式内使用同一套设置。",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Spacer(Modifier.height(4.dp))
                                Text("触摸模式", style = MaterialTheme.typography.labelLarge)
                                listOf(
                                    "trackpad" to "触控板（相对移动）",
                                    "absolute" to "直触（点哪到哪）",
                                    "windows" to "Windows 触摸（点按 / 拖动 / 长按右键）",
                                ).forEach { (value, label) ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { actions.onSetTouchMode(value) }
                                            .padding(vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        RadioButton(
                                            selected = state.touchMode == value,
                                            onClick = null,
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text(label, style = MaterialTheme.typography.bodyMedium)
                                    }
                                }
                                Text(
                                    "Windows 触摸：三指左右滑切换窗口，下滑显示桌面，上滑恢复窗口。",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Spacer(Modifier.height(4.dp))
                                SensitivityRow(
                                    value = state.mouseSensitivity,
                                    onChange = { actions.onSetMouseSensitivity(it) },
                                )
                                Text(
                                    "灵敏度只影响捕获光标的相对鼠标，不改变触屏的绝对操作。",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }

        state.message?.let { message ->
            Surface(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 28.dp),
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.inverseSurface,
                contentColor = MaterialTheme.colorScheme.inverseOnSurface,
                shadowElevation = 6.dp,
            ) {
                Text(
                    message,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
                )
            }
        }
    }

    listDialog?.let { dialog ->
        ChoiceDialog(dialog) { listDialog = null }
    }

    if (layoutDialog) {
        LayoutDialog(
            state = state,
            actions = actions,
            onClose = { layoutDialog = false },
            onNew = { nameInput = ""; nameMode = NameDialogMode.New },
            onCopy = { nameInput = ""; nameMode = NameDialogMode.Copy },
            onRename = { nameInput = state.activeLayoutName; nameMode = NameDialogMode.Rename },
        )
    }

    if (themeDialog) {
        AlertDialog(
            onDismissRequest = { themeDialog = false },
            title = { Text("外观主题") },
            text = {
                Column {
                    themePresetNames.forEachIndexed { index, name ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    actions.onApplyTheme(index)
                                    themeDialog = false
                                }
                                .padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(name)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { themeDialog = false }) { Text("取消") } },
            shape = RoundedCornerShape(28.dp),
        )
    }

    if (addGamepadDialog) {
        AlertDialog(
            onDismissRequest = { addGamepadDialog = false },
            title = { Text("添加手柄按键") },
            text = {
                Column {
                    Text("摇杆", style = MaterialTheme.typography.labelLarge)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                actions.onAddAnalogStick(true)
                                addGamepadDialog = false
                            }
                            .padding(vertical = 10.dp),
                    ) { Text("左摇杆") }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                actions.onAddAnalogStick(false)
                                addGamepadDialog = false
                            }
                            .padding(vertical = 10.dp),
                    ) { Text("右摇杆") }
                    Spacer(Modifier.height(6.dp))
                    Text("按键", style = MaterialTheme.typography.labelLarge)
                LazyColumn(modifier = Modifier.height(330.dp)) {
                    items(bindingActions) { (label, flag) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    actions.onAddGamepadButton(flag, label)
                                    addGamepadDialog = false
                                }
                                .padding(vertical = 10.dp),
                        ) {
                            Text(label)
                        }
                    }
                }
                }
            },
            confirmButton = { TextButton(onClick = { addGamepadDialog = false }) { Text("取消") } },
            shape = RoundedCornerShape(28.dp),
        )
    }

    if (addKeyboardDialog) {
        AlertDialog(
            onDismissRequest = { addKeyboardDialog = false },
            title = { Text("添加键盘按键") },
            text = {
                LazyColumn(modifier = Modifier.height(420.dp)) {
                    items(keyboardKeyChoices) { (label, code) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    actions.onAddKeyboardKey(code, label)
                                    addKeyboardDialog = false
                                }
                                .padding(vertical = 10.dp),
                        ) {
                            Text(label)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { addKeyboardDialog = false }) { Text("取消") } },
            shape = RoundedCornerShape(28.dp),
        )
    }

    if (addStickDialog) {
        AlertDialog(
            onDismissRequest = { addStickDialog = false },
            title = { Text("添加摇杆键") },
            text = {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                actions.onAddKeyStick(false)
                                addStickDialog = false
                            }
                            .padding(vertical = 12.dp),
                    ) { Text("WASD 摇杆") }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                actions.onAddKeyStick(true)
                                addStickDialog = false
                            }
                            .padding(vertical = 12.dp),
                    ) { Text("上下左右方向键摇杆") }
                }
            },
            confirmButton = { TextButton(onClick = { addStickDialog = false }) { Text("取消") } },
            shape = RoundedCornerShape(28.dp),
        )
    }

    styleTarget?.let { element ->
        ElementStyleDialog(
            element = element,
            onDismiss = { styleTarget = null },
            onSave = { style ->
                actions.onApplyElementStyle(element.id, style)
                styleTarget = null
            },
        )
    }

    nameMode?.let { mode ->
        AlertDialog(
            onDismissRequest = { nameMode = null },
            title = {
                Text(
                    when (mode) {
                        NameDialogMode.New -> "新建布局"
                        NameDialogMode.Copy -> "复制当前布局"
                        NameDialogMode.Rename -> "重命名布局"
                    }
                )
            },
            text = {
                OutlinedTextField(
                    value = nameInput,
                    onValueChange = { nameInput = it },
                    label = { Text("布局名称") },
                    singleLine = true,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val name = nameInput.trim()
                        if (name.isNotEmpty()) {
                            when (mode) {
                                NameDialogMode.New -> actions.onCreateLayout(name)
                                NameDialogMode.Copy -> actions.onCopyLayout(name)
                                NameDialogMode.Rename -> actions.onRenameLayout(name)
                            }
                            nameInput = ""
                            nameMode = null
                        }
                    }
                ) { Text("确定") }
            },
            dismissButton = {
                TextButton(onClick = { nameMode = null }) { Text("取消") }
            },
            shape = RoundedCornerShape(28.dp),
        )
    }

    bindingTarget?.let { binding ->
        AlertDialog(
            onDismissRequest = { bindingTarget = null },
            title = { Text("绑定 ${binding.label}") },
            text = {
                LazyColumn(modifier = Modifier.height(420.dp)) {
                    items(bindingActions) { (label, flag) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    actions.onRebind(binding.elementId, flag)
                                    bindingTarget = null
                                }
                                .padding(vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(selected = binding.keyFlag == flag, onClick = null)
                            Spacer(Modifier.width(10.dp))
                            Text(label)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { bindingTarget = null }) { Text("取消") }
            },
            shape = RoundedCornerShape(28.dp),
        )
    }
}

@Composable
private fun LayoutDialog(
    state: StreamOverlayState,
    actions: StreamOverlayActions,
    onClose: () -> Unit,
    onNew: () -> Unit,
    onCopy: () -> Unit,
    onRename: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("布局管理") },
        text = {
            Column {
                state.layouts.forEach { layout ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                actions.onSelectLayout(layout.id)
                                onClose()
                            }
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = layout.id == state.activeLayoutId, onClick = null)
                        Spacer(Modifier.width(10.dp))
                        Text(layout.name)
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = onNew) { Text("新建") }
                    TextButton(onClick = onCopy) { Text("复制") }
                    TextButton(onClick = onRename) { Text("重命名") }
                    TextButton(onClick = { actions.onDeleteLayout() }) { Text("删除") }
                }
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text("关闭") } },
        shape = RoundedCornerShape(28.dp),
    )
}

@Composable
private fun ElementStyleDialog(
    element: OscElementUi,
    onDismiss: () -> Unit,
    onSave: (OscStyleUi) -> Unit,
) {
    var bgText by remember(element.id) { mutableStateOf(colorToText(element.style.bg)) }
    var borderText by remember(element.id) { mutableStateOf(colorToText(element.style.bd)) }
    var textText by remember(element.id) { mutableStateOf(colorToText(element.style.tx)) }
    var pressedBgText by remember(element.id) { mutableStateOf(colorToText(element.style.pbg)) }
    var borderWidth by remember(element.id) { mutableFloatStateOf(element.style.bw.toFloat().coerceAtLeast(0f)) }
    var corner by remember(element.id) { mutableFloatStateOf(element.style.cr.toFloat().coerceAtLeast(0f)) }
    var opacity by remember(element.id) { mutableFloatStateOf(element.style.op.toFloat()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("外观：${element.label.ifBlank { element.typeLabel }}") },
        text = {
            LazyColumn(modifier = Modifier.height(420.dp)) {
                item {
                    Text(
                        "颜色支持 #AARRGGBB 或 #RRGGBB，留空表示使用默认/透明。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 8.dp),
                    )
                }
                item {
                    OutlinedTextField(
                        value = bgText,
                        onValueChange = { bgText = it },
                        label = { Text("背景色") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                item {
                    OutlinedTextField(
                        value = borderText,
                        onValueChange = { borderText = it },
                        label = { Text("边框色") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                item {
                    OutlinedTextField(
                        value = textText,
                        onValueChange = { textText = it },
                        label = { Text("文字/图标色") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                item {
                    OutlinedTextField(
                        value = pressedBgText,
                        onValueChange = { pressedBgText = it },
                        label = { Text("按下背景色") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                item {
                    Text("边框宽度：${borderWidth.toInt()}")
                    Slider(
                        value = borderWidth,
                        onValueChange = { borderWidth = it },
                        valueRange = 0f..12f,
                        steps = 11,
                    )
                }
                item {
                    Text("圆角：${corner.toInt()}%（50% 为圆形）")
                    Slider(
                        value = corner,
                        onValueChange = { corner = it },
                        valueRange = 0f..50f,
                        steps = 49,
                    )
                }
                item {
                    Text("元件透明度：${opacity.toInt()}%")
                    Slider(
                        value = opacity,
                        onValueChange = { opacity = it },
                        valueRange = 20f..100f,
                        steps = 79,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onSave(
                        OscStyleUi(
                            bg = parseColor(bgText, 0),
                            pbg = parseColor(pressedBgText, 0),
                            bd = parseColor(borderText, 0),
                            tx = parseColor(textText, 0),
                            pbd = element.style.pbd,
                            ptx = element.style.ptx,
                            bw = borderWidth.toInt(),
                            cr = corner.toInt(),
                            op = opacity.toInt(),
                        )
                    )
                }
            ) { Text("保存") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        },
        shape = RoundedCornerShape(28.dp),
    )
}

private fun colorToText(color: Int): String =
    if (color == 0) "" else String.format("#%08X", color)

private fun parseColor(text: String, fallback: Int): Int {
    val trimmed = text.trim()
    if (trimmed.isEmpty()) {
        return fallback
    }
    return try {
        android.graphics.Color.parseColor(if (trimmed.startsWith("#")) trimmed else "#$trimmed")
    } catch (e: Exception) {
        fallback
    }
}

private data class SettingChoice(val label: String, val value: String)

private data class ListDialog(
    val title: String,
    val options: List<SettingChoice>,
    val selected: String,
    val onSelect: (String) -> Unit,
)

@Composable
private fun ChoiceDialog(dialog: ListDialog, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(dialog.title) },
        text = {
            Column {
                dialog.options.forEach { option ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                dialog.onSelect(option.value)
                                onDismiss()
                            }
                            .padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = option.value == dialog.selected, onClick = null)
                        Spacer(Modifier.width(10.dp))
                        Text(option.label)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("取消") } },
        shape = RoundedCornerShape(28.dp),
    )
}

@Composable
private fun QualityEditor(
    quality: QualityUi,
    onChange: (QualityUi) -> Unit,
    onPickResolution: () -> Unit,
    onPickFps: () -> Unit,
    onPickFormat: () -> Unit,
) {
    ValueRow(
        "分辨率",
        resolutionOptions.firstOrNull { it.first == quality.resolution }?.second ?: quality.resolution,
        onPickResolution,
    )
    ValueRow("帧率", "${quality.fps} FPS", onPickFps)
    var bitrate by remember(quality.bitrateKbps) {
        mutableFloatStateOf(quality.bitrateKbps / 1000f)
    }
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("码率", modifier = Modifier.weight(1f))
            Text(
                String.format("%.1f Mbps", bitrate),
                color = MaterialTheme.colorScheme.primary,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        Slider(
            value = bitrate,
            onValueChange = { bitrate = it },
            valueRange = 1f..150f,
            steps = 148,
            onValueChangeFinished = {
                onChange(quality.copy(bitrateKbps = (bitrate * 1000).toInt()))
            },
        )
    }
    ValueRow(
        "视频格式",
        formatOptions.firstOrNull { it.first == quality.videoFormat }?.second ?: "自动",
        onPickFormat,
    )
    ToggleRow("HDR", quality.hdr) { onChange(quality.copy(hdr = it)) }
    ToggleRow("填满屏幕（拉伸）", quality.stretch) { onChange(quality.copy(stretch = it)) }
}

@Composable
private fun OverlaySection(
    title: String,
    initiallyExpanded: Boolean = false,
    content: @Composable () -> Unit,
) {
    var expanded by rememberSaveable { mutableStateOf(initiallyExpanded) }

    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .clickable { expanded = !expanded }
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                title,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
            )
            Icon(
                if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                contentDescription = if (expanded) "收起" else "展开",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp),
            )
        }
        AnimatedVisibility(visible = expanded) {
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                ),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    content()
                }
            }
        }
    }
}

@Composable
private fun ValueRow(title: String, value: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, modifier = Modifier.weight(1f))
        Text(value, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun ToggleRow(title: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun SliderRow(
    title: String,
    value: Float,
    text: String,
    range: ClosedFloatingPointRange<Float> = 20f..100f,
    steps: Int = 79,
    onFinish: (Float) -> Unit,
) {
    var local by remember(value) { mutableFloatStateOf(value) }
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title, modifier = Modifier.weight(1f))
            Text(text, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodyMedium)
        }
        Slider(
            value = local,
            onValueChange = { local = it },
            valueRange = range,
            steps = steps,
            onValueChangeFinished = { onFinish(local) },
        )
    }
}

@Composable
private fun VolumeRow(value: Int, onChange: (Int) -> Unit) {
    var local by remember(value) { mutableFloatStateOf(value.toFloat()) }
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("串流音量", modifier = Modifier.weight(1f))
            Text(
                "${local.toInt()}%",
                color = MaterialTheme.colorScheme.primary,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        Slider(
            value = local,
            onValueChange = {
                local = it
                onChange(it.toInt())
            },
            valueRange = 0f..100f,
            steps = 99,
        )
    }
}

@Composable
private fun SensitivityRow(value: Int, onChange: (Int) -> Unit) {
    var local by remember(value) { mutableFloatStateOf(value.toFloat()) }
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("鼠标灵敏度", modifier = Modifier.weight(1f))
            Text(
                "${local.toInt()}%",
                color = MaterialTheme.colorScheme.primary,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        Slider(
            value = local,
            onValueChange = { local = it },
            valueRange = 10f..300f,
            steps = 289,
            onValueChangeFinished = { onChange(local.toInt()) },
        )
    }
}

@Composable
private fun ToolButton(
    label: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    active: Boolean = false,
    danger: Boolean = false,
    onClick: () -> Unit,
) {
    val container = when {
        danger -> MaterialTheme.colorScheme.errorContainer
        active -> MaterialTheme.colorScheme.primaryContainer
        else -> MaterialTheme.colorScheme.surfaceContainerHighest
    }
    val content = when {
        danger -> MaterialTheme.colorScheme.onErrorContainer
        active -> MaterialTheme.colorScheme.onPrimaryContainer
        else -> MaterialTheme.colorScheme.onSurface
    }
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        color = container,
        contentColor = content,
        modifier = modifier.height(70.dp),
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.fillMaxSize(),
        ) {
            Icon(icon, contentDescription = label, modifier = Modifier.size(24.dp))
            Spacer(Modifier.height(4.dp))
            Text(label, style = MaterialTheme.typography.labelMedium)
        }
    }
}

private fun actionLabel(flag: Int): String =
    bindingActions.firstOrNull { it.second == flag }?.first ?: "未绑定"

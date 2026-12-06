package com.limelight.ui.settings

import android.content.Intent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.limelight.BuildConfig
import com.limelight.ui.about.AboutActivity
import com.limelight.security.SecurityActivity

private data class ListDialogData(
    val title: String,
    val options: List<SettingOption>,
    val selected: String,
    val onSelect: (String) -> Unit,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(state: SettingsState, onBack: () -> Unit) {
    // 读取 version 以在任意设置变化时触发重组
    val revision = state.version
    val context = LocalContext.current
    var listDialog by remember { mutableStateOf<ListDialogData?>(null) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.surface,
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "返回")
                    }
                },
                title = { Text("设置", fontWeight = FontWeight.SemiBold) },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                ),
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                SettingsSection("视频") {
                    val resolution = state.string(SettingsKeys.RESOLUTION, SettingsKeys.DEFAULT_RESOLUTION)
                    ValueRow(
                        title = "分辨率",
                        value = state.resolutionOptions.firstOrNull { it.value == resolution }?.label ?: resolution,
                    ) {
                        listDialog = ListDialogData("分辨率", state.resolutionOptions, resolution) {
                            state.setResolution(it)
                        }
                    }
                    val fps = state.string(SettingsKeys.FPS, SettingsKeys.DEFAULT_FPS)
                    ValueRow(
                        title = "帧率",
                        value = state.fpsOptions.firstOrNull { it.value == fps }?.label ?: "$fps FPS",
                    ) {
                        listDialog = ListDialogData("帧率", state.fpsOptions, fps) {
                            state.setFps(it)
                        }
                    }

                    val bitrate = state.bitrateKbps().coerceIn(1000, 150_000)
                    BitrateRow(
                        bitrateKbps = bitrate,
                        defaultBitrateKbps = state.defaultBitrateKbps(),
                        onFinish = { state.setInt(SettingsKeys.BITRATE, it) },
                    )

                    val format = state.string(SettingsKeys.VIDEO_FORMAT, SettingsKeys.DEFAULT_VIDEO_FORMAT)
                    ValueRow(
                        title = "视频格式",
                        value = state.videoFormatOptions.firstOrNull { it.value == format }?.label ?: "自动",
                    ) {
                        listDialog = ListDialogData("视频格式", state.videoFormatOptions, format) {
                            state.setString(SettingsKeys.VIDEO_FORMAT, it)
                        }
                    }

                    val hdrAvailable = state.isHdrAvailable()
                    SwitchRow(
                        title = "HDR",
                        subtitle = if (hdrAvailable) "需要显示器和电脑同时支持 HDR10" else "当前设备不支持 HDR10",
                        checked = state.bool(SettingsKeys.HDR, false) && hdrAvailable,
                        enabled = hdrAvailable,
                    ) { state.setBool(SettingsKeys.HDR, it) }

                    SwitchRow(
                        title = "全色域",
                        subtitle = "以全范围 RGB 输出视频",
                        checked = state.bool(SettingsKeys.FULL_RANGE, false),
                    ) { state.setBool(SettingsKeys.FULL_RANGE, it) }

                    SwitchRow(
                        title = "拉伸画面",
                        subtitle = "忽略宽高比填满屏幕",
                        checked = state.bool(SettingsKeys.STRETCH, false),
                    ) { state.setBool(SettingsKeys.STRETCH, it) }

                    SwitchRow(
                        title = "解锁帧率",
                        subtitle = "忽略显示器刷新率限制",
                        checked = state.bool(SettingsKeys.UNLOCK_FPS, false),
                    ) { state.setBool(SettingsKeys.UNLOCK_FPS, it) }

                    SwitchRow(
                        title = "降低刷新率",
                        subtitle = "串流期间降低屏幕刷新率以节省电量",
                        checked = state.bool(SettingsKeys.REDUCE_REFRESH_RATE, false),
                    ) { state.setBool(SettingsKeys.REDUCE_REFRESH_RATE, it) }

                    val pacing = state.string(SettingsKeys.FRAME_PACING, SettingsKeys.DEFAULT_FRAME_PACING)
                    ValueRow(
                        title = "帧同步策略",
                        value = state.framePacingOptions.firstOrNull { it.value == pacing }?.label ?: "最低延迟",
                    ) {
                        listDialog = ListDialogData("帧同步策略", state.framePacingOptions, pacing) {
                            state.setString(SettingsKeys.FRAME_PACING, it)
                        }
                    }

                    ActionRow("恢复默认串流设置") { state.resetStreamingSettings() }
                }
            }

            item {
                SettingsSection("音频") {
                    val audio = state.string(SettingsKeys.AUDIO_CONFIG, SettingsKeys.DEFAULT_AUDIO_CONFIG)
                    ValueRow(
                        title = "音频声道",
                        value = state.audioConfigOptions.firstOrNull { it.value == audio }?.label ?: "立体声",
                    ) {
                        listDialog = ListDialogData("音频声道", state.audioConfigOptions, audio) {
                            state.setString(SettingsKeys.AUDIO_CONFIG, it)
                        }
                    }
                    SwitchRow(
                        title = "在电脑上播放音频",
                        subtitle = "同时使用电脑的扬声器输出",
                        checked = state.bool(SettingsKeys.HOST_AUDIO, false),
                    ) { state.setBool(SettingsKeys.HOST_AUDIO, it) }
                    SwitchRow(
                        title = "音频特效",
                        subtitle = "使用 Android 音频特效增强声音",
                        checked = state.bool(SettingsKeys.AUDIO_FX, false),
                    ) { state.setBool(SettingsKeys.AUDIO_FX, it) }
                }
            }

            item {
                SettingsSection("手柄") {
                    val deadzone = state.int(SettingsKeys.DEADZONE, 7).coerceIn(0, 30)
                    SliderRow(
                        title = "摇杆死区",
                        valueText = "$deadzone%",
                        value = deadzone.toFloat(),
                        range = 0f..30f,
                        steps = 29,
                    ) { state.setInt(SettingsKeys.DEADZONE, it.toInt()) }

                    SwitchRow(
                        title = "支持多个手柄",
                        subtitle = "允许多个手柄同时连接到串流",
                        checked = state.bool(SettingsKeys.MULTI_CONTROLLER, true),
                    ) { state.setBool(SettingsKeys.MULTI_CONTROLLER, it) }

                    SwitchRow(
                        title = "使用 USB 手柄驱动",
                        subtitle = "通过原生驱动直接读取手柄",
                        checked = state.bool(SettingsKeys.USB_DRIVER, true),
                    ) { state.setBool(SettingsKeys.USB_DRIVER, it) }

                    SwitchRow(
                        title = "绑定所有 USB 设备",
                        subtitle = "将未识别为手柄的 USB 设备也用于输入",
                        checked = state.bool(SettingsKeys.BIND_ALL_USB, false),
                    ) { state.setBool(SettingsKeys.BIND_ALL_USB, it) }

                    SwitchRow(
                        title = "鼠标模拟",
                        subtitle = "将手柄右摇杆映射为鼠标",
                        checked = state.bool(SettingsKeys.MOUSE_EMULATION, true),
                    ) { state.setBool(SettingsKeys.MOUSE_EMULATION, it) }

                    val analog = state.string(SettingsKeys.ANALOG_SCROLLING, SettingsKeys.DEFAULT_ANALOG_SCROLLING)
                    ValueRow(
                        title = "摇杆滚动",
                        value = state.analogScrollingOptions.firstOrNull { it.value == analog }?.label ?: "右摇杆",
                    ) {
                        listDialog = ListDialogData("摇杆滚动", state.analogScrollingOptions, analog) {
                            state.setString(SettingsKeys.ANALOG_SCROLLING, it)
                        }
                    }

                    SwitchRow(
                        title = "鼠标侧键",
                        subtitle = "将手柄肩键映射为鼠标前进/后退",
                        checked = state.bool(SettingsKeys.MOUSE_NAV_BUTTONS, false),
                    ) { state.setBool(SettingsKeys.MOUSE_NAV_BUTTONS, it) }

                    SwitchRow(
                        title = "翻转 ABXY",
                        subtitle = "交换 A/B 与 X/Y 按键",
                        checked = state.bool(SettingsKeys.FLIP_FACE_BUTTONS, false),
                    ) { state.setBool(SettingsKeys.FLIP_FACE_BUTTONS, it) }

                    SwitchRow(
                        title = "手柄触控板作为鼠标",
                        subtitle = "使用 PS 手柄触控板控制鼠标",
                        checked = state.bool(SettingsKeys.TOUCHPAD_AS_MOUSE, false),
                    ) { state.setBool(SettingsKeys.TOUCHPAD_AS_MOUSE, it) }

                    SwitchRow(
                        title = "体感控制",
                        subtitle = "使用手柄陀螺仪模拟右摇杆",
                        checked = state.bool(SettingsKeys.MOTION_SENSORS, true),
                    ) { state.setBool(SettingsKeys.MOTION_SENSORS, it) }

                    SwitchRow(
                        title = "体感回退到设备",
                        subtitle = "手柄无陀螺仪时使用手机传感器",
                        checked = state.bool(SettingsKeys.MOTION_FALLBACK, false),
                    ) { state.setBool(SettingsKeys.MOTION_FALLBACK, it) }

                    SwitchRow(
                        title = "震动回退到设备",
                        subtitle = "手柄不支持震动时使用手机震动",
                        checked = state.bool(SettingsKeys.VIBRATE_FALLBACK, false),
                    ) { state.setBool(SettingsKeys.VIBRATE_FALLBACK, it) }

                    val strength = state.int(SettingsKeys.VIBRATE_STRENGTH, 100).coerceIn(0, 100)
                    SliderRow(
                        title = "回退震动强度",
                        valueText = "$strength%",
                        value = strength.toFloat(),
                        range = 0f..100f,
                        steps = 99,
                    ) { state.setInt(SettingsKeys.VIBRATE_STRENGTH, it.toInt()) }
                }
            }

            item {
                SettingsSection("输入与屏幕控件") {
                    SwitchRow(
                        title = "触屏作为触控板",
                        subtitle = "单指移动光标，双指滚动",
                        checked = state.bool(SettingsKeys.TOUCHSCREEN_TRACKPAD, true),
                    ) { state.setBool(SettingsKeys.TOUCHSCREEN_TRACKPAD, it) }

                    SwitchRow(
                        title = "绝对鼠标模式",
                        subtitle = "触屏位置直接对应光标位置",
                        checked = state.bool(SettingsKeys.ABSOLUTE_MOUSE, false),
                    ) { state.setBool(SettingsKeys.ABSOLUTE_MOUSE, it) }

                    SwitchRow(
                        title = "显示屏幕虚拟手柄",
                        subtitle = "在串流画面上显示可编辑的虚拟按键",
                        checked = state.bool(SettingsKeys.ONSCREEN_CONTROLLER, false),
                    ) { state.setBool(SettingsKeys.ONSCREEN_CONTROLLER, it) }

                    SwitchRow(
                        title = "仅显示 L3/R3",
                        subtitle = "隐藏其他虚拟按键",
                        checked = state.bool(SettingsKeys.ONLY_L3R3, false),
                    ) { state.setBool(SettingsKeys.ONLY_L3R3, it) }

                    SwitchRow(
                        title = "显示 Guide 键",
                        subtitle = "显示 Xbox Guide 虚拟按键",
                        checked = state.bool(SettingsKeys.SHOW_GUIDE, true),
                    ) { state.setBool(SettingsKeys.SHOW_GUIDE, it) }

                    SwitchRow(
                        title = "虚拟按键震动",
                        subtitle = "按下虚拟按键时提供触觉反馈",
                        checked = state.bool(SettingsKeys.VIBRATE_OSC, true),
                    ) { state.setBool(SettingsKeys.VIBRATE_OSC, it) }

                    val opacity = state.int(SettingsKeys.OSC_OPACITY, 90).coerceIn(20, 100)
                    SliderRow(
                        title = "虚拟按键不透明度",
                        valueText = "$opacity%",
                        value = opacity.toFloat(),
                        range = 20f..100f,
                        steps = 79,
                    ) { state.setInt(SettingsKeys.OSC_OPACITY, it.toInt()) }
                }
            }

            item {
                SettingsSection("界面与串流") {
                    SwitchRow(
                        title = "画中画",
                        subtitle = "串流时支持进入画中画小窗",
                        checked = state.bool(SettingsKeys.ENABLE_PIP, false),
                    ) { state.setBool(SettingsKeys.ENABLE_PIP, it) }

                    SwitchRow(
                        title = "小图标模式",
                        subtitle = "应用列表使用更紧凑的布局",
                        checked = state.bool(SettingsKeys.SMALL_ICONS, false),
                    ) { state.setBool(SettingsKeys.SMALL_ICONS, it) }

                    SwitchRow(
                        title = "性能浮层",
                        subtitle = "在串流画面左上角显示延迟与丢帧",
                        checked = state.bool(SettingsKeys.PERF_OVERLAY, false),
                    ) { state.setBool(SettingsKeys.PERF_OVERLAY, it) }

                    SwitchRow(
                        title = "结束后显示延迟报告",
                        subtitle = "串流结束后显示平均延迟与网络统计",
                        checked = state.bool(SettingsKeys.LATENCY_TOAST, false),
                    ) { state.setBool(SettingsKeys.LATENCY_TOAST, it) }

                    SwitchRow(
                        title = "禁用警告提示",
                        subtitle = "隐藏 HDR、解码器等兼容性警告",
                        checked = state.bool(SettingsKeys.DISABLE_WARNINGS, false),
                    ) { state.setBool(SettingsKeys.DISABLE_WARNINGS, it) }
                }
            }

            item {
                SettingsSection("安全") {
                    ValueRow("应用锁", "生物识别 / 6 位数字 PIN") {
                        context.startActivity(Intent(context, SecurityActivity::class.java))
                    }
                }
            }

            item {
                SettingsSection("关于") {
                    ValueRow("WarmLight", "v${BuildConfig.VERSION_NAME}", onClick = null)
                    ValueRow("串流协议", "GameStream / Sunshine", onClick = null)
                    ValueRow("开源项目与许可", "查看所用开源项目及地址") {
                        context.startActivity(Intent(context, AboutActivity::class.java))
                    }
                }
            }
        }
    }

    listDialog?.let { dialog ->
        AlertDialog(
            onDismissRequest = { listDialog = null },
            title = { Text(dialog.title) },
            text = {
                Column {
                    dialog.options.forEach { option ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .selectable(
                                    selected = option.value == dialog.selected,
                                    onClick = {
                                        dialog.onSelect(option.value)
                                        listDialog = null
                                    },
                                )
                                .padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(
                                selected = option.value == dialog.selected,
                                onClick = null,
                            )
                            Spacer(Modifier.width(12.dp))
                            Text(option.label, style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { listDialog = null }) { Text("取消") }
            },
            shape = RoundedCornerShape(28.dp),
        )
    }
    revision
}

@Composable
private fun SettingsSection(title: String, content: @Composable () -> Unit) {
    Column {
        Text(
            title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(start = 8.dp, bottom = 8.dp),
        )
        Card(
            shape = RoundedCornerShape(28.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            ),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column {
                content()
            }
        }
    }
}

@Composable
private fun SwitchRow(
    title: String,
    subtitle: String? = null,
    checked: Boolean,
    enabled: Boolean = true,
    onChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled) { onChange(!checked) }
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                title,
                style = MaterialTheme.typography.bodyLarge,
                color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (subtitle != null) {
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Switch(checked = checked, onCheckedChange = onChange, enabled = enabled)
    }
}

@Composable
private fun ValueRow(title: String, value: String, onClick: (() -> Unit)?) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Text(
            value,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.primary,
        )
    }
}

@Composable
private fun ActionRow(title: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.primary)
    }
}

@Composable
private fun SliderRow(
    title: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    steps: Int,
    onFinish: (Float) -> Unit,
) {
    var local by remember(value) { mutableFloatStateOf(value) }
    Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
            Text(
                valueText,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary,
            )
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
private fun BitrateRow(bitrateKbps: Int, defaultBitrateKbps: Int, onFinish: (Int) -> Unit) {
    val mbps = bitrateKbps / 1000f
    var local by remember(bitrateKbps) { mutableFloatStateOf(mbps) }
    Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("码率", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
            Text(
                String.format("%.1f Mbps", local),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        Slider(
            value = local,
            onValueChange = { local = it },
            valueRange = 1f..150f,
            steps = 148,
            onValueChangeFinished = { onFinish((local * 1000).toInt()) },
        )
        Text(
            "建议值：${String.format("%.1f", defaultBitrateKbps / 1000f)} Mbps",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

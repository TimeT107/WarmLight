package com.limelight.security

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog

/**
 * 安全设置页：应用锁开关、解锁方式、PIN 设置。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SecurityScreen(onBack: () -> Unit) {
    val context = LocalContext.current

    var revision by remember { mutableIntStateOf(0) }
    var showPinDialog by remember { mutableStateOf(false) }
    var enableAfterPin by remember { mutableStateOf(false) }

    val enabled = remember(revision) { AppLockPrefs.isEnabled(context) }
    val hasPin = remember(revision) { AppLockPrefs.hasPin(context) }
    val biometricAvailable = remember { BiometricHelper.canAuthenticate(context) }
    val biometricMode = remember(revision) {
        AppLockPrefs.isBiometricEnabled(context) && biometricAvailable
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.surface,
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "返回")
                    }
                },
                title = { Text("应用锁", fontWeight = FontWeight.SemiBold) },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                ),
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            SecuritySection("应用锁") {
                SecuritySwitchRow(
                    title = "启用应用锁",
                    subtitle = if (enabled) {
                        "离开 App 后需要解锁才能继续使用"
                    } else {
                        "默认关闭，开启前需要先设置 6 位 PIN"
                    },
                    checked = enabled,
                ) { checked ->
                    if (checked) {
                        if (hasPin) {
                            AppLockPrefs.setEnabled(context, true)
                            if (!biometricAvailable) {
                                AppLockPrefs.setBiometricEnabled(context, false)
                            }
                            revision++
                        } else {
                            enableAfterPin = true
                            showPinDialog = true
                        }
                    } else {
                        AppLockPrefs.setEnabled(context, false)
                        revision++
                    }
                }
            }

            if (!enabled) {
                Text(
                    "应用锁默认关闭。开启后，切到后台再回来需要先通过生物识别或 PIN 解锁。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 8.dp, end = 8.dp),
                )
            } else {
                SecuritySection("解锁方式") {
                    SecurityRadioRow(
                        title = "生物识别（指纹 / 面容）",
                        subtitle = if (biometricAvailable) {
                            "优先使用系统生物识别解锁，失败时可使用 PIN"
                        } else {
                            "此设备不支持或未录入生物识别，仅可使用 PIN"
                        },
                        selected = biometricMode,
                        enabled = biometricAvailable,
                    ) {
                        AppLockPrefs.setBiometricEnabled(context, true)
                        revision++
                    }
                    SecurityRadioRow(
                        title = "数字 PIN",
                        subtitle = "始终使用 6 位数字 PIN 解锁",
                        selected = !biometricMode,
                    ) {
                        AppLockPrefs.setBiometricEnabled(context, false)
                        revision++
                    }
                }

                SecuritySection("PIN") {
                    SecurityActionRow(if (hasPin) "修改 6 位 PIN" else "设置 6 位 PIN") {
                        enableAfterPin = false
                        showPinDialog = true
                    }
                }

                Text(
                    "关闭应用锁会清除已保存的 PIN 与生物识别设置。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 8.dp, end = 8.dp),
                )
            }
        }
    }

    if (showPinDialog) {
        PinSetupDialog(
            onDismiss = {
                showPinDialog = false
                enableAfterPin = false
            },
            onSaved = { pin ->
                if (AppLockPrefs.setPin(context, pin)) {
                    if (enableAfterPin) {
                        AppLockPrefs.setEnabled(context, true)
                        if (!biometricAvailable) {
                            AppLockPrefs.setBiometricEnabled(context, false)
                        }
                    }
                    showPinDialog = false
                    enableAfterPin = false
                    revision++
                }
            },
        )
    }
}

@Composable
private fun SecuritySection(title: String, content: @Composable () -> Unit) {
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
private fun SecuritySwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onChange(!checked) }
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun SecurityRadioRow(
    title: String,
    subtitle: String,
    selected: Boolean,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = null, enabled = enabled)
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                title,
                style = MaterialTheme.typography.bodyLarge,
                color = if (enabled) {
                    MaterialTheme.colorScheme.onSurface
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun SecurityActionRow(title: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            title,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.primary,
        )
    }
}

@Composable
private fun PinSetupDialog(onDismiss: () -> Unit, onSaved: (String) -> Unit) {
    var firstPin by remember { mutableStateOf<String?>(null) }
    var value by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    if (firstPin == null) "设置 6 位 PIN" else "再次输入 PIN",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    if (firstPin == null) {
                        "PIN 用于生物识别不可用时解锁应用"
                    } else {
                        "请再次输入相同的 6 位数字"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                Spacer(Modifier.height(20.dp))
                PinDots(filled = value.length)
                Spacer(Modifier.height(12.dp))
                Text(
                    error.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    minLines = 1,
                )

                Spacer(Modifier.height(16.dp))
                PinKeypad(
                    onDigit = { digit ->
                        if (value.length < 6) {
                            val next = value + digit
                            value = next
                            error = null
                            if (next.length == 6) {
                                val existing = firstPin
                                if (existing == null) {
                                    firstPin = next
                                    value = ""
                                } else if (existing == next) {
                                    onSaved(next)
                                } else {
                                    error = "两次输入不一致，请重新设置"
                                    firstPin = null
                                    value = ""
                                }
                            }
                        }
                    },
                    onBackspace = {
                        if (value.isNotEmpty()) {
                            value = value.dropLast(1)
                        }
                        error = null
                    },
                )

                Spacer(Modifier.height(8.dp))
                TextButton(onClick = onDismiss) {
                    Text("取消")
                }
            }
        }
    }
}

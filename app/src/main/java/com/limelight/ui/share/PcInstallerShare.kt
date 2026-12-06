package com.limelight.ui.share

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.Lan
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream

/**
 * App 内置的电脑端安装包。分享时先复制到缓存目录，再通过系统分享面板发送。
 */
data class PcInstaller(
    val name: String,
    val assetName: String,
    val description: String,
    val icon: ImageVector,
)

object PcInstallerShare {
    val installers: List<PcInstaller> = listOf(
        PcInstaller(
            name = "Sunshine",
            assetName = "pc/Sunshine-Windows-AMD64-installer.msi",
            description = "串流主机端 · Windows x64 安装包",
            icon = Icons.Rounded.Computer,
        ),
        PcInstaller(
            name = "Tailscale",
            assetName = "pc/tailscale-setup-latest.exe",
            description = "跨网络组网 · Windows 安装包",
            icon = Icons.Rounded.Lan,
        ),
    )

    fun share(context: Context, installer: PcInstaller) {
        Toast.makeText(context, "正在准备 ${installer.name} 安装包…", Toast.LENGTH_SHORT).show()
        Thread({
            val result = runCatching {
                val dir = File(context.cacheDir, "pc-installers").apply { mkdirs() }
                val output = File(dir, installer.assetName.substringAfterLast('/'))
                if (!output.exists() || output.length() == 0L) {
                    context.assets.open(installer.assetName).use { input ->
                        FileOutputStream(output).use { input.copyTo(it) }
                    }
                }
                output
            }

            Handler(Looper.getMainLooper()).post {
                result.onSuccess { file ->
                    try {
                        val uri = FileProvider.getUriForFile(
                            context,
                            "${context.packageName}.fileprovider",
                            file,
                        )
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type = "application/octet-stream"
                            putExtra(Intent.EXTRA_STREAM, uri)
                            clipData = ClipData.newRawUri(installer.name, uri)
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        context.startActivity(Intent.createChooser(intent, "分享 ${installer.name} 安装包"))
                    } catch (e: ActivityNotFoundException) {
                        Toast.makeText(context, "没有可用的分享应用", Toast.LENGTH_SHORT).show()
                    } catch (e: Exception) {
                        Toast.makeText(context, "分享失败：${e.message}", Toast.LENGTH_SHORT).show()
                    }
                }.onFailure {
                    Toast.makeText(context, "读取安装包失败", Toast.LENGTH_SHORT).show()
                }
            }
        }, "PcInstallerShare").start()
    }
}

/**
 * 电脑端安装包卡片，供引导页和关于页复用。
 */
@Composable
fun PcInstallerShareCard(
    modifier: Modifier = Modifier,
    title: String = "电脑端安装包",
    subtitle: String = "安装包已内置在 App 中，无需联网下载。点“分享”可发送到电脑、网盘或聊天工具。",
    showWarmLightPc: Boolean = false,
) {
    val context = LocalContext.current

    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        ),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            PcInstallerShare.installers.forEach { installer ->
                InstallerRow(installer = installer) {
                    PcInstallerShare.share(context, installer)
                }
            }

            if (showWarmLightPc) {
                Text(
                    "文件助手 WarmLightPC.exe 已内置在“文件传输”页，可在那里直接下载或通过 Taildrop 发送。",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

@Composable
private fun InstallerRow(installer: PcInstaller, onShare: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            modifier = Modifier.size(44.dp),
        ) {
            androidx.compose.foundation.layout.Box(contentAlignment = Alignment.Center) {
                Icon(installer.icon, contentDescription = null, modifier = Modifier.size(22.dp))
            }
        }
        Spacer(Modifier.size(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                installer.name,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                installer.description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.size(8.dp))
        FilledTonalButton(onClick = onShare) {
            Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.size(6.dp))
            Text("分享")
        }
    }
}

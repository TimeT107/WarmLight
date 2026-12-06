package com.limelight.ui.about

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.limelight.BuildConfig
import com.limelight.ui.share.PcInstallerShareCard
import com.limelight.ui.theme.MoonlightTheme

private data class OpenSourceProject(
    val name: String,
    val license: String,
    val url: String,
    val usage: String,
)

private val projects = listOf(
    OpenSourceProject(
        "Moonlight Android",
        "GPL-3.0",
        "https://github.com/moonlight-stream/moonlight-android",
        "本项目的基础客户端代码",
    ),
    OpenSourceProject(
        "moonlight-common-c",
        "GPL-3.0",
        "https://github.com/moonlight-stream/moonlight-common-c",
        "GameStream 串流协议实现",
    ),
    OpenSourceProject(
        "Sunshine",
        "GPL-3.0",
        "https://github.com/LizardByte/Sunshine",
        "PC 端串流主机服务",
    ),
    OpenSourceProject(
        "Tailscale Android",
        "BSD-3-Clause",
        "https://github.com/tailscale/tailscale-android",
        "内网穿透与 Tailscale 设备发现",
    ),
    OpenSourceProject(
        "Jetpack Compose",
        "Apache-2.0",
        "https://developer.android.com/jetpack/compose",
        "界面框架",
    ),
    OpenSourceProject(
        "Material 3",
        "Apache-2.0",
        "https://m3.material.io/",
        "Material You 界面与动效",
    ),
    OpenSourceProject(
        "Kotlin",
        "Apache-2.0",
        "https://kotlinlang.org/",
        "主要开发语言",
    ),
    OpenSourceProject(
        "Bouncy Castle",
        "Bouncy Castle License",
        "https://www.bouncycastle.org/",
        "加密与证书处理",
    ),
    OpenSourceProject(
        "OkHttp",
        "Apache-2.0",
        "https://square.github.io/okhttp/",
        "网络请求",
    ),
    OpenSourceProject(
        "jcifs-ng",
        "LGPL-2.1",
        "https://github.com/AgNO3/jcifs-ng",
        "SMB 文件浏览",
    ),
    OpenSourceProject(
        "jmdns",
        "Apache-2.0",
        "https://github.com/jmdns/jmdns",
        "局域网主机发现",
    ),
    OpenSourceProject(
        "JCodec",
        "BSD-2-Clause",
        "https://github.com/jcodec/jcodec",
        "视频缩略图与编解码辅助",
    ),
    OpenSourceProject(
        "SLF4J",
        "MIT",
        "https://www.slf4j.org/",
        "日志门面",
    ),
    OpenSourceProject(
        "ShieldControllerExtensions",
        "Apache-2.0",
        "https://github.com/cgutman/ShieldControllerExtensions",
        "NVIDIA Shield 手柄支持",
    ),
    OpenSourceProject(
        "DotGothic16",
        "SIL OFL 1.1",
        "https://fonts.google.com/specimen/DotGothic16",
        "点阵字体",
    ),
)

class AboutActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MoonlightTheme {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    AboutScreen(onBack = { finish() })
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AboutScreen(onBack: () -> Unit) {
    val context = LocalContext.current

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("关于 WarmLight") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "返回")
                    }
                },
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Card(
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(20.dp)) {
                        Text(
                            "WarmLight",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "版本 ${BuildConfig.VERSION_NAME}",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "基于 Moonlight Android 的第三方增强版，加入 Tailscale、本地增强、虚拟按键布局与 Windows 触摸模式。",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
            }

            item {
                PcInstallerShareCard(showWarmLightPc = true)
            }

            item {
                Text(
                    "开源项目与许可",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(top = 8.dp),
                )
                Text(
                    "以下为本软件使用或参考的主要开源项目，点击可打开项目地址。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            items(projects) { project ->
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            try {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(project.url)))
                            } catch (e: ActivityNotFoundException) {
                                // Ignore if no browser is available.
                            }
                        },
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(project.name, style = MaterialTheme.typography.titleSmall)
                            Text(
                                "${project.license} · ${project.usage}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                project.url,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        Icon(
                            Icons.AutoMirrored.Rounded.OpenInNew,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            item {
                Text(
                    "WarmLight 遵循原项目 GPL-3.0 许可；各开源项目版权归其作者所有。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
        }
    }
}

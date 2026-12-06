package com.limelight.ui.filetransfer

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import android.view.WindowManager
import android.webkit.MimeTypeMap
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.mutableStateOf
import androidx.core.content.FileProvider
import com.limelight.ui.theme.MoonlightTheme
import com.tailscale.ipn.TailscalePeer
import java.io.File
import java.io.FileOutputStream
import java.net.Inet4Address
import java.net.NetworkInterface
import java.util.Locale

data class TransferAddress(val label: String, val url: String)

data class TransferFile(
    val name: String,
    val size: Long,
    val modified: Long,
    val uri: String? = null,
    val mimeType: String? = null,
)

class FileTransferActivity : ComponentActivity() {
    private lateinit var server: FileTransferServer
    private lateinit var sharedDir: File

    private val running = mutableStateOf(false)
    private val port = mutableStateOf(0)
    private val addresses = mutableStateOf<List<TransferAddress>>(emptyList())
    private val files = mutableStateOf<List<TransferFile>>(emptyList())
    private val assistantPeers = mutableStateOf<List<TailscalePeer>>(emptyList())
    private val assistantPeersLoaded = mutableStateOf(false)
    private val sendingTo = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Keep the CPU awake while the page is open so long transfers do not stall.
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        val baseDir = getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: filesDir
        sharedDir = File(baseDir, "MoonlightTransfer")
        server = FileTransferServer(
            rootDir = sharedDir,
            onFilesChanged = { refreshFiles() },
            assistantProvider = {
                runCatching {
                    assets.open("pc/WarmLightPC.exe").use { it.readBytes() }
                }.getOrNull()
            },
        )
        running.value = server.start()
        port.value = server.port
        addresses.value = detectAddresses(server.port)
        refreshFiles()

        setContent {
            MoonlightTheme {
                FileTransferScreen(
                    running = running.value,
                    port = port.value,
                    addresses = addresses.value,
                    files = files.value,
                    sharedPath = sharedDir.absolutePath,
                    onBack = { finish() },
                    onRefresh = {
                        addresses.value = detectAddresses(server.port)
                        refreshFiles()
                    },
                    onCopy = { copyToClipboard(it) },
                    onOpenUrl = { url ->
                        runCatching { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
                            .onFailure {
                                Toast.makeText(this, "未找到可用的浏览器", Toast.LENGTH_SHORT).show()
                            }
                    },
                    onOpenSmb = {
                        startActivity(Intent(this, SmbBrowserActivity::class.java))
                    },
                    onOpenHttp = {
                        startActivity(Intent(this, HttpBrowserActivity::class.java))
                    },
                    assistantPeers = assistantPeers.value,
                    assistantPeersLoaded = assistantPeersLoaded.value,
                    sendingTo = sendingTo.value,
                    onSendAssistant = { peer -> sendAssistant(peer) },
                    onOpenFile = { file -> openTransferFile(file) },
                )
            }
        }

        loadAssistantPeers()
    }

    override fun onResume() {
        super.onResume()
        refreshFiles()
        loadAssistantPeers()
    }

    override fun onDestroy() {
        server.stop()
        super.onDestroy()
    }

    private fun refreshFiles() {
        val localFiles = (sharedDir.listFiles() ?: emptyArray())
            .filter { it.isFile }
            .map { TransferFile(it.name, it.length(), it.lastModified()) }

        Thread({
            val downloaded = runCatching { PublicDownloadStore.list(this) }
                .getOrDefault(emptyList())
                .map {
                    TransferFile(
                        name = it.name,
                        size = it.size,
                        modified = it.modified,
                        uri = it.uri.toString(),
                        mimeType = it.mimeType,
                    )
                }
            val merged = (localFiles + downloaded).sortedByDescending { it.modified }
            runOnUiThread { files.value = merged }
        }, "TransferFiles").start()
    }

    private fun copyToClipboard(text: String) {
        val manager = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        manager.setPrimaryClip(ClipData.newPlainText("文件传输地址", text))
        Toast.makeText(this, "地址已复制", Toast.LENGTH_SHORT).show()
    }

    private fun openTransferFile(file: TransferFile) {
        val uri = if (!file.uri.isNullOrBlank()) {
            Uri.parse(file.uri)
        } else {
            val target = File(sharedDir, file.name)
            if (!target.exists()) {
                Toast.makeText(this, "文件不存在，请刷新后重试", Toast.LENGTH_SHORT).show()
                return
            }
            FileProvider.getUriForFile(this, "$packageName.fileprovider", target)
        }
        val mime = file.mimeType ?: PublicDownloadStore.guessMime(file.name)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, mime)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        try {
            startActivity(Intent.createChooser(intent, "打开文件"))
        } catch (e: ActivityNotFoundException) {
            Toast.makeText(this, "没有可以打开此文件的应用", Toast.LENGTH_SHORT).show()
        }
    }

    private fun loadAssistantPeers() {
        Thread({
            val peers = runCatching { com.tailscale.ipn.TailscaleBridge.getPeers() }
                .getOrDefault(emptyList())
                .filter { it.os.isBlank() || it.os.equals("windows", ignoreCase = true) }
            runOnUiThread {
                assistantPeers.value = peers
                assistantPeersLoaded.value = true
            }
        }, "TailscalePeers").start()
    }

    private fun sendAssistant(peer: TailscalePeer) {
        if (sendingTo.value != null) {
            return
        }
        sendingTo.value = peer.stableId
        Thread({
            val file = File(cacheDir, "WarmLightPC.exe")
            val ready = runCatching {
                if (!file.exists() || file.length() <= 0) {
                    assets.open("pc/WarmLightPC.exe").use { input ->
                        FileOutputStream(file).use { output -> input.copyTo(output) }
                    }
                }
                true
            }.getOrDefault(false)

            if (!ready) {
                runOnUiThread {
                    sendingTo.value = null
                    Toast.makeText(this, "读取助手文件失败", Toast.LENGTH_SHORT).show()
                }
                return@Thread
            }

            com.tailscale.ipn.TailscaleBridge.sendFileToPeer(
                this,
                peer.stableId,
                file,
                "WarmLightPC.exe",
            ) { success, error ->
                runOnUiThread {
                    sendingTo.value = null
                    val message = if (success) {
                        "已发送到 ${peer.name}，请在电脑上接收并运行"
                    } else {
                        "发送失败：${error ?: "请确认 Tailscale 已连接"}"
                    }
                    Toast.makeText(this, message, Toast.LENGTH_LONG).show()
                }
            }
        }, "TaildropSend").start()
    }

    private fun detectAddresses(serverPort: Int): List<TransferAddress> {
        if (serverPort <= 0) {
            return emptyList()
        }
        val found = LinkedHashMap<String, String>()
        try {
            val interfaces = NetworkInterface.getNetworkInterfaces() ?: return emptyList()
            for (networkInterface in interfaces) {
                if (!networkInterface.isUp || networkInterface.isLoopback) {
                    continue
                }
                for (address in networkInterface.inetAddresses) {
                    if (address !is Inet4Address || address.isLoopbackAddress || address.isLinkLocalAddress) {
                        continue
                    }
                    val ip = address.hostAddress ?: continue
                    val label = when {
                        isTailscaleAddress(ip) -> "Tailscale"
                        networkInterface.name.startsWith("wlan") -> "Wi-Fi 局域网"
                        else -> "局域网"
                    }
                    // Keep the first label for a given address.
                    if (!found.containsKey(ip)) {
                        found[ip] = label
                    }
                }
            }
        } catch (_: Exception) {
        }
        return found.entries
            .sortedBy { if (it.value == "Tailscale") 1 else 0 }
            .map { TransferAddress(it.value, "http://${it.key}:$serverPort") }
    }

    private fun isTailscaleAddress(ip: String): Boolean {
        val parts = ip.split('.')
        if (parts.size != 4) {
            return false
        }
        val first = parts[0].toIntOrNull() ?: return false
        val second = parts[1].toIntOrNull() ?: return false
        return first == 100 && second in 64..127
    }
}

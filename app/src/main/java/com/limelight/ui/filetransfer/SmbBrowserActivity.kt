package com.limelight.ui.filetransfer

import android.Manifest
import android.os.Bundle
import android.os.Environment
import android.preference.PreferenceManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.app.ActivityCompat
import com.limelight.ui.theme.MoonlightTheme
import com.tailscale.ipn.TailscalePeer
import jcifs.CIFSContext
import jcifs.config.PropertyConfiguration
import jcifs.context.BaseContext
import jcifs.smb.NtlmPasswordAuthenticator
import jcifs.smb.SmbFile
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.net.URLEncoder
import java.util.Properties

data class SmbEntry(
    val name: String,
    val isDirectory: Boolean,
    val size: Long,
    val modified: Long,
    val file: SmbFile,
)

class SmbBrowserState {
    var host by mutableStateOf("")
    var share by mutableStateOf("")
    var user by mutableStateOf("")
    var password by mutableStateOf("")
    var connected by mutableStateOf(false)
    var loading by mutableStateOf(false)
    var error by mutableStateOf<String?>(null)
    var entries by mutableStateOf<List<SmbEntry>>(emptyList())
    var currentPath by mutableStateOf("")
    var downloading by mutableStateOf<String?>(null)
    var peers by mutableStateOf<List<TailscalePeer>>(emptyList())
    var peersLoaded by mutableStateOf(false)
}

class SmbBrowserActivity : ComponentActivity() {
    private val state = SmbBrowserState()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var cifsContext: CIFSContext? = null
    private val dirStack = ArrayDeque<SmbFile>()
    private val nameStack = ArrayDeque<String>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val prefs = PreferenceManager.getDefaultSharedPreferences(this)
        state.host = prefs.getString(KEY_HOST, "") ?: ""
        state.share = prefs.getString(KEY_SHARE, "") ?: ""
        state.user = prefs.getString(KEY_USER, "") ?: ""

        setContent {
            MoonlightTheme {
                SmbBrowserScreen(
                    state = state,
                    onBack = { finish() },
                    onConnect = { connect() },
                    onDisconnect = { disconnect() },
                    onRefresh = { refresh() },
                    onUp = { navigateUp() },
                    onEnter = { entry -> enterDirectory(entry) },
                    onDownload = { entry -> download(entry) },
                )
            }
        }
        refreshPeers()
    }

    override fun onResume() {
        super.onResume()
        refreshPeers()
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    private fun refreshPeers() {
        scope.launch {
            val peers = withContext(Dispatchers.IO) {
                runCatching { com.tailscale.ipn.TailscaleBridge.getPeers() }.getOrDefault(emptyList())
            }
            state.peers = peers.filter { it.os.isBlank() || it.os.equals("windows", ignoreCase = true) }
            state.peersLoaded = true
        }
    }

    private fun connect() {
        // Accept "smb://host/share", "\\host\share" and plain host names.
        val normalized = state.host.trim()
            .removePrefix("smb://")
            .replace('\\', '/')
            .trim('/')
        val host = normalized.substringBefore('/')
        if (host.isEmpty()) {
            state.error = "请输入电脑地址（IP 或主机名）"
            return
        }
        val inlineShare = normalized.substringAfter('/', "").trim('/')
        val share = state.share.trim().trim('/').ifBlank { inlineShare }

        state.loading = true
        state.error = null

        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val properties = Properties().apply {
                        setProperty("jcifs.smb.client.enableSMB2", "true")
                        setProperty("jcifs.smb.client.minVersion", "SMB202")
                        setProperty("jcifs.smb.client.maxVersion", "SMB311")
                        setProperty("jcifs.smb.client.responseTimeout", "15000")
                        setProperty("jcifs.smb.client.dfs.disabled", "true")
                    }
                    var context: CIFSContext = BaseContext(PropertyConfiguration(properties))
                    if (state.user.isNotBlank() || state.password.isNotEmpty()) {
                        val rawUser = state.user.trim()
                        val domain = if (rawUser.contains('\\')) rawUser.substringBefore('\\') else ""
                        val userName = if (rawUser.contains('\\')) rawUser.substringAfter('\\') else rawUser
                        context = context.withCredentials(
                            NtlmPasswordAuthenticator(domain, userName, state.password),
                        )
                    }
                    cifsContext = context

                    val sharePath = share
                    val url = if (sharePath.isEmpty()) {
                        "smb://$host/"
                    } else {
                        "smb://$host/${encodePath(sharePath)}/"
                    }
                    val root = SmbFile(url, context)
                    root.listFiles()
                    root
                }
            }

            state.loading = false
            result.onSuccess { root ->
                dirStack.clear()
                nameStack.clear()
                dirStack.addLast(root)
                nameStack.addLast(if (share.isEmpty()) "共享列表" else share)
                state.connected = true
                savePrefs()
                listCurrent(root)
            }.onFailure {
                state.error = describe(it)
            }
        }
    }

    private fun disconnect() {
        state.connected = false
        state.entries = emptyList()
        state.error = null
        state.currentPath = ""
        cifsContext = null
        dirStack.clear()
        nameStack.clear()
    }

    private fun refresh() {
        val current = dirStack.lastOrNull() ?: return
        listCurrent(current)
    }

    private fun enterDirectory(entry: SmbEntry) {
        if (!entry.isDirectory || state.loading) {
            return
        }
        scope.launch {
            state.loading = true
            state.error = null
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    SmbFile(entry.file, entry.name + "/").listFiles()
                    entry.file
                }
            }
            state.loading = false
            result.onSuccess {
                dirStack.addLast(entry.file)
                nameStack.addLast(entry.name)
                listCurrent(entry.file)
            }.onFailure {
                state.error = describe(it)
            }
        }
    }

    private fun navigateUp() {
        if (dirStack.size <= 1) {
            return
        }
        dirStack.removeLast()
        nameStack.removeLast()
        val parent = dirStack.last()
        listCurrent(parent)
    }

    private fun listCurrent(dir: SmbFile) {
        state.currentPath = nameStack.joinToString(" / ")
        state.loading = true
        state.error = null
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    (dir.listFiles() ?: emptyArray()).map { file ->
                        SmbEntry(
                            name = file.name.trimEnd('/'),
                            isDirectory = file.isDirectory,
                            size = if (file.isDirectory) 0 else file.length(),
                            modified = file.lastModified(),
                            file = file,
                        )
                    }.sortedWith(
                        compareByDescending<SmbEntry> { it.isDirectory }
                            .thenBy { it.name.lowercase() },
                    )
                }
            }
            state.loading = false
            result.onSuccess {
                state.entries = it
            }.onFailure {
                state.error = describe(it)
                state.entries = emptyList()
            }
        }
    }

    private fun download(entry: SmbEntry) {
        if (entry.isDirectory || state.downloading != null) {
            return
        }
        state.downloading = entry.name
        state.error = null

        if (PublicDownloadStore.needsLegacyPermission(this)) {
            ActivityCompat.requestPermissions(
                this,
                arrayOf(Manifest.permission.WRITE_EXTERNAL_STORAGE),
                REQUEST_STORAGE_PERMISSION,
            )
            state.downloading = null
            Toast.makeText(this, "请允许存储权限后再次下载", Toast.LENGTH_LONG).show()
            return
        }

        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    entry.file.getInputStream().use { input ->
                        PublicDownloadStore.save(this@SmbBrowserActivity, input, entry.name, null)
                    }
                }
            }
            state.downloading = null
            result.onSuccess {
                Toast.makeText(
                    this@SmbBrowserActivity,
                    "已保存到 Download/Moonlight/${it.name}",
                    Toast.LENGTH_LONG,
                ).show()
            }.onFailure {
                state.error = "下载失败：${describe(it)}"
            }
        }
    }

    private fun savePrefs() {
        PreferenceManager.getDefaultSharedPreferences(this)
            .edit()
            .putString(KEY_HOST, state.host.trim())
            .putString(KEY_SHARE, state.share.trim())
            .putString(KEY_USER, state.user.trim())
            .apply()
    }

    private fun encodePath(path: String): String =
        path.split('/')
            .filter { it.isNotEmpty() }
            .joinToString("/") {
                URLEncoder.encode(it, "UTF-8").replace("+", "%20")
            }

    private fun describe(throwable: Throwable): String {
        val message = throwable.message ?: ""
        return when {
            message.contains("STATUS_LOGON_FAILURE") ||
                message.contains("STATUS_ACCESS_DENIED") ||
                message.contains("Logon failure") ->
                "账号或密码错误，或没有访问权限"
            message.contains("STATUS_BAD_NETWORK_NAME") ||
                message.contains("STATUS_OBJECT_NAME_NOT_FOUND") ->
                "共享名称不存在，请检查共享或文件夹名"
            message.contains("UnknownHost") ||
                message.contains("Connection refused") ||
                message.contains("connect") ||
                message.contains("timeout", ignoreCase = true) ->
                "无法连接电脑，请检查地址、Windows 文件共享和防火墙"
            message.isBlank() -> throwable.javaClass.simpleName
            else -> message
        }
    }

    companion object {
        private const val KEY_HOST = "smb_host"
        private const val KEY_SHARE = "smb_share"
        private const val KEY_USER = "smb_user"
        private const val REQUEST_STORAGE_PERMISSION = 9201
    }
}

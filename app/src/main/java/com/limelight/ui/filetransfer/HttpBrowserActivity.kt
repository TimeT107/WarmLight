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
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

data class HttpEntry(
    val name: String,
    val dir: Boolean,
    val size: Long,
    val modified: Long,
    val path: String,
)

class HttpBrowserState {
    var pcName by mutableStateOf("")
    var host by mutableStateOf("")
    var portText by mutableStateOf("8089")
    var connected by mutableStateOf(false)
    var loading by mutableStateOf(false)
    var error by mutableStateOf<String?>(null)
    var entries by mutableStateOf<List<HttpEntry>>(emptyList())
    var currentPath by mutableStateOf("/")
    var downloading by mutableStateOf<String?>(null)
    var peers by mutableStateOf<List<TailscalePeer>>(emptyList())
    var peersLoaded by mutableStateOf(false)
    var agentAvailable by mutableStateOf<Map<String, Boolean>>(emptyMap())
}

class HttpBrowserActivity : ComponentActivity() {
    private val state = HttpBrowserState()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val client = OkHttpClient.Builder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build()
    private val probeClient = OkHttpClient.Builder()
        .connectTimeout(1200, TimeUnit.MILLISECONDS)
        .readTimeout(1200, TimeUnit.MILLISECONDS)
        .build()

    private var baseUrl = ""
    private var autoConnectFromPeersDone = false
    private var userDisconnected = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val prefs = PreferenceManager.getDefaultSharedPreferences(this)
        state.host = prefs.getString(KEY_HOST, "") ?: ""
        state.portText = prefs.getString(KEY_PORT, "8089") ?: "8089"
        val extraHost = intent.getStringExtra(EXTRA_HOST)
        state.pcName = intent.getStringExtra(EXTRA_NAME) ?: ""
        var autoConnectHost: String? = null
        if (!extraHost.isNullOrBlank()) {
            state.host = extraHost
            autoConnectHost = extraHost
        } else if (state.host.isNotBlank()) {
            autoConnectHost = state.host
        }

        setContent {
            MoonlightTheme {
                HttpBrowserScreen(
                    state = state,
                    onBack = { finish() },
                    onConnect = { connect() },
                    onDisconnect = { disconnect() },
                    onRefresh = { list(state.currentPath) },
                    onUp = { navigateUp() },
                    onEnter = { entry -> list(entry.path) },
                    onDownload = { entry -> download(entry) },
                )
            }
        }
        if (autoConnectHost != null) {
            connect()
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
            // Only Windows peers can run the assistant.
            val windowsPeers = peers.filter { it.os.isBlank() || it.os.equals("windows", ignoreCase = true) }
            state.peers = windowsPeers
            state.peersLoaded = true

            val port = state.portText.trim().toIntOrNull() ?: 8089
            val available = withContext(Dispatchers.IO) {
                windowsPeers.associate { peer -> peer.ipv4 to probeAgent(peer.ipv4, port) }
            }
            state.agentAvailable = available

            // Zero-touch: if exactly one Windows PC has the assistant running,
            // connect to it automatically.
            if (!state.connected && !state.loading && !userDisconnected && !autoConnectFromPeersDone) {
                val ready = windowsPeers.filter { available[it.ipv4] == true }
                if (ready.size == 1) {
                    autoConnectFromPeersDone = true
                    state.host = ready.first().ipv4
                    state.portText = port.toString()
                    connect()
                } else if (ready.size > 1) {
                    autoConnectFromPeersDone = true
                }
            }
        }
    }

    private fun probeAgent(ip: String, port: Int): Boolean = runCatching {
        val request = Request.Builder().url("http://$ip:$port/health").build()
        probeClient.newCall(request).execute().use { it.isSuccessful }
    }.getOrDefault(false)

    private fun connect() {
        userDisconnected = false
        val host = state.host.trim()
        val port = state.portText.trim().toIntOrNull()
        if (host.isEmpty() || port == null) {
            state.error = "请输入电脑地址和端口（默认 8089）"
            return
        }
        baseUrl = "http://$host:$port"
        state.loading = true
        state.error = null
        scope.launch {
            val result = withContext(Dispatchers.IO) { runCatching { fetchList("/") } }
            state.loading = false
            result.onSuccess { response ->
                state.connected = true
                state.entries = response.entries
                state.currentPath = response.path
                state.error = null
                PreferenceManager.getDefaultSharedPreferences(this@HttpBrowserActivity)
                    .edit()
                    .putString(KEY_HOST, host)
                    .putString(KEY_PORT, port.toString())
                    .apply()
            }.onFailure {
                baseUrl = ""
                state.error = "未检测到电脑端助手。请先在电脑上用浏览器打开手机文件传输页面，下载 WarmLightPC.exe 并双击运行。"
            }
        }
    }

    private fun disconnect() {
        userDisconnected = true
        state.connected = false
        state.entries = emptyList()
        state.currentPath = "/"
        state.error = null
        baseUrl = ""
    }

    private fun list(path: String) {
        if (!state.connected || state.loading) {
            return
        }
        state.loading = true
        state.error = null
        scope.launch {
            val result = withContext(Dispatchers.IO) { runCatching { fetchList(path) } }
            state.loading = false
            result.onSuccess { response ->
                state.entries = response.entries
                state.currentPath = response.path
            }.onFailure {
                state.error = "读取文件夹失败：${it.message ?: "网络错误"}"
            }
        }
    }

    private fun navigateUp() {
        if (state.currentPath == "/" || state.currentPath.isEmpty()) {
            return
        }
        val parent = state.currentPath.substringBeforeLast('/', "").ifEmpty { "/" }
        list(parent)
    }

    private data class ListResult(val path: String, val entries: List<HttpEntry>)

    private fun fetchList(path: String): ListResult {
        val encoded = URLEncoder.encode(path, "UTF-8")
        val request = Request.Builder().url("$baseUrl/api/list?path=$encoded").build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IllegalStateException("HTTP ${response.code}")
            }
            val body = response.body?.string() ?: throw IllegalStateException("空响应")
            val json = JSONObject(body)
            val currentPath = json.optString("path", path)
            val array = json.optJSONArray("entries")
            val entries = ArrayList<HttpEntry>()
            if (array != null) {
                for (index in 0 until array.length()) {
                    val item = array.optJSONObject(index) ?: continue
                    val name = item.optString("name")
                    if (name.isEmpty()) {
                        continue
                    }
                    val isDir = item.optBoolean("dir", false)
                    entries.add(
                        HttpEntry(
                            name = name,
                            dir = isDir,
                            size = item.optLong("size", 0),
                            modified = item.optLong("modified", 0),
                            path = if (currentPath == "/") "/$name" else "$currentPath/$name",
                        ),
                    )
                }
            }
            return ListResult(currentPath, entries)
        }
    }

    private fun download(entry: HttpEntry) {
        if (entry.dir || state.downloading != null) {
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
                    val encoded = URLEncoder.encode(entry.path, "UTF-8")
                    val request = Request.Builder().url("$baseUrl/download?path=$encoded").build()
                    client.newCall(request).execute().use { response ->
                        if (!response.isSuccessful) {
                            throw IllegalStateException("HTTP ${response.code}")
                        }
                        val body = response.body ?: throw IllegalStateException("空响应")
                        body.byteStream().use { input ->
                            PublicDownloadStore.save(
                                this@HttpBrowserActivity,
                                input,
                                entry.name,
                                null,
                            )
                        }
                    }
                }
            }
            state.downloading = null
            result.onSuccess {
                Toast.makeText(
                    this@HttpBrowserActivity,
                    "已保存到 Download/Moonlight/${it.name}",
                    Toast.LENGTH_LONG,
                ).show()
            }.onFailure {
                state.error = "下载失败：${it.message ?: "网络错误"}"
            }
        }
    }

    companion object {
        const val EXTRA_HOST = "http_extra_host"
        const val EXTRA_NAME = "http_extra_name"
        private const val KEY_HOST = "http_host"
        private const val KEY_PORT = "http_port"
        private const val REQUEST_STORAGE_PERMISSION = 9202
    }
}

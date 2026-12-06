package com.limelight.ui.filetransfer

import android.os.Handler
import android.os.Looper
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.net.ServerSocket
import java.net.Socket
import java.net.URLDecoder
import java.nio.charset.StandardCharsets
import java.util.Locale
import kotlin.concurrent.thread

/**
 * Minimal HTTP file server used by the built-in file transfer screen.
 * The PC opens the shown URL in a browser and can upload/download files
 * over the local network or a Tailscale tunnel.
 */
class FileTransferServer(
    private val rootDir: File,
    private val onFilesChanged: () -> Unit,
    private val assistantProvider: (() -> ByteArray?)? = null,
) {
    @Volatile
    private var assistantCache: ByteArray? = null
    @Volatile
    private var serverSocket: ServerSocket? = null
    private val mainHandler = Handler(Looper.getMainLooper())

    var port: Int = 0
        private set

    fun start(preferredPort: Int = DEFAULT_PORT): Boolean {
        if (serverSocket != null) {
            return true
        }
        rootDir.mkdirs()

        var socket: ServerSocket? = null
        var chosen = preferredPort
        for (offset in 0..20) {
            try {
                socket = ServerSocket(preferredPort + offset)
                chosen = preferredPort + offset
                break
            } catch (_: IOException) {
            }
        }
        if (socket == null) {
            return false
        }

        serverSocket = socket
        port = chosen
        thread(name = "file-transfer-accept", isDaemon = true) {
            while (!socket.isClosed) {
                val client = try {
                    socket.accept()
                } catch (_: IOException) {
                    break
                }
                thread(name = "file-transfer-client", isDaemon = true) {
                    handleClient(client)
                }
            }
        }
        return true
    }

    fun stop() {
        try {
            serverSocket?.close()
        } catch (_: IOException) {
        }
        serverSocket = null
    }

    private fun handleClient(client: Socket) {
        client.use { socket ->
            try {
                socket.soTimeout = 20000
                val input = BufferedInputStream(socket.getInputStream())
                val output = socket.getOutputStream()
                val header = readHeader(input) ?: return
                val requestLine = header.lineSequence().firstOrNull() ?: return
                val parts = requestLine.split(' ')
                if (parts.size < 2) {
                    sendText(output, 400, "Bad Request")
                    return
                }

                val method = parts[0].uppercase(Locale.ROOT)
                val target = parts[1]
                val queryIndex = target.indexOf('?')
                val path = if (queryIndex >= 0) target.substring(0, queryIndex) else target
                val query = parseQuery(if (queryIndex >= 0) target.substring(queryIndex + 1) else "")

                when {
                    method == "GET" && (path == "/" || path == "/index.html") -> sendPage(output)
                    method == "GET" && path == "/api/files" -> sendJson(output, buildFileList())
                    method == "GET" && path == "/download" -> sendFile(output, query["name"])
                    method == "GET" && path == "/assistant.exe" -> sendAssistant(output)
                    method == "POST" && path == "/upload" ->
                        receiveUpload(input, output, header, query["name"])
                    method == "GET" && path == "/favicon.ico" -> sendText(output, 204, "")
                    else -> sendText(output, 404, "Not Found")
                }
            } catch (_: Exception) {
                try {
                    sendText(socket.getOutputStream(), 500, "Server Error")
                } catch (_: Exception) {
                }
            }
        }
    }

    private fun readHeader(input: InputStream): String? {
        val buffer = ByteArrayOutputStream()
        var matched = 0
        while (buffer.size() < 16384) {
            val value = input.read()
            if (value < 0) {
                return null
            }
            buffer.write(value)
            matched = when {
                value == '\r'.code && (matched == 0 || matched == 2) -> matched + 1
                value == '\n'.code && (matched == 1 || matched == 3) -> matched + 1
                else -> 0
            }
            if (matched == 4) {
                return buffer.toString(StandardCharsets.ISO_8859_1.name())
            }
        }
        return null
    }

    private fun parseQuery(raw: String): Map<String, String> {
        if (raw.isEmpty()) {
            return emptyMap()
        }
        return raw.split('&').mapNotNull { pair ->
            if (pair.isEmpty()) {
                return@mapNotNull null
            }
            val index = pair.indexOf('=')
            val key = if (index >= 0) pair.substring(0, index) else pair
            val value = if (index >= 0) pair.substring(index + 1) else ""
            decode(key) to decode(value)
        }.toMap()
    }

    private fun decode(value: String): String =
        try {
            URLDecoder.decode(value, StandardCharsets.UTF_8.name())
        } catch (_: Exception) {
            value
        }

    private fun sanitizeName(raw: String?): String? {
        if (raw.isNullOrBlank()) {
            return null
        }
        val name = raw.replace('\\', '/').substringAfterLast('/').trim()
        if (name.isEmpty() || name == "." || name == "..") {
            return null
        }
        return name.replace(Regex("[\\u0000-\\u001f]"), "_").take(180)
    }

    private fun buildFileList(): String {
        val files = (rootDir.listFiles() ?: emptyArray())
            .filter { it.isFile }
            .sortedByDescending { it.lastModified() }
        val array = JSONArray()
        for (file in files) {
            array.put(
                JSONObject()
                    .put("name", file.name)
                    .put("size", file.length())
                    .put("modified", file.lastModified()),
            )
        }
        return array.toString()
    }

    private fun sendAssistant(output: OutputStream) {
        val bytes = assistantCache ?: assistantProvider?.invoke()?.also { assistantCache = it }
        if (bytes == null) {
            sendText(output, 404, "Assistant Not Bundled")
            return
        }
        writeHeaders(
            output,
            200,
            "OK",
            "application/octet-stream",
            bytes.size.toLong(),
            "Content-Disposition: attachment; filename=\"WarmLightPC.exe\"\r\n",
        )
        output.write(bytes)
        output.flush()
    }

    private fun sendPage(output: OutputStream) {
        val bytes = PAGE_HTML.toByteArray(StandardCharsets.UTF_8)
        writeHeaders(output, 200, "OK", "text/html; charset=utf-8", bytes.size.toLong())
        output.write(bytes)
        output.flush()
    }

    private fun sendJson(output: OutputStream, json: String) {
        val bytes = json.toByteArray(StandardCharsets.UTF_8)
        writeHeaders(output, 200, "OK", "application/json; charset=utf-8", bytes.size.toLong())
        output.write(bytes)
        output.flush()
    }

    private fun sendFile(output: OutputStream, rawName: String?) {
        val name = sanitizeName(rawName)
        val file = if (name != null) File(rootDir, name) else null
        if (file == null || !file.exists() || !file.isFile) {
            sendText(output, 404, "File Not Found")
            return
        }

        val encodedName = java.net.URLEncoder.encode(file.name, StandardCharsets.UTF_8.name())
            .replace("+", "%20")
        val asciiName = file.name.replace(Regex("[^\\x20-\\x7e]"), "_").replace("\"", "_")
        writeHeaders(
            output,
            200,
            "OK",
            contentTypeFor(file.name),
            file.length(),
            "Content-Disposition: attachment; filename=\"$asciiName\"; filename*=UTF-8''$encodedName\r\n",
        )
        FileInputStream(file).use { input ->
            input.copyTo(output)
        }
        output.flush()
    }

    private fun receiveUpload(
        input: InputStream,
        output: OutputStream,
        header: String,
        rawName: String?,
    ) {
        val name = sanitizeName(rawName)
        if (name == null) {
            sendText(output, 400, "Invalid file name")
            return
        }
        val contentLength = header.lineSequence()
            .firstOrNull { it.startsWith("Content-Length:", ignoreCase = true) }
            ?.substringAfter(':')
            ?.trim()
            ?.toLongOrNull()
        if (contentLength == null || contentLength < 0) {
            sendText(output, 411, "Length Required")
            return
        }

        val target = uniqueFile(name)
        try {
            FileOutputStream(target).use { fileOutput ->
                var remaining = contentLength
                val buffer = ByteArray(64 * 1024)
                while (remaining > 0) {
                    val read = input.read(buffer, 0, minOf(buffer.size.toLong(), remaining).toInt())
                    if (read < 0) {
                        break
                    }
                    fileOutput.write(buffer, 0, read)
                    remaining -= read
                }
            }
        } catch (_: Exception) {
            target.delete()
            sendText(output, 500, "Write Failed")
            return
        }

        mainHandler.post(onFilesChanged)
        sendJson(output, JSONObject().put("ok", true).put("name", target.name).toString())
    }

    private fun uniqueFile(name: String): File {
        val file = File(rootDir, name)
        if (!file.exists()) {
            return file
        }
        val dot = name.lastIndexOf('.')
        val base = if (dot > 0) name.substring(0, dot) else name
        val extension = if (dot > 0) name.substring(dot) else ""
        var index = 1
        while (true) {
            val candidate = File(rootDir, "$base ($index)$extension")
            if (!candidate.exists()) {
                return candidate
            }
            index++
        }
    }

    private fun sendText(output: OutputStream, code: Int, text: String) {
        val bytes = text.toByteArray(StandardCharsets.UTF_8)
        writeHeaders(output, code, statusText(code), "text/plain; charset=utf-8", bytes.size.toLong())
        output.write(bytes)
        output.flush()
    }

    private fun writeHeaders(
        output: OutputStream,
        code: Int,
        status: String,
        contentType: String,
        contentLength: Long,
        extraHeaders: String = "",
    ) {
        val headers = buildString {
            append("HTTP/1.1 $code $status\r\n")
            append("Content-Type: $contentType\r\n")
            append("Content-Length: $contentLength\r\n")
            append("Cache-Control: no-store\r\n")
            append("Connection: close\r\n")
            append(extraHeaders)
            append("\r\n")
        }
        output.write(headers.toByteArray(StandardCharsets.ISO_8859_1))
    }

    private fun statusText(code: Int): String = when (code) {
        200 -> "OK"
        204 -> "No Content"
        400 -> "Bad Request"
        404 -> "Not Found"
        411 -> "Length Required"
        else -> "Server Error"
    }

    private fun contentTypeFor(name: String): String = when (name.substringAfterLast('.', "").lowercase(Locale.ROOT)) {
        "jpg", "jpeg" -> "image/jpeg"
        "png" -> "image/png"
        "gif" -> "image/gif"
        "webp" -> "image/webp"
        "mp4" -> "video/mp4"
        "mp3" -> "audio/mpeg"
        "txt", "log", "md" -> "text/plain; charset=utf-8"
        "json" -> "application/json; charset=utf-8"
        "pdf" -> "application/pdf"
        "apk" -> "application/vnd.android.package-archive"
        "zip" -> "application/zip"
        else -> "application/octet-stream"
    }

    companion object {
        const val DEFAULT_PORT = 8088

        private val PAGE_HTML = """
<!DOCTYPE html>
<html lang="zh-CN">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<title>Moonlight 文件传输</title>
<style>
:root{--bg:#0f1115;--card:#1a1d23;--card2:#23272f;--text:#e6e8ee;--muted:#9aa0ac;--primary:#aac7ff;--on-primary:#0a305f;--ok:#7ddba3;--err:#ffb4ab}
*{box-sizing:border-box}
body{margin:0;background:var(--bg);color:var(--text);font-family:system-ui,-apple-system,"Segoe UI",Roboto,"Noto Sans SC",sans-serif;padding:20px}
.wrap{max-width:760px;margin:0 auto;display:flex;flex-direction:column;gap:16px}
h1{font-size:22px;margin:0 0 4px}
.sub{color:var(--muted);font-size:13px}
.card{background:var(--card);border-radius:22px;padding:18px}
.drop{border:2px dashed #3a404b;border-radius:18px;padding:26px 16px;text-align:center;color:var(--muted);transition:.2s;cursor:pointer}
.drop.on{border-color:var(--primary);background:rgba(170,199,255,.08);color:var(--text)}
.btn{display:inline-flex;align-items:center;gap:6px;border:0;border-radius:999px;padding:10px 18px;background:var(--primary);color:var(--on-primary);font-size:14px;font-weight:600;cursor:pointer}
.btn.ghost{background:var(--card2);color:var(--text)}
.row{display:flex;align-items:center;justify-content:space-between;gap:12px;padding:12px 4px;border-bottom:1px solid #2b3039}
.row:last-child{border-bottom:0}
.name{font-size:14px;word-break:break-all}
.meta{color:var(--muted);font-size:12px;margin-top:3px}
a{color:var(--primary);text-decoration:none;font-size:13px;white-space:nowrap}
.hint{color:var(--muted);font-size:12px;line-height:1.7}
#bar{height:6px;background:#2b3039;border-radius:6px;overflow:hidden;display:none;margin-top:12px}
#bar i{display:block;height:100%;width:0;background:var(--primary);transition:width .15s}
#status{font-size:12px;color:var(--muted);margin-top:8px;min-height:17px}
.empty{color:var(--muted);font-size:13px;text-align:center;padding:18px 0}
</style>
</head>
<body>
<div class="wrap">
  <div>
    <h1>Moonlight 文件传输</h1>
    <div class="sub">手机与电脑需在同一 Wi-Fi，或都已连接同一个 Tailscale 账号</div>
  </div>
  <div class="card">
    <strong style="font-size:15px">电脑端助手 · 免账号浏览</strong>
    <p class="hint" style="margin:8px 0 12px">下载并在电脑上双击运行，然后打开手机上的“文件传输 → 免账号浏览”，输入电脑 IP 即可浏览并下载电脑文件，无需 Windows 账号密码。</p>
    <a class="btn" href="/assistant.exe">下载 WarmLightPC.exe</a>
  </div>
  <div class="card">
    <div class="drop" id="drop">
      <div style="font-size:16px;margin-bottom:6px">拖拽文件到这里，或点击选择</div>
      <div>支持多文件，上传后保存在手机共享文件夹</div>
    </div>
    <input type="file" id="picker" multiple style="display:none">
    <div id="bar"><i></i></div>
    <div id="status"></div>
  </div>
  <div class="card">
    <div style="display:flex;align-items:center;justify-content:space-between;margin-bottom:6px">
      <strong style="font-size:15px">手机上的文件</strong>
      <button class="btn ghost" id="refresh">刷新</button>
    </div>
    <div id="files"><div class="empty">加载中…</div></div>
  </div>
  <div class="hint">提示：传输期间请保持手机上的“文件传输”页面打开。下载大文件时浏览器会自动流式保存，无需等待全部载入内存。</div>
</div>
<script>
var drop=document.getElementById('drop'),picker=document.getElementById('picker');
var bar=document.getElementById('bar'),barInner=bar.firstElementChild,statusEl=document.getElementById('status');
var filesEl=document.getElementById('files');
drop.onclick=function(){picker.click()};
picker.onchange=function(){if(picker.files&&picker.files.length){uploadAll(picker.files)}picker.value=''};
['dragenter','dragover'].forEach(function(n){drop.addEventListener(n,function(e){e.preventDefault();drop.classList.add('on')})});
['dragleave','drop'].forEach(function(n){drop.addEventListener(n,function(e){e.preventDefault();drop.classList.remove('on')})});
drop.addEventListener('drop',function(e){if(e.dataTransfer&&e.dataTransfer.files.length){uploadAll(e.dataTransfer.files)}});
document.getElementById('refresh').onclick=loadFiles;

function fmtSize(n){if(n<1024)return n+' B';if(n<1048576)return (n/1024).toFixed(1)+' KB';if(n<1073741824)return (n/1048576).toFixed(1)+' MB';return (n/1073741824).toFixed(2)+' GB'}
function esc(s){return String(s).replace(/[&<>"']/g,function(c){return {'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[c]})}

function loadFiles(){
  filesEl.innerHTML='<div class="empty">加载中…</div>';
  fetch('/api/files',{cache:'no-store'}).then(function(r){return r.json()}).then(function(list){
    if(!list.length){filesEl.innerHTML='<div class="empty">还没有文件，先上传一个吧</div>';return}
    filesEl.innerHTML=list.map(function(f){
      var d=new Date(f.modified);
      return '<div class="row"><div><div class="name">'+esc(f.name)+'</div><div class="meta">'+fmtSize(f.size)+' · '+d.toLocaleString()+'</div></div><a href="/download?name='+encodeURIComponent(f.name)+'">下载</a></div>'
    }).join('')
  }).catch(function(){filesEl.innerHTML='<div class="empty">加载失败，请下拉刷新</div>'})
}

function uploadOne(file){
  return new Promise(function(resolve,reject){
    var xhr=new XMLHttpRequest();
    xhr.open('POST','/upload?name='+encodeURIComponent(file.name));
    xhr.upload.onprogress=function(e){if(e.lengthComputable){barInner.style.width=(e.loaded/e.total*100)+'%'}};
    xhr.onload=function(){xhr.status==200?resolve():reject(new Error('HTTP '+xhr.status))};
    xhr.onerror=function(){reject(new Error('网络错误'))};
    xhr.send(file);
  });
}

function uploadAll(fileList){
  var files=Array.prototype.slice.call(fileList);
  var i=0;
  bar.style.display='block';barInner.style.width='0%';
  function next(){
    if(i>=files.length){statusEl.textContent='全部上传完成';bar.style.display='none';loadFiles();return}
    var f=files[i++];
    statusEl.textContent='正在上传 '+f.name+'（'+i+'/'+files.length+'）';
    uploadOne(f).then(next).catch(function(err){statusEl.textContent='上传失败：'+err.message;bar.style.display='none'});
  }
  next();
}

loadFiles();
</script>
</body>
</html>
        """.trimIndent()
    }
}

package com.limelight.ui.filetransfer

import android.Manifest
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.webkit.MimeTypeMap
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.util.Locale

/**
 * Saves files downloaded from the PC into the public Download folder.
 * Android 10+ uses MediaStore (scoped storage); older versions write directly.
 */
object PublicDownloadStore {
    private const val RELATIVE_DIR = "Download/WarmLight"
    private const val LEGACY_FOLDER = "Moonlight"

    data class Item(
        val name: String,
        val size: Long,
        val modified: Long,
        val uri: Uri,
        val mimeType: String,
    )

    data class Saved(
        val name: String,
        val uri: Uri,
        val mimeType: String,
    )

    fun needsLegacyPermission(context: Context): Boolean {
        return Build.VERSION.SDK_INT <= Build.VERSION_CODES.P &&
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.WRITE_EXTERNAL_STORAGE,
                ) != PackageManager.PERMISSION_GRANTED
    }

    @Throws(IOException::class)
    fun save(
        context: Context,
        input: InputStream,
        displayName: String,
        mimeType: String?,
    ): Saved {
        val mime = mimeType ?: guessMime(displayName)
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            saveWithMediaStore(context, input, displayName, mime)
        } else {
            saveLegacy(context, input, displayName, mime)
        }
    }

    private fun saveWithMediaStore(
        context: Context,
        input: InputStream,
        displayName: String,
        mimeType: String,
    ): Saved {
        val resolver = context.contentResolver
        val name = uniqueMediaName(context, displayName)
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, name)
            put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
            put(MediaStore.MediaColumns.RELATIVE_PATH, "$RELATIVE_DIR/")
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val collection = MediaStore.Downloads.EXTERNAL_CONTENT_URI
        val uri = resolver.insert(collection, values)
            ?: throw IOException("无法创建下载文件")

        try {
            resolver.openOutputStream(uri)?.use { output ->
                input.copyTo(output)
            } ?: throw IOException("无法写入下载文件")

            val done = ContentValues().apply {
                put(MediaStore.MediaColumns.IS_PENDING, 0)
            }
            resolver.update(uri, done, null, null)
            return Saved(name, uri, mimeType)
        } catch (e: Exception) {
            runCatching { resolver.delete(uri, null, null) }
            throw if (e is IOException) e else IOException(e)
        }
    }

    private fun saveLegacy(
        context: Context,
        input: InputStream,
        displayName: String,
        mimeType: String,
    ): Saved {
        @Suppress("DEPRECATION")
        val base = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
        val directory = File(base, LEGACY_FOLDER)
        if (!directory.exists() && !directory.mkdirs()) {
            throw IOException("无法创建 Download/$LEGACY_FOLDER 目录")
        }
        val target = uniqueLegacyFile(directory, displayName)
        target.outputStream().use { output -> input.copyTo(output) }
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            target,
        )
        return Saved(target.name, uri, mimeType)
    }

    fun list(context: Context): List<Item> {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            listMediaStore(context)
        } else {
            listLegacy(context)
        }
    }

    private fun listMediaStore(context: Context): List<Item> {
        val projection = arrayOf(
            MediaStore.MediaColumns._ID,
            MediaStore.MediaColumns.DISPLAY_NAME,
            MediaStore.MediaColumns.SIZE,
            MediaStore.MediaColumns.DATE_MODIFIED,
            MediaStore.MediaColumns.MIME_TYPE,
        )
        val result = ArrayList<Item>()
        context.contentResolver.query(
            MediaStore.Downloads.EXTERNAL_CONTENT_URI,
            projection,
            "${MediaStore.MediaColumns.RELATIVE_PATH} LIKE ?",
            arrayOf("$RELATIVE_DIR%"),
            "${MediaStore.MediaColumns.DATE_MODIFIED} DESC",
        )?.use { cursor ->
            val idIndex = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns._ID)
            val nameIndex = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DISPLAY_NAME)
            val sizeIndex = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.SIZE)
            val modifiedIndex = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DATE_MODIFIED)
            val mimeIndex = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.MIME_TYPE)
            while (cursor.moveToNext()) {
                val id = cursor.getLong(idIndex)
                val name = cursor.getString(nameIndex) ?: continue
                val mime = cursor.getString(mimeIndex) ?: guessMime(name)
                result.add(
                    Item(
                        name = name,
                        size = cursor.getLong(sizeIndex),
                        modified = cursor.getLong(modifiedIndex) * 1000L,
                        uri = ContentUris.withAppendedId(
                            MediaStore.Downloads.EXTERNAL_CONTENT_URI,
                            id,
                        ),
                        mimeType = mime,
                    ),
                )
            }
        }
        return result
    }

    @Suppress("DEPRECATION")
    private fun listLegacy(context: Context): List<Item> {
        val base = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
        val directory = File(base, LEGACY_FOLDER)
        return (directory.listFiles() ?: emptyArray())
            .filter { it.isFile }
            .mapNotNull { file ->
                val uri = runCatching {
                    FileProvider.getUriForFile(
                        context,
                        "${context.packageName}.fileprovider",
                        file,
                    )
                }.getOrNull() ?: return@mapNotNull null
                Item(file.name, file.length(), file.lastModified(), uri, guessMime(file.name))
            }
    }

    private fun uniqueMediaName(context: Context, displayName: String): String {
        var candidate = displayName
        var index = 1
        while (mediaNameExists(context, candidate)) {
            candidate = appendIndex(displayName, index)
            index++
        }
        return candidate
    }

    private fun mediaNameExists(context: Context, name: String): Boolean {
        context.contentResolver.query(
            MediaStore.Downloads.EXTERNAL_CONTENT_URI,
            arrayOf(MediaStore.MediaColumns._ID),
            "${MediaStore.MediaColumns.DISPLAY_NAME} = ? AND ${MediaStore.MediaColumns.RELATIVE_PATH} LIKE ?",
            arrayOf(name, "$RELATIVE_DIR%"),
            null,
        )?.use { cursor -> return cursor.moveToFirst() }
        return false
    }

    private fun uniqueLegacyFile(directory: File, displayName: String): File {
        val file = File(directory, displayName)
        if (!file.exists()) {
            return file
        }
        var index = 1
        while (true) {
            val candidate = File(directory, appendIndex(displayName, index))
            if (!candidate.exists()) {
                return candidate
            }
            index++
        }
    }

    private fun appendIndex(name: String, index: Int): String {
        val dot = name.lastIndexOf('.')
        return if (dot > 0) {
            "${name.substring(0, dot)} ($index)${name.substring(dot)}"
        } else {
            "$name ($index)"
        }
    }

    fun guessMime(name: String): String {
        val extension = name.substringAfterLast('.', "").lowercase(Locale.getDefault())
        return MimeTypeMap.getSingleton().getMimeTypeFromExtension(extension)
            ?: "application/octet-stream"
    }

    fun openIntent(item: Item): Intent {
        return Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(item.uri, item.mimeType)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }
}

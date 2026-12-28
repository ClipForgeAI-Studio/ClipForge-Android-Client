package com.tharunbirla.librecuts

import android.content.Context
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import org.json.JSONObject

object PcStorage {
    fun isLocal(context: Context): Boolean = context.getSharedPreferences("settings", 0).getString("work_mode", "") == "local"
    fun save(context: Context, file: File, sourceName: String = file.name): String {
        ClientLicense.require(context)
        require(file.isFile && file.length() > 0) { "Пустой файл" }
        if (isLocal(context)) {
            val name = sourceName.substringAfterLast('/').substringAfterLast('\\').replace(Regex("""[<>:"/\\|?*]"""), "_").substringBeforeLast('.') + ".mp4"
            if (android.os.Build.VERSION.SDK_INT < 29) {
                val dir = context.getExternalFilesDir(android.os.Environment.DIRECTORY_MOVIES) ?: context.filesDir
                val target = File(dir, System.currentTimeMillis().toString() + "_" + name)
                file.copyTo(target)
                return target.absolutePath
            }
            val values = android.content.ContentValues().apply {
                put(android.provider.MediaStore.MediaColumns.DISPLAY_NAME, name)
                put(android.provider.MediaStore.MediaColumns.MIME_TYPE, "video/mp4")
                put(android.provider.MediaStore.MediaColumns.RELATIVE_PATH, "Movies/ClipForge")
                put(android.provider.MediaStore.MediaColumns.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(android.provider.MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values) ?: throw java.io.IOException("Не удалось создать файл")
            try {
                resolver.openOutputStream(uri)?.use { out -> file.inputStream().use { it.copyTo(out) } } ?: throw java.io.IOException("Не удалось открыть файл")
                resolver.update(uri, android.content.ContentValues().apply { put(android.provider.MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
                return "Movies/ClipForge/" + name
            } catch(e: Exception) { resolver.delete(uri, null, null); throw e }
        }
        val base = context.getSharedPreferences("settings", 0).getString("url", "http://192.168.0.235:8765")!!.trimEnd('/')
        ClientLicense.requireServer(context, base)
        val url = URL(base + "/api/mobile/save-video")
        require(url.protocol == "http" || url.protocol == "https")
        val connection = url.openConnection() as HttpURLConnection
        try {
            connection.requestMethod = "POST"
            connection.instanceFollowRedirects = false
            connection.connectTimeout = 15000
            connection.readTimeout = 300000
            connection.doOutput = true
            connection.setRequestProperty("Content-Type", "video/mp4")
            connection.setRequestProperty("X-CF-Name", android.net.Uri.encode(sourceName))
            connection.setFixedLengthStreamingMode(file.length())
            file.inputStream().use { input -> connection.outputStream.use { input.copyTo(it, 1024 * 1024) } }
            val code = connection.responseCode
            val body = (if (code in 200..299) connection.inputStream else connection.errorStream)?.bufferedReader()?.use { it.readText() } ?: ""
            if (code !in 200..299) throw java.io.IOException("HTTP $code: $body")
            val json = JSONObject(body)
            check(json.getLong("size") == file.length()) { "Размер файла не совпадает" }
            return json.getString("saved_path")
        } finally { connection.disconnect() }
    }
}

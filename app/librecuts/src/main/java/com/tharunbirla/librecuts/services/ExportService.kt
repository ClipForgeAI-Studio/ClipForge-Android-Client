package com.tharunbirla.librecuts.services

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.IBinder
import android.provider.MediaStore
import android.util.Log
import android.widget.Toast
import androidx.core.app.NotificationCompat
import androidx.localbroadcastmanager.content.LocalBroadcastManager
import com.tharunbirla.librecuts.MainActivity
import com.tharunbirla.librecuts.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.io.File

class ExportService : Service() {

    private val TAG = "ExportService"
    private val CHANNEL_ID = "ExportChannel"
    private val NOTIFICATION_ID = 1001

    private val serviceJob = Job()
    private val serviceScope = CoroutineScope(Dispatchers.IO + serviceJob)
    private lateinit var ffmpegEngine: FFmpegRenderEngine
    private var renderJob: Job? = null
    @Volatile private var localCancel = false
    @Volatile private var saving = false
    private val localPrefs by lazy { getSharedPreferences("cf_local_manual", Context.MODE_PRIVATE) }

    companion object {
        const val ACTION_CANCEL_LOCAL = "com.clipforge.mobile.CANCEL_LOCAL_MANUAL"
        @JvmField @Volatile var localRendering = false
        const val ACTION_EXPORT_PROGRESS = "com.tharunbirla.librecuts.ACTION_EXPORT_PROGRESS"
        const val ACTION_EXPORT_SUCCESS = "com.tharunbirla.librecuts.ACTION_EXPORT_SUCCESS"
        const val ACTION_EXPORT_FAILURE = "com.tharunbirla.librecuts.ACTION_EXPORT_FAILURE"

        const val EXTRA_PROGRESS = "extra_progress"
        const val EXTRA_SAVED_URI = "extra_saved_uri"
        const val EXTRA_ERROR = "extra_error"

        const val EXTRA_COMMAND = "extra_command"
        const val EXTRA_TEMP_OUTPUT_PATH = "extra_temp_output_path"
        const val EXTRA_SOURCE_NAME = "extra_source_name"
        const val EXTRA_CONCAT_FILE_PATH = "extra_concat_file_path"
        const val EXTRA_TOTAL_DURATION_SECS = "extra_total_duration_secs"
        const val EXTRA_IS_AUDIO_ONLY = "extra_is_audio_only"
    }

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        ffmpegEngine = FFmpegRenderEngine(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_CANCEL_LOCAL) {
            if (localRendering && !saving) {
                localCancel = true
                renderJob?.cancel()
            }
            return START_NOT_STICKY
        }
        if (intent == null) {
            stopSelf()
            return START_NOT_STICKY
        }

        if (!com.tharunbirla.librecuts.ClientLicense.active(this)) {
            broadcastFailure(com.tharunbirla.librecuts.ClientLicense.status(this))
            stopSelf()
            return START_NOT_STICKY
        }
        val command = intent.getStringExtra(EXTRA_COMMAND) ?: return START_NOT_STICKY
        val tempOutputPath = intent.getStringExtra(EXTRA_TEMP_OUTPUT_PATH) ?: return START_NOT_STICKY
        val concatFilePath = intent.getStringExtra(EXTRA_CONCAT_FILE_PATH)
        val durationSecs = intent.getDoubleExtra(EXTRA_TOTAL_DURATION_SECS, 0.0)
        val isAudioOnly = intent.getBooleanExtra(EXTRA_IS_AUDIO_ONLY, false)
        val localOnlyAtStart = com.tharunbirla.librecuts.PcStorage.isLocal(this)
        val folderAtStart = if (localOnlyAtStart && !isAudioOnly) com.tharunbirla.librecuts.StorageFolders.get(this, "exports") else ""
        val sourceName = intent.getStringExtra(EXTRA_SOURCE_NAME).orEmpty().ifBlank { "Видео" }

        if (renderJob?.isActive == true) return START_NOT_STICKY
        val localVideo = localOnlyAtStart && !isAudioOnly
        val localId = "manual-" + java.util.UUID.randomUUID().toString()
        localCancel = false
        saving = false
        if (localVideo) {
            localRendering = true
            localPrefs.edit().putString("active", org.json.JSONObject().put("id",localId).put("name",sourceName).put("progress",0).toString()).apply()
        }
        startForeground(NOTIFICATION_ID, buildNotification(0, "Exporting..."))

        renderJob = serviceScope.launch {
            var manualState = "error"
            var manualMessage = "Ошибка экспорта"
            var manualUri: Uri? = null
            var retainedPath = ""
            try {
                val result = ffmpegEngine.exportFinal(
                    ffmpegCommand = command,
                    totalDurationSecs = durationSecs,
                    onProgress = { progress ->
                        updateNotification(progress, "Exporting...")
                        broadcastProgress(progress)
                        if(localVideo) localPrefs.edit().putString("active",org.json.JSONObject().put("id",localId).put("name",sourceName).put("progress",progress).put("saving",saving).toString()).apply()
                    }
                )

                val tempFile = File(tempOutputPath)
                val concatFile = concatFilePath?.let { File(it) }

                if(localCancel) throw kotlinx.coroutines.CancellationException("Export cancelled")
                when (result) {
                    is FFmpegRenderEngine.RenderResult.Success -> {
                        saving = true
                        if(localVideo) localPrefs.edit().putString("active",org.json.JSONObject().put("id",localId).put("name",sourceName).put("progress",99).put("saving",true).toString()).apply()
                        val savedUri = saveVideoToGallery(tempFile, isAudioOnly, sourceName, folderAtStart)
                        val pcResult = if (isAudioOnly) "Аудио сохранено на телефоне" else if (localOnlyAtStart || com.tharunbirla.librecuts.PcStorage.isLocal(this@ExportService)) "Видео сохранено на телефоне" else try {
                            "ПК: " + com.tharunbirla.librecuts.PcStorage.save(this@ExportService, tempFile, sourceName)
                        } catch (e: Exception) { "На ПК не сохранено: " + (e.message ?: "Ошибка сети") }
                        if (savedUri != null) {
                            manualState = "done"; manualMessage = "Сохранено на телефоне"; manualUri = savedUri
                            showCompletionNotification("ClipForge", pcResult, savedUri)
                            broadcastSuccess(savedUri.toString(), pcResult)
                            Log.d(TAG, "Export successful: $savedUri")
                        } else {
                            if (localVideo && folderAtStart.isNotEmpty()) {
                                val dir = File(filesDir, "cf-local-ready")
                                dir.mkdirs()
                                val name = sourceName.substringAfterLast('/').substringAfterLast('\\')
                                    .replace(Regex("""[<>:"/\\|?*\x00-\x1f\x7f]"""), "_")
                                    .substringBeforeLast('.').take(45).ifBlank { "Видео" }
                                val retained = File(dir, localId + "-" + name + ".mp4")
                                if (tempFile.renameTo(retained)) {
                                    retainedPath = retained.absolutePath
                                    manualMessage = "Папка недоступна · видео можно сохранить копией из центра экспорта"
                                } else manualMessage = "Не удалось сохранить видео в выбранную папку"
                            }
                            showCompletionNotification("ClipForge", manualMessage, null)
                            broadcastFailure(manualMessage)
                        }
                    }
                    is FFmpegRenderEngine.RenderResult.Failure -> {
                        showCompletionNotification("Export Failed", "Error during rendering", null)
                        broadcastFailure(result.error)
                        Log.e(TAG, "Export failed: ${result.error}")
                    }
                    is FFmpegRenderEngine.RenderResult.Cancelled -> {
                        manualState = "cancelled"; manualMessage = "Отменено"
                        showCompletionNotification("Export Cancelled", "The export was cancelled", null)
                        broadcastFailure("Export cancelled")
                    }
                }

                // Cleanup temp files
                if (tempFile.exists()) tempFile.delete()
                if (concatFile?.exists() == true) concatFile.delete()

            } catch (e: Exception) {
                if(localCancel) { manualState = "cancelled"; manualMessage = "Отменено" }
                Log.e(TAG, "Export exception", e)
                if(localCancel) { showCompletionNotification("Export Cancelled", "Отменено", null); broadcastFailure("Export cancelled") }
                else { showCompletionNotification("Export Failed", e.message ?: "Unknown error", null); broadcastFailure(e.message ?: "Unknown error") }
            } finally {
                if(localVideo) {
                    if(localCancel && manualState!="done") { manualState="cancelled"; manualMessage="Отменено" }
                    val history = try { org.json.JSONArray(localPrefs.getString("history","[]")) } catch(e:Exception) { org.json.JSONArray() }
                    val rows = org.json.JSONArray()
                    for(i in maxOf(0,history.length()-149) until history.length()) rows.put(history.optJSONObject(i))
                    rows.put(org.json.JSONObject().put("id",localId).put("name",sourceName).put("state",manualState).put("message",manualMessage).put("progress",if(manualState=="done")100 else 0).put("uri",manualUri?.toString()?:"").put("retained",retainedPath))
                    localPrefs.edit().remove("active").putString("history",rows.toString()).apply()
                    localRendering=false
                }
                if(localCancel) { File(tempOutputPath).delete(); concatFilePath?.let { File(it).delete() } }
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
        }

        return START_NOT_STICKY
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Video Export",
                NotificationManager.IMPORTANCE_DEFAULT
            )
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(progress: Int, title: String): Notification {
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            this, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(title)
            .setContentText(if (progress > 0) "$progress%" else "Starting...")
            .setSmallIcon(R.drawable.ic_save_24)
            .setProgress(100, progress, progress == 0)
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .build()
    }

    private fun updateNotification(progress: Int, title: String) {
        val manager = getSystemService(NotificationManager::class.java)
        manager.notify(NOTIFICATION_ID, buildNotification(progress, title))
    }

    private fun showCompletionNotification(title: String, message: String, videoUri: Uri?) {
        val intent = Intent(Intent.ACTION_VIEW).apply {
            if (videoUri != null) {
                setDataAndType(videoUri, if (message.contains("Audio", true)) "audio/*" else "video/*")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } else {
                setClass(this@ExportService, MainActivity::class.java)
            }
        }

        val pendingIntent = PendingIntent.getActivity(
            this, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(title)
            .setContentText(message)
            .setSmallIcon(R.drawable.ic_check_24)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()

        val manager = getSystemService(NotificationManager::class.java)
        manager.notify(NOTIFICATION_ID + 1, notification)
    }

    private fun broadcastProgress(progress: Int) {
        val intent = Intent(ACTION_EXPORT_PROGRESS).apply {
            putExtra(EXTRA_PROGRESS, progress)
        }
        LocalBroadcastManager.getInstance(this).sendBroadcast(intent)
    }

    private fun broadcastSuccess(savedUri: String, pcResult: String) {
        val intent = Intent(ACTION_EXPORT_SUCCESS).apply {
            putExtra(EXTRA_SAVED_URI, savedUri)
            putExtra("cf_pc_result", pcResult)
        }
        LocalBroadcastManager.getInstance(this).sendBroadcast(intent)
    }

    private fun broadcastFailure(error: String) {
        val intent = Intent(ACTION_EXPORT_FAILURE).apply {
            putExtra(EXTRA_ERROR, error)
        }
        LocalBroadcastManager.getInstance(this).sendBroadcast(intent)
    }

    private fun saveVideoToGallery(videoFile: File, isAudioOnly: Boolean, sourceName: String, folderAtStart: String): Uri? {
        val mimeType = if (isAudioOnly) "audio/mpeg" else "video/mp4"
        val ext = if (isAudioOnly) ".mp3" else ".mp4"
        val stem = sourceName.substringAfterLast('/').substringAfterLast('\\')
            .replace(Regex("""[<>:"/\\|?*\x00-\x1f\x7f]"""), "_")
            .trim(' ', '.')
            .replace(Regex("""\.(mp4|mkv|webm|mov|avi|m4v|ts|mts|m2ts|flv|wmv|3gp|mpeg|mpg|gif|mp3|wav|m4a|aac)$""", RegexOption.IGNORE_CASE), "")
            .trim(' ', '.').ifBlank { "Видео" }
        var safeStem = stem
        while (safeStem.toByteArray(Charsets.UTF_8).size > 180) {
            val count = Character.charCount(safeStem.codePointBefore(safeStem.length))
            safeStem = safeStem.dropLast(count)
        }
        val filename = safeStem.trimEnd(' ', '.') + ext
        
        if (folderAtStart.isNotEmpty()) {
            return try {
                com.tharunbirla.librecuts.StorageFolders.copy(this, folderAtStart, filename, mimeType, videoFile) { }
            } catch (e: Exception) {
                Log.e(TAG, "Selected folder unavailable", e)
                null
            }
        }
        val sharedPreferences = getSharedPreferences("librecuts_prefs", Context.MODE_PRIVATE)
        val prefKey = if (isAudioOnly) "export_audio_directory_uri" else "export_directory_uri"
        val customUriString = sharedPreferences.getString(prefKey, null)
        
        if (customUriString != null) {
            try {
                val treeUri = Uri.parse(customUriString)
                val parentUri = android.provider.DocumentsContract.buildDocumentUriUsingTree(
                    treeUri,
                    android.provider.DocumentsContract.getTreeDocumentId(treeUri)
                )
                val newFileUri = android.provider.DocumentsContract.createDocument(
                    contentResolver,
                    parentUri,
                    mimeType,
                    filename
                )
                if (newFileUri != null) {
                    try {
                        val output = contentResolver.openOutputStream(newFileUri) ?: throw java.io.IOException("Не удалось открыть файл")
                        output.use { dest -> videoFile.inputStream().use { input -> input.copyTo(dest) } }
                        return newFileUri
                    } catch(e:Exception) {
                        try { android.provider.DocumentsContract.deleteDocument(contentResolver,newFileUri) } catch(_:Exception) {}
                        throw e
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error saving to custom directory: ${e.message}, falling back to default", e)
            }
        }

        return try {
            val contentValues = android.content.ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, filename)
                put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
                if (isAudioOnly) {
                    put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_MUSIC + "/LibreCuts")
                } else {
                    put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_MOVIES + if(com.tharunbirla.librecuts.PcStorage.isLocal(this@ExportService)) "/ClipForge" else "/LibreCuts")
                }
            }
            val collectionUri = if (isAudioOnly) MediaStore.Audio.Media.EXTERNAL_CONTENT_URI else MediaStore.Video.Media.EXTERNAL_CONTENT_URI
            val uri = contentResolver.insert(collectionUri, contentValues)
            uri?.let {
                try {
                    val output = contentResolver.openOutputStream(it) ?: throw java.io.IOException("Не удалось открыть файл")
                    output.use { dest -> videoFile.inputStream().use { input -> input.copyTo(dest) } }
                    it
                } catch(e:Exception){
                    try { contentResolver.delete(it,null,null) } catch(_:Exception) {}
                    throw e
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error saving to default gallery: ${e.message}", e)
            null
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        serviceJob.cancel()
        localRendering=false
    }

    override fun onBind(intent: Intent?): IBinder? = null
}

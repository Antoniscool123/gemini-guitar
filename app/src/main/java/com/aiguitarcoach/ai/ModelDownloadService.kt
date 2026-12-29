package com.aiguitarcoach.ai

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.aiguitarcoach.R
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit

data class DownloadState(
    val active: Boolean = false,
    val paused: Boolean = false,
    val url: String = "",
    val fileName: String = "",
    val bytesDownloaded: Long = 0L,
    val totalBytes: Long = -1L,
    val completedPath: String? = null,
    val error: String? = null
)

class ModelDownloadService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var downloadJob: Job? = null
    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> {
                val url = intent.getStringExtra(EXTRA_URL).orEmpty().trim()
                if (url.startsWith("https://") || url.startsWith("http://")) {
                    startDownload(url)
                } else {
                    _downloadState.value = DownloadState(error = "Indtast en gyldig https:// .gguf-URL.")
                    stopSelf()
                }
            }
            ACTION_PAUSE -> {
                downloadJob?.cancel()
                _downloadState.value = _downloadState.value.copy(active = false, paused = true)
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
            ACTION_CANCEL -> {
                downloadJob?.cancel()
                val fileName = _downloadState.value.fileName
                if (fileName.isNotBlank()) {
                    File(File(filesDir, "models"), "$fileName.part").delete()
                }
                _downloadState.value = DownloadState()
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
        }
        return START_NOT_STICKY
    }

    private fun startDownload(url: String) {
        downloadJob?.cancel()
        val rawName = url.substringBefore("?").substringAfterLast("/").ifBlank { "downloaded_model.gguf" }
        val safeName = if (rawName.lowercase().endsWith(".gguf")) {
            rawName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
        } else {
            "${rawName.replace(Regex("[^a-zA-Z0-9._-]"), "_")}.gguf"
        }

        val notification = buildNotification(0, -1L)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIF_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            startForeground(NOTIF_ID, notification)
        }

        downloadJob = scope.launch {
            val modelsDir = File(filesDir, "models").apply { mkdirs() }
            val partFile = File(modelsDir, "$safeName.part")
            val finalFile = File(modelsDir, safeName)
            var existing = if (partFile.exists()) partFile.length() else 0L

            _downloadState.value = DownloadState(
                active = true,
                url = url,
                fileName = safeName,
                bytesDownloaded = existing,
                totalBytes = -1L
            )

            try {
                val reqBuilder = Request.Builder().url(url)
                if (existing > 0L) {
                    reqBuilder.addHeader("Range", "bytes=$existing-")
                }
                client.newCall(reqBuilder.build()).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        throw IllegalStateException("Download fejlede (HTTP ${resp.code}).")
                    }
                    val body = resp.body ?: throw IllegalStateException("Tomt svar fra serveren.")
                    val isPartial = resp.code == 206
                    if (!isPartial) {
                        existing = 0L
                    }
                    val contentLen = body.contentLength()
                    val total = if (contentLen > 0L) existing + contentLen else -1L
                    var lastNotifyMs = 0L
                    var downloaded = existing

                    FileOutputStream(partFile, isPartial).use { out ->
                        body.byteStream().use { input ->
                            val buf = ByteArray(1024 * 128)
                            while (true) {
                                val read = input.read(buf)
                                if (read <= 0) break
                                out.write(buf, 0, read)
                                downloaded += read
                                _downloadState.value = DownloadState(
                                    active = true,
                                    url = url,
                                    fileName = safeName,
                                    bytesDownloaded = downloaded,
                                    totalBytes = total
                                )
                                val now = System.currentTimeMillis()
                                if (now - lastNotifyMs > 500L) {
                                    lastNotifyMs = now
                                    notifyProgress(downloaded, total)
                                }
                            }
                            out.flush()
                        }
                    }

                    val manager = ModelManager(applicationContext)
                    if (!manager.validateGgufHeader(partFile)) {
                        partFile.delete()
                        throw IllegalStateException("Den hentede fil er ikke en gyldig .gguf-model.")
                    }
                    if (finalFile.exists()) finalFile.delete()
                    if (!partFile.renameTo(finalFile)) {
                        partFile.copyTo(finalFile, overwrite = true)
                        partFile.delete()
                    }
                    _downloadState.value = DownloadState(
                        active = false,
                        url = url,
                        fileName = safeName,
                        bytesDownloaded = finalFile.length(),
                        totalBytes = finalFile.length(),
                        completedPath = finalFile.absolutePath
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _downloadState.value = _downloadState.value.copy(
                    active = false,
                    error = e.message ?: "Ukendt download-fejl."
                )
            } finally {
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.download_channel_name),
                NotificationManager.IMPORTANCE_LOW
            )
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.createNotificationChannel(channel)
        }
    }

    private fun notifyProgress(downloaded: Long, total: Long) {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(NOTIF_ID, buildNotification(downloaded, total))
    }

    private fun buildNotification(downloaded: Long, total: Long) =
        NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle(getString(R.string.download_notif_title))
            .setContentText(
                if (total > 0L) {
                    "${downloaded / (1024 * 1024)} / ${total / (1024 * 1024)} MB"
                } else {
                    "${downloaded / (1024 * 1024)} MB"
                }
            )
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setProgress(
                100,
                if (total > 0L) ((downloaded * 100L) / total).toInt().coerceIn(0, 100) else 0,
                total <= 0L
            )
            .addAction(
                0,
                getString(R.string.download_notif_cancel),
                PendingIntent.getService(
                    this,
                    1,
                    Intent(this, ModelDownloadService::class.java).setAction(ACTION_CANCEL),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
            )
            .build()

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL_ID = "model_download_channel"
        private const val NOTIF_ID = 4201
        const val ACTION_START = "com.aiguitarcoach.action.START_DOWNLOAD"
        const val ACTION_PAUSE = "com.aiguitarcoach.action.PAUSE_DOWNLOAD"
        const val ACTION_CANCEL = "com.aiguitarcoach.action.CANCEL_DOWNLOAD"
        const val EXTRA_URL = "extra_url"

        private val _downloadState = MutableStateFlow(DownloadState())
        val downloadState: StateFlow<DownloadState> = _downloadState.asStateFlow()

        fun clearCompletedOrError() {
            val s = _downloadState.value
            if (!s.active) {
                _downloadState.value = DownloadState()
            }
        }
    }
}

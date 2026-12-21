package com.viptube.app.download

import android.content.ContentValues
import android.content.Context
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.provider.MediaStore
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.ForegroundInfo
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.viptube.app.VipTubeApp
import com.viptube.app.core.database.DownloadRecordEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream

class DownloadWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val videoId = inputData.getString(KEY_VIDEO_ID) ?: return@withContext Result.failure()
        val title = inputData.getString(KEY_TITLE) ?: "VipTube Media"
        val channelName = inputData.getString(KEY_CHANNEL) ?: ""
        val url = inputData.getString(KEY_URL) ?: return@withContext Result.failure()
        val isAudio = inputData.getBoolean(KEY_IS_AUDIO, false)
        val ext = if (isAudio) "m4a" else "mp4"
        val mime = if (isAudio) "audio/mp4" else "video/mp4"
        val formatLabel = if (isAudio) "M4A Audio" else "MP4 Video"

        val container = (applicationContext as VipTubeApp).container
        val dao = container.dao

        val safeName = title.replace(Regex("[^A-Za-z0-9 _-]"), "").take(60).ifBlank { videoId }
        val fileName = "${safeName}_${videoId}.$ext"

        // Cek ruang penyimpanan minimal 25 MB
        val stat = StatFs(Environment.getDataDirectory().path)
        if (stat.availableBytes < 25L * 1024L * 1024L) {
            dao.upsertDownload(
                DownloadRecordEntity(videoId, title, channelName, formatLabel, "", "FAILED", 0)
            )
            return@withContext Result.failure()
        }

        val notifId = videoId.hashCode()
        setForeground(createForegroundInfo(notifId, title, 0))

        dao.upsertDownload(
            DownloadRecordEntity(videoId, title, channelName, formatLabel, "", "DOWNLOADING", 0)
        )

        val request = Request.Builder().url(url).build()
        val savedUri = try {
            container.okHttpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) throw IllegalStateException("HTTP ${response.code}")
                val body = response.body ?: throw IllegalStateException("Body kosong")
                val total = body.contentLength()
                var downloaded = 0L
                var lastPct = -1

                val uriString = writeStreamToStorage(
                    fileName = fileName,
                    mimeType = mime,
                    isAudio = isAudio
                ) { out ->
                    body.byteStream().use { input ->
                        val buffer = ByteArray(16 * 1024)
                        while (true) {
                            val read = input.read(buffer)
                            if (read == -1) break
                            out.write(buffer, 0, read)
                            downloaded += read
                            if (total > 0) {
                                val pct = ((downloaded * 100L) / total).toInt().coerceIn(0, 100)
                                if (pct != lastPct && pct % 5 == 0) {
                                    lastPct = pct
                                    setForegroundAsync(createForegroundInfo(notifId, title, pct))
                                }
                            }
                        }
                    }
                }
                uriString
            }
        } catch (t: Throwable) {
            dao.upsertDownload(
                DownloadRecordEntity(videoId, title, channelName, formatLabel, "", "FAILED", 0)
            )
            return@withContext Result.failure()
        }

        dao.upsertDownload(
            DownloadRecordEntity(videoId, title, channelName, formatLabel, savedUri, "COMPLETED", 100)
        )
        Result.success()
    }

    private fun writeStreamToStorage(
        fileName: String,
        mimeType: String,
        isAudio: Boolean,
        writer: (java.io.OutputStream) -> Unit
    ): String {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = applicationContext.contentResolver
            val collection = if (isAudio) {
                MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            } else {
                MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            }
            val relPath = if (isAudio) {
                "${Environment.DIRECTORY_MUSIC}/VipTube"
            } else {
                "${Environment.DIRECTORY_MOVIES}/VipTube"
            }
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
                put(MediaStore.MediaColumns.RELATIVE_PATH, relPath)
            }
            val uri = resolver.insert(collection, values)
                ?: throw IllegalStateException("Gagal membuat entri MediaStore.")
            resolver.openOutputStream(uri)?.use { out -> writer(out) }
                ?: throw IllegalStateException("Gagal membuka stream tulis.")
            uri.toString()
        } else {
            val dirType = if (isAudio) Environment.DIRECTORY_MUSIC else Environment.DIRECTORY_MOVIES
            val dir = File(Environment.getExternalStoragePublicDirectory(dirType), "VipTube")
            if (!dir.exists()) dir.mkdirs()
            val file = File(dir, fileName)
            FileOutputStream(file).use { out -> writer(out) }
            file.toURI().toString()
        }
    }

    private fun createForegroundInfo(notifId: Int, title: String, progress: Int): ForegroundInfo {
        val notification = NotificationCompat.Builder(applicationContext, VipTubeApp.CHANNEL_DOWNLOADS)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle("Mengunduh: $title")
            .setContentText("$progress%")
            .setProgress(100, progress, progress == 0)
            .setOngoing(true)
            .build()

        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ForegroundInfo(notifId, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            ForegroundInfo(notifId, notification)
        }
    }

    companion object {
        const val KEY_VIDEO_ID = "video_id"
        const val KEY_TITLE = "title"
        const val KEY_CHANNEL = "channel"
        const val KEY_URL = "url"
        const val KEY_IS_AUDIO = "is_audio"

        fun enqueue(
            context: Context,
            videoId: String,
            title: String,
            channelName: String,
            url: String,
            isAudio: Boolean
        ) {
            val data = Data.Builder()
                .putString(KEY_VIDEO_ID, videoId)
                .putString(KEY_TITLE, title)
                .putString(KEY_CHANNEL, channelName)
                .putString(KEY_URL, url)
                .putBoolean(KEY_IS_AUDIO, isAudio)
                .build()

            val request = OneTimeWorkRequestBuilder<DownloadWorker>()
                .setInputData(data)
                .build()

            WorkManager.getInstance(context).enqueueUniqueWork(
                "download_${videoId}_${if (isAudio) "audio" else "video"}",
                ExistingWorkPolicy.REPLACE,
                request
            )
        }
    }
}

package com.viptube.app

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build

class VipTubeApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        createNotificationChannels()
        container = AppContainer(this)
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(NotificationManager::class.java) ?: return
            val downloadChannel = NotificationChannel(
                CHANNEL_DOWNLOADS,
                "Unduhan Media",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Progres unduhan MP4 & M4A"
            }
            manager.createNotificationChannel(downloadChannel)
        }
    }

    companion object {
        const val CHANNEL_DOWNLOADS = "viptube_downloads"
    }
}

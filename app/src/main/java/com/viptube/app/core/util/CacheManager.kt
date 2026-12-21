package com.viptube.app.core.util

import android.content.Context
import coil.imageLoader
import java.io.File

class CacheManager(private val context: Context) {

    fun getTotalCacheSizeBytes(): Long {
        return folderSize(context.cacheDir) + folderSize(context.externalCacheDir)
    }

    fun clearCache(): Long {
        runCatching {
            context.imageLoader.memoryCache?.clear()
            context.imageLoader.diskCache?.clear()
        }
        deleteChildren(context.cacheDir)
        context.externalCacheDir?.let { deleteChildren(it) }
        return getTotalCacheSizeBytes()
    }

    fun autoClearIfNeeded(prefs: AppPreferences) {
        if (!prefs.autoClearCache) return
        val limitBytes = prefs.autoClearThresholdMb.toLong() * 1024L * 1024L
        if (getTotalCacheSizeBytes() > limitBytes) {
            clearCache()
        }
    }

    private fun folderSize(dir: File?): Long {
        if (dir == null || !dir.exists()) return 0L
        var size = 0L
        dir.listFiles()?.forEach { file ->
            size += if (file.isDirectory) folderSize(file) else file.length()
        }
        return size
    }

    private fun deleteChildren(dir: File?) {
        if (dir == null || !dir.exists()) return
        dir.listFiles()?.forEach { file ->
            runCatching { file.deleteRecursively() }
        }
    }
}

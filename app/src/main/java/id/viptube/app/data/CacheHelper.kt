package id.viptube.app.data

import android.content.Context
import coil.imageLoader
import java.io.File

object CacheHelper {
    fun getCacheSizeBytes(context: Context): Long {
        var total = 0L
        context.cacheDir?.let { total += dirSize(it) }
        context.externalCacheDir?.let { total += dirSize(it) }
        return total
    }

    fun formatSize(bytes: Long): String {
        val kb = bytes / 1024.0
        val mb = kb / 1024.0
        return when {
            mb >= 1.0 -> String.format("%.1f MB", mb)
            kb >= 1.0 -> String.format("%.0f KB", kb)
            else -> "0 KB"
        }
    }

    fun clearAppCache(context: Context): Long {
        val before = getCacheSizeBytes(context)
        try {
            context.imageLoader.memoryCache?.clear()
        } catch (_: Exception) {}
        try {
            context.cacheDir?.let { deleteChildren(it) }
            context.externalCacheDir?.let { deleteChildren(it) }
        } catch (_: Exception) {}
        val after = getCacheSizeBytes(context)
        return (before - after).coerceAtLeast(0L)
    }

    private fun dirSize(dir: File): Long {
        if (!dir.exists()) return 0L
        var size = 0L
        dir.listFiles()?.forEach { file ->
            size += if (file.isDirectory) dirSize(file) else file.length()
        }
        return size
    }

    private fun deleteChildren(dir: File) {
        dir.listFiles()?.forEach { file ->
            try {
                if (file.isDirectory) {
                    file.deleteRecursively()
                } else {
                    file.delete()
                }
            } catch (_: Exception) {}
        }
    }
}

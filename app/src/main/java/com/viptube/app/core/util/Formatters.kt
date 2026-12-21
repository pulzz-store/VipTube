package com.viptube.app.core.util

import java.util.Locale
import kotlin.math.abs

object Formatters {
    fun formatDuration(ms: Long): String {
        val totalSec = (ms / 1000L).coerceAtLeast(0L)
        val hours = totalSec / 3600L
        val minutes = (totalSec % 3600L) / 60L
        val seconds = totalSec % 60L
        return if (hours > 0) {
            String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%02d:%02d", minutes, seconds)
        }
    }

    fun formatDurationSeconds(sec: Long): String = formatDuration(sec * 1000L)

    fun formatCount(count: Long): String {
        val n = abs(count)
        return when {
            n >= 1_000_000_000L -> String.format(Locale.US, "%.1f M", count / 1_000_000_000.0)
            n >= 1_000_000L -> String.format(Locale.US, "%.1f jt", count / 1_000_000.0)
            n >= 1_000L -> String.format(Locale.US, "%.1f rb", count / 1_000.0)
            else -> count.toString()
        }
    }

    fun formatBytes(bytes: Long): String {
        if (bytes < 1024L) return "$bytes B"
        val kb = bytes / 1024.0
        if (kb < 1024.0) return String.format(Locale.US, "%.1f KB", kb)
        val mb = kb / 1024.0
        if (mb < 1024.0) return String.format(Locale.US, "%.1f MB", mb)
        return String.format(Locale.US, "%.2f GB", mb / 1024.0)
    }

    fun extractVideoId(url: String?): String? {
        if (url.isNullOrBlank()) return null
        val trimmed = url.trim()
        val regexes = listOf(
            Regex("(?:v=|/v/|youtu\\.be/|/shorts/|/embed/)([A-Za-z0-9_-]{11})"),
            Regex("^([A-Za-z0-9_-]{11})$")
        )
        for (regex in regexes) {
            val match = regex.find(trimmed)
            if (match != null) return match.groupValues[1]
        }
        return null
    }

    fun canonicalWatchUrl(videoId: String): String =
        "https://www.youtube.com/watch?v=$videoId"
}

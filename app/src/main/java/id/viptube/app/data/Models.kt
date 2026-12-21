package id.viptube.app.data

import kotlinx.serialization.Serializable

@Serializable
data class VideoItem(
    val id: String,
    val url: String,
    val title: String,
    val uploaderName: String,
    val uploaderUrl: String = "",
    val uploaderAvatar: String = "",
    val thumbnailUrl: String,
    val durationSec: Long = 0L,
    val viewCount: Long = -1L,
    val uploadDate: String = "",
    val isShort: Boolean = false
)

data class StreamOption(
    val label: String,
    val url: String,
    val height: Int,
    val isAudioOnly: Boolean = false,
    val isVideoOnly: Boolean = false
)

data class CommentItem(
    val author: String,
    val avatarUrl: String,
    val text: String,
    val likes: Int,
    val publishedTime: String
)

data class VideoDetail(
    val video: VideoItem,
    val description: String,
    val likeCount: Long,
    val dislikeCount: Long?,
    val streams: List<StreamOption>,
    val audioStreamUrl: String?,
    val relatedVideos: List<VideoItem>,
    val comments: List<CommentItem>,
    val sponsorSegments: List<SponsorSegment>
)

@Serializable
data class SponsorSegment(
    val startSec: Double,
    val endSec: Double,
    val category: String
)

@Serializable
data class ChannelSub(
    val name: String,
    val url: String,
    val avatarUrl: String = ""
)

@Serializable
data class AppSettings(
    val sponsorBlockEnabled: Boolean = true,
    val returnDislikeEnabled: Boolean = true,
    val backgroundPlayEnabled: Boolean = true,
    val musicModeDefault: Boolean = false
)

@Serializable
data class LocalDataState(
    val history: List<VideoItem> = emptyList(),
    val watchLater: List<VideoItem> = emptyList(),
    val subscriptions: List<ChannelSub> = emptyList(),
    val settings: AppSettings = AppSettings()
)

fun formatViews(views: Long): String {
    if (views < 0) return ""
    return when {
        views >= 1_000_000 -> String.format("%.1f jt x ditonton", views / 1_000_000.0)
        views >= 1_000 -> String.format("%.0f rb x ditonton", views / 1_000.0)
        else -> "$views x ditonton"
    }.replace(".0 ", " ")
}

fun formatCompactCount(count: Long): String {
    if (count < 0) return "-"
    return when {
        count >= 1_000_000 -> String.format("%.1f jt", count / 1_000_000.0)
        count >= 1_000 -> String.format("%.1f rb", count / 1_000.0)
        else -> count.toString()
    }.replace(".0 ", " ")
}

fun formatDuration(seconds: Long): String {
    if (seconds <= 0) return "LIVE"
    val h = seconds / 3600
    val m = (seconds % 3600) / 60
    val s = seconds % 60
    return if (h > 0) String.format("%d:%02d:%02d", h, m, s)
    else String.format("%d:%02d", m, s)
}

fun extractYouTubeId(url: String): String {
    val regex = Regex("(?:v=|youtu\\.be/|shorts/)([A-Za-z0-9_-]{11})")
    return regex.find(url)?.groupValues?.get(1) ?: url.hashCode().toString()
}

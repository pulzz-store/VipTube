package id.viptube.app.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.stream.StreamInfoItem

object YouTubeRepository {
    private val service get() = ServiceList.YouTube

    suspend fun fetchFeed(category: String): Result<List<VideoItem>> = withContext(Dispatchers.IO) {
        runCatching {
            val query = when (category) {
                "Semua" -> "trending indonesia terbaru"
                "Musik" -> "musik indonesia viral terbaru"
                "Game" -> "gaming indonesia terbaru"
                "Berita" -> "berita indonesia hari ini"
                "Podcast" -> "podcast indonesia populer"
                "Live" -> "live streaming indonesia"
                else -> "trending indonesia"
            }
            if (category == "Semua") {
                try {
                    val kiosk = service.kioskList.defaultKioskExtractor
                    kiosk.fetchPage()
                    val items = kiosk.initialPage.items
                        .filterIsInstance<StreamInfoItem>()
                        .map { it.toVideoItem() }
                    if (items.isNotEmpty()) return@runCatching items
                } catch (_: Exception) {
                    // fallback to search query below
                }
            }
            searchInternal(query)
        }
    }

    suspend fun fetchShorts(): Result<List<VideoItem>> = withContext(Dispatchers.IO) {
        runCatching {
            searchInternal("#shorts indonesia viral").map { it.copy(isShort = true) }
        }
    }

    suspend fun search(query: String): Result<List<VideoItem>> = withContext(Dispatchers.IO) {
        runCatching { searchInternal(query) }
    }

    suspend fun searchSuggestions(query: String): List<String> = withContext(Dispatchers.IO) {
        if (query.isBlank()) return@withContext emptyList()
        try {
            service.suggestionExtractor.suggestionList(query)
        } catch (_: Exception) {
            emptyList()
        }
    }

    suspend fun fetchSubscriptionFeed(channels: List<ChannelSub>): Result<List<VideoItem>> = withContext(Dispatchers.IO) {
        runCatching {
            val list = mutableListOf<VideoItem>()
            for (ch in channels.take(6)) {
                try {
                    val extractor = service.getChannelExtractor(ch.url)
                    extractor.fetchPage()
                    val tab = extractor.tabs.firstOrNull() ?: continue
                    val tabExtractor = service.getChannelTabExtractor(tab)
                    tabExtractor.fetchPage()
                    val videos = tabExtractor.initialPage.items
                        .filterIsInstance<StreamInfoItem>()
                        .take(5)
                        .map { it.toVideoItem() }
                    list.addAll(videos)
                } catch (_: Exception) {
                    // skip individual channel error
                }
            }
            list
        }
    }

    suspend fun fetchVideoDetail(
        url: String,
        sponsorBlockEnabled: Boolean,
        returnDislikeEnabled: Boolean
    ): Result<VideoDetail> = coroutineScope {
        runCatching {
            val extractor = withContext(Dispatchers.IO) {
                service.getStreamExtractor(url).also { it.fetchPage() }
            }
            val videoId = extractYouTubeId(url)

            val sponsorDeferred = async {
                if (sponsorBlockEnabled) ExternalApis.fetchSponsorSegments(videoId) else emptyList()
            }
            val dislikeDeferred = async {
                if (returnDislikeEnabled) ExternalApis.fetchDislikeCount(videoId) else null
            }

            val progressiveStreams = extractor.videoStreams
                .filter { !it.content.isNullOrBlank() }
                .sortedByDescending { it.height }
                .map {
                    StreamOption(
                        label = "${it.resolution ?: "${it.height}p"} (MP4)",
                        url = it.content,
                        height = it.height
                    )
                }

            val bestAudio = extractor.audioStreams
                .filter { !it.content.isNullOrBlank() }
                .maxByOrNull { it.averageBitrate }

            val audioOptions = if (bestAudio != null) {
                listOf(
                    StreamOption(
                        label = "Audio Saja (${bestAudio.averageBitrate} kbps)",
                        url = bestAudio.content,
                        height = 0,
                        isAudioOnly = true
                    )
                )
            } else emptyList()

            val related = extractor.relatedItems?.items
                ?.filterIsInstance<StreamInfoItem>()
                ?.map { it.toVideoItem() }
                ?: emptyList()

            val comments = withContext(Dispatchers.IO) {
                try {
                    val ce = service.getCommentsExtractor(url)
                    ce.fetchPage()
                    ce.initialPage.items.take(20).map {
                        CommentItem(
                            author = it.uploaderName ?: "Anonim",
                            avatarUrl = it.uploaderAvatars.lastOrNull()?.url ?: "",
                            text = it.commentText?.content ?: "",
                            likes = it.likeCount,
                            publishedTime = it.textualUploadDate ?: ""
                        )
                    }
                } catch (_: Exception) {
                    emptyList()
                }
            }

            val video = VideoItem(
                id = videoId,
                url = url,
                title = extractor.name ?: "Video",
                uploaderName = extractor.uploaderName ?: "Channel",
                uploaderUrl = extractor.uploaderUrl ?: "",
                uploaderAvatar = extractor.uploaderAvatars.lastOrNull()?.url ?: "",
                thumbnailUrl = extractor.thumbnails.lastOrNull()?.url ?: "",
                durationSec = extractor.length,
                viewCount = extractor.viewCount,
                uploadDate = extractor.textualUploadDate ?: ""
            )

            VideoDetail(
                video = video,
                description = extractor.description?.content ?: "",
                likeCount = extractor.likeCount,
                dislikeCount = dislikeDeferred.await(),
                streams = (progressiveStreams + audioOptions).distinctBy { it.label },
                audioStreamUrl = bestAudio?.content,
                relatedVideos = related,
                comments = comments,
                sponsorSegments = sponsorDeferred.await()
            )
        }
    }

    private fun searchInternal(query: String): List<VideoItem> {
        val extractor = service.getSearchExtractor(query)
        extractor.fetchPage()
        return extractor.initialPage.items
            .filterIsInstance<StreamInfoItem>()
            .map { it.toVideoItem() }
    }

    private fun StreamInfoItem.toVideoItem(): VideoItem {
        val thumb = thumbnails.maxByOrNull { it.width }?.url ?: ""
        val avatar = uploaderAvatars.maxByOrNull { it.width }?.url ?: ""
        return VideoItem(
            id = extractYouTubeId(url),
            url = url,
            title = name ?: "",
            uploaderName = uploaderName ?: "",
            uploaderUrl = uploaderUrl ?: "",
            uploaderAvatar = avatar,
            thumbnailUrl = thumb,
            durationSec = duration,
            viewCount = viewCount,
            uploadDate = textualUploadDate ?: ""
        )
    }
}

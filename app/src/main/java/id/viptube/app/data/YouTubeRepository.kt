package id.viptube.app.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.channel.ChannelInfoItem
import org.schabi.newpipe.extractor.playlist.PlaylistInfoItem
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
                } catch (_: Exception) {}
            }
            searchInternal(query, "Semua")
        }
    }

    suspend fun fetchShorts(): Result<List<VideoItem>> = withContext(Dispatchers.IO) {
        runCatching {
            searchInternal("#shorts indonesia viral", "Video").map { it.copy(isShort = true) }
        }
    }

    suspend fun search(query: String, filter: String = "Semua"): Result<List<VideoItem>> = withContext(Dispatchers.IO) {
        runCatching { searchInternal(query, filter) }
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
                } catch (_: Exception) {}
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

            // Pick best M4A/MP4 audio for MergingMediaSource & Music Mode
            val bestAudio = extractor.audioStreams
                .filter { !it.content.isNullOrBlank() }
                .sortedWith(
                    compareByDescending<org.schabi.newpipe.extractor.stream.AudioStream> {
                        it.format?.mimeType?.contains("mp4", ignoreCase = true) == true ||
                            it.codec.orEmpty().contains("mp4a", ignoreCase = true)
                    }.thenByDescending { it.averageBitrate }
                )
                .firstOrNull()

            // 1. Progressive streams (video + audio built-in, most compatible!)
            val progressiveStreams = extractor.videoStreams
                .filter { !it.content.isNullOrBlank() }
                .map { vs ->
                    val mime = vs.format?.mimeType.orEmpty()
                    val h264 = mime.contains("mp4", ignoreCase = true) || vs.codec.orEmpty().contains("avc", ignoreCase = true)
                    StreamOption(
                        label = "${vs.resolution ?: "${vs.height}p"} ${if (h264) "MP4" else "Stream"}",
                        url = vs.content,
                        height = vs.height,
                        isAudioOnly = false,
                        isVideoOnly = false,
                        audioUrl = null,
                        isH264 = h264
                    )
                }

            // 2. Adaptive videoOnly streams paired with bestAudio via MergingMediaSource!
            val mergedStreams = if (bestAudio != null) {
                extractor.videoOnlyStreams
                    .filter { !it.content.isNullOrBlank() && it.height in 144..1080 }
                    .map { vs ->
                        val mime = vs.format?.mimeType.orEmpty()
                        val codec = vs.codec.orEmpty()
                        val h264 = mime.contains("mp4", ignoreCase = true) || codec.contains("avc", ignoreCase = true)
                        StreamOption(
                            label = "${vs.resolution ?: "${vs.height}p"} HD ${if (h264) "H.264" else "WebM"}",
                            url = vs.content,
                            height = vs.height,
                            isAudioOnly = false,
                            isVideoOnly = true,
                            audioUrl = bestAudio.content,
                            isH264 = h264
                        )
                    }
                    .sortedWith(
                        compareByDescending<StreamOption> { it.isH264 }
                            .thenByDescending { it.height }
                    )
                    .distinctBy { it.height }
            } else emptyList()

            val audioOptions = if (bestAudio != null) {
                listOf(
                    StreamOption(
                        label = "Audio Saja (${bestAudio.averageBitrate} kbps)",
                        url = bestAudio.content,
                        height = 0,
                        isAudioOnly = true,
                        isVideoOnly = false,
                        isH264 = true
                    )
                )
            } else emptyList()

            val allVideoStreams = (progressiveStreams + mergedStreams)
                .sortedWith(
                    compareByDescending<StreamOption> { it.isH264 }
                        .thenByDescending { !it.isVideoOnly }
                        .thenByDescending { it.height }
                )

            val subtitles = try {
                extractor.subtitlesDefault.mapNotNull { sub ->
                    val u = sub.content
                    if (u.isNullOrBlank()) null
                    else SubtitleOption(
                        label = "${sub.displayLanguageName}${if (sub.isAutoGenerated) " (Auto)" else ""}",
                        languageCode = sub.languageTag ?: "id",
                        url = u,
                        isAutoGenerated = sub.isAutoGenerated
                    )
                }.distinctBy { it.label }
            } catch (_: Exception) {
                emptyList()
            }

            val related = extractor.relatedItems?.items
                ?.filterIsInstance<StreamInfoItem>()
                ?.map { it.toVideoItem() }
                ?: emptyList()

            val comments = withContext(Dispatchers.IO) {
                try {
                    val ce = service.getCommentsExtractor(url)
                    ce.fetchPage()
                    ce.initialPage.items.take(15).map {
                        CommentItem(
                            author = it.uploaderName ?: "Anonim",
                            avatarUrl = normalizeImageUrl(it.uploaderAvatars.lastOrNull()?.url),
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
                uploaderAvatar = normalizeImageUrl(extractor.uploaderAvatars.lastOrNull()?.url),
                thumbnailUrl = fallbackThumbnail(videoId).ifEmpty {
                    normalizeImageUrl(extractor.thumbnails.lastOrNull()?.url, videoId)
                },
                durationSec = extractor.length,
                viewCount = extractor.viewCount,
                uploadDate = formatUploadDate(extractor.textualUploadDate ?: "")
            )

            VideoDetail(
                video = video,
                description = extractor.description?.content ?: "",
                likeCount = extractor.likeCount,
                dislikeCount = dislikeDeferred.await(),
                streams = (allVideoStreams + audioOptions).distinctBy { it.label },
                subtitles = subtitles,
                audioStreamUrl = bestAudio?.content,
                relatedVideos = related,
                comments = comments,
                sponsorSegments = sponsorDeferred.await()
            )
        }
    }

    private fun searchInternal(query: String, filter: String): List<VideoItem> {
        val contentFilters = when (filter) {
            "Video" -> listOf("videos")
            "Channel" -> listOf("channels")
            "Playlist" -> listOf("playlists")
            else -> emptyList()
        }
        val extractor = service.getSearchExtractor(query, contentFilters, "")
        extractor.fetchPage()
        return extractor.initialPage.items.mapNotNull { item ->
            when (item) {
                is StreamInfoItem -> item.toVideoItem()
                is PlaylistInfoItem -> VideoItem(
                    id = item.url.hashCode().toString(),
                    url = item.url,
                    title = "[Playlist] ${item.name}",
                    uploaderName = item.uploaderName ?: "",
                    thumbnailUrl = normalizeImageUrl(item.thumbnails.firstOrNull()?.url),
                    durationSec = 0L,
                    viewCount = item.streamCount
                )
                is ChannelInfoItem -> VideoItem(
                    id = item.url.hashCode().toString(),
                    url = item.url,
                    title = "[Channel] ${item.name}",
                    uploaderName = "${item.subscriberCount} subscriber",
                    uploaderUrl = item.url,
                    uploaderAvatar = normalizeImageUrl(item.thumbnails.firstOrNull()?.url),
                    thumbnailUrl = normalizeImageUrl(item.thumbnails.firstOrNull()?.url),
                    durationSec = 0L,
                    viewCount = -1L
                )
                else -> null
            }
        }
    }

    private fun StreamInfoItem.toVideoItem(): VideoItem {
        val vid = extractYouTubeId(url)
        val thumb = fallbackThumbnail(vid).ifEmpty {
            val pick = thumbnails.firstOrNull { it.width in 320..640 } ?: thumbnails.firstOrNull()
            normalizeImageUrl(pick?.url, vid)
        }
        val avatar = normalizeImageUrl(uploaderAvatars.firstOrNull()?.url)
        return VideoItem(
            id = vid,
            url = url,
            title = name ?: "",
            uploaderName = uploaderName ?: "",
            uploaderUrl = uploaderUrl ?: "",
            uploaderAvatar = avatar,
            thumbnailUrl = thumb,
            durationSec = duration,
            viewCount = viewCount,
            uploadDate = formatUploadDate(textualUploadDate ?: "")
        )
    }
}

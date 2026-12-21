package com.viptube.app.core.extractor

import com.viptube.app.core.util.Formatters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.channel.ChannelInfoItem
import org.schabi.newpipe.extractor.playlist.PlaylistInfoItem
import org.schabi.newpipe.extractor.services.youtube.linkHandler.YoutubeSearchQueryHandlerFactory
import org.schabi.newpipe.extractor.stream.StreamInfo
import org.schabi.newpipe.extractor.stream.StreamInfoItem

interface StreamExtractorRepository {
    suspend fun getTrendingFeed(): Result<List<VideoItem>>
    suspend fun getShortsFeed(): Result<List<VideoItem>>
    suspend fun getSearchSuggestions(query: String): Result<List<String>>
    suspend fun search(query: String, filter: SearchFilter): Result<List<SearchResultItem>>
    suspend fun getVideoDetails(videoIdOrUrl: String): Result<VideoDetails>
}

class NewPipeExtractorRepository : StreamExtractorRepository {

    private val youtube = ServiceList.YouTube

    override suspend fun getTrendingFeed(): Result<List<VideoItem>> = withContext(Dispatchers.IO) {
        runCatching {
            val kiosk = youtube.kioskList.defaultKioskExtractor
            kiosk.fetchPage()
            kiosk.initialPage.items
                .filterIsInstance<StreamInfoItem>()
                .mapNotNull { it.toVideoItemOrNull() }
        }
    }

    override suspend fun getShortsFeed(): Result<List<VideoItem>> = withContext(Dispatchers.IO) {
        runCatching {
            val extractor = youtube.getSearchExtractor("#shorts indonesia")
            extractor.fetchPage()
            extractor.initialPage.items
                .filterIsInstance<StreamInfoItem>()
                .filter { it.duration in 1..90 || it.url.contains("/shorts/") }
                .mapNotNull { it.toVideoItemOrNull(forceShort = true) }
        }
    }

    override suspend fun getSearchSuggestions(query: String): Result<List<String>> =
        withContext(Dispatchers.IO) {
            runCatching {
                if (query.isBlank()) return@runCatching emptyList()
                youtube.suggestionExtractor.suggestionList(query)
            }
        }

    override suspend fun search(
        query: String,
        filter: SearchFilter
    ): Result<List<SearchResultItem>> = withContext(Dispatchers.IO) {
        runCatching {
            val contentFilters: List<String> = when (filter) {
                SearchFilter.ALL -> emptyList()
                SearchFilter.VIDEO -> listOf(YoutubeSearchQueryHandlerFactory.VIDEOS)
                SearchFilter.CHANNEL -> listOf(YoutubeSearchQueryHandlerFactory.CHANNELS)
                SearchFilter.PLAYLIST -> listOf(YoutubeSearchQueryHandlerFactory.PLAYLISTS)
            }
            val extractor = if (contentFilters.isEmpty()) {
                youtube.getSearchExtractor(query)
            } else {
                youtube.getSearchExtractor(query, contentFilters, "")
            }
            extractor.fetchPage()
            extractor.initialPage.items.mapNotNull { item ->
                when (item) {
                    is StreamInfoItem -> {
                        val id = Formatters.extractVideoId(item.url) ?: return@mapNotNull null
                        val thumb = item.thumbnails.maxByOrNull { it.width }?.url ?: ""
                        SearchResultItem(
                            type = SearchFilter.VIDEO,
                            id = id,
                            title = item.name,
                            subtitle = "${item.uploaderName ?: "Channel"} • ${Formatters.formatCount(item.viewCount)} tayangan",
                            url = item.url,
                            thumbnailUrl = thumb,
                            durationSec = item.duration.coerceAtLeast(0L)
                        )
                    }
                    is ChannelInfoItem -> {
                        val thumb = item.thumbnails.maxByOrNull { it.width }?.url ?: ""
                        SearchResultItem(
                            type = SearchFilter.CHANNEL,
                            id = item.url,
                            title = item.name,
                            subtitle = if (item.subscriberCount > 0) "${Formatters.formatCount(item.subscriberCount)} subscriber" else "Channel",
                            url = item.url,
                            thumbnailUrl = thumb
                        )
                    }
                    is PlaylistInfoItem -> {
                        val thumb = item.thumbnails.maxByOrNull { it.width }?.url ?: ""
                        SearchResultItem(
                            type = SearchFilter.PLAYLIST,
                            id = item.url,
                            title = item.name,
                            subtitle = "${item.uploaderName ?: "Playlist"} • ${item.streamCount} video",
                            url = item.url,
                            thumbnailUrl = thumb
                        )
                    }
                    else -> null
                }
            }
        }
    }

    override suspend fun getVideoDetails(videoIdOrUrl: String): Result<VideoDetails> =
        withContext(Dispatchers.IO) {
            val watchUrl = if (videoIdOrUrl.startsWith("http")) {
                videoIdOrUrl
            } else {
                Formatters.canonicalWatchUrl(videoIdOrUrl)
            }
            var lastError: Throwable? = null
            repeat(2) {
                try {
                    val info = StreamInfo.getInfo(youtube, watchUrl)
                    val videoId = Formatters.extractVideoId(info.url) ?: videoIdOrUrl

                    val muxed = info.videoStreams
                        .filter { it.url != null }
                        .map { stream ->
                            StreamOption(
                                label = "${stream.resolution} (${stream.format?.suffix ?: "mp4"})",
                                height = stream.height,
                                url = stream.content,
                                isVideoOnly = false,
                                mimeType = stream.format?.mimeType ?: "video/mp4"
                            )
                        }

                    val adaptive = info.videoOnlyStreams
                        .filter { it.height in 360..1080 }
                        .map { stream ->
                            StreamOption(
                                label = "${stream.resolution} HD",
                                height = stream.height,
                                url = stream.content,
                                isVideoOnly = true,
                                mimeType = stream.format?.mimeType ?: "video/mp4"
                            )
                        }

                    val options = (adaptive + muxed)
                        .distinctBy { "${it.height}_${it.isVideoOnly}" }
                        .sortedWith(compareByDescending<StreamOption> { it.height }.thenBy { it.isVideoOnly })

                    val audioOptions = info.audioStreams
                        .sortedByDescending { it.averageBitrate }
                        .map { audio ->
                            AudioOption(
                                bitrate = audio.averageBitrate,
                                url = audio.content,
                                formatSuffix = audio.format?.suffix ?: "m4a",
                                mimeType = audio.format?.mimeType ?: "audio/mp4"
                            )
                        }

                    val captions = info.subtitles.map { sub ->
                        CaptionTrack(
                            languageCode = sub.languageTag ?: "id",
                            displayName = sub.displayLanguageName ?: sub.languageTag ?: "Subtitle",
                            url = sub.content,
                            isAutoGenerated = sub.isAutoGenerated
                        )
                    }

                    val related = info.relatedItems
                        .filterIsInstance<StreamInfoItem>()
                        .mapNotNull { it.toVideoItemOrNull() }

                    val thumb = info.thumbnails.maxByOrNull { it.width }?.url ?: ""
                    val avatar = info.uploaderAvatars.maxByOrNull { it.width }?.url ?: ""

                    return@withContext Result.success(
                        VideoDetails(
                            videoId = videoId,
                            title = info.name,
                            channelName = info.uploaderName ?: "Channel",
                            channelUrl = info.uploaderUrl ?: "",
                            channelAvatarUrl = avatar,
                            description = info.description?.content ?: "",
                            thumbnailUrl = thumb,
                            durationSec = info.duration.coerceAtLeast(0L),
                            viewCount = info.viewCount.coerceAtLeast(0L),
                            likeCount = info.likeCount.coerceAtLeast(0L),
                            isLive = info.streamType.name.contains("LIVE"),
                            hlsUrl = info.hlsUrl?.takeIf { it.isNotBlank() },
                            videoOptions = options,
                            audioOptions = audioOptions,
                            captions = captions,
                            relatedVideos = related
                        )
                    )
                } catch (t: Throwable) {
                    lastError = t
                }
            }
            Result.failure(lastError ?: IllegalStateException("Gagal memuat stream video."))
        }

    private fun StreamInfoItem.toVideoItemOrNull(forceShort: Boolean = false): VideoItem? {
        val id = Formatters.extractVideoId(this.url) ?: return null
        val thumb = this.thumbnails.maxByOrNull { it.width }?.url ?: ""
        return VideoItem(
            videoId = id,
            title = this.name,
            channelName = this.uploaderName ?: "Channel",
            channelUrl = this.uploaderUrl ?: "",
            thumbnailUrl = thumb,
            durationSec = this.duration.coerceAtLeast(0L),
            viewCount = this.viewCount.coerceAtLeast(0L),
            isShort = forceShort || this.url.contains("/shorts/")
        )
    }
}

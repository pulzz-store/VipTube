package com.viptube.app.player

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.hls.HlsMediaSource
import androidx.media3.exoplayer.source.MergingMediaSource
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import com.viptube.app.core.database.VipTubeDao
import com.viptube.app.core.database.WatchHistoryEntity
import com.viptube.app.core.database.RydCacheEntity
import com.viptube.app.core.extractor.CaptionTrack
import com.viptube.app.core.extractor.StreamExtractorRepository
import com.viptube.app.core.extractor.StreamOption
import com.viptube.app.core.extractor.VideoDetails
import com.viptube.app.core.extractor.VideoItem
import com.viptube.app.core.network.RydApi
import com.viptube.app.core.network.SponsorBlockApi
import com.viptube.app.core.network.SponsorSegment
import com.viptube.app.core.util.AppPreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient

enum class RepeatMode { OFF, ONE, ALL }

data class PlayerUiState(
    val isVisible: Boolean = false,
    val isExpanded: Boolean = false,
    val isLoading: Boolean = false,
    val error: String? = null,
    val details: VideoDetails? = null,
    val isPlaying: Boolean = false,
    val currentPositionMs: Long = 0L,
    val bufferedPositionMs: Long = 0L,
    val durationMs: Long = 0L,
    val selectedQualityHeight: Int = 720,
    val playbackSpeed: Float = 1.0f,
    val audioOnlyMode: Boolean = false,
    val captionsEnabled: Boolean = false,
    val selectedCaption: CaptionTrack? = null,
    val isLocked: Boolean = false,
    val isFullscreen: Boolean = false,
    val repeatMode: RepeatMode = RepeatMode.OFF,
    val sponsorSegments: List<SponsorSegment> = emptyList(),
    val lastSkippedLabel: String? = null,
    val estimatedDislikes: Long = 0L,
    val queue: List<VideoItem> = emptyList(),
    val currentQueueIndex: Int = -1
)

@OptIn(UnstableApi::class)
class PlayerController(
    private val context: Context,
    okHttpClient: OkHttpClient,
    private val extractor: StreamExtractorRepository,
    private val dao: VipTubeDao,
    private val sponsorBlockApi: SponsorBlockApi,
    private val rydApi: RydApi,
    private val prefs: AppPreferences
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val dataSourceFactory = OkHttpDataSource.Factory(okHttpClient)

    private val _state = MutableStateFlow(
        PlayerUiState(selectedQualityHeight = prefs.preferredQuality)
    )
    val state: StateFlow<PlayerUiState> = _state.asStateFlow()

    val exoPlayer: ExoPlayer = ExoPlayer.Builder(context)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                .setUsage(C.USAGE_MEDIA)
                .build(),
            true
        )
        .setHandleAudioBecomingNoisy(true)
        .build()

    private var tickerJob: Job? = null
    private var loadJob: Job? = null
    private val skippedSegmentKeys = mutableSetOf<String>()

    init {
        exoPlayer.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                _state.update { it.copy(isPlaying = isPlaying) }
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_ENDED) {
                    handleTrackEnded()
                }
            }
        })
        startProgressTicker()
    }

    private fun startProgressTicker() {
        tickerJob?.cancel()
        tickerJob = scope.launch {
            while (isActive) {
                val pos = exoPlayer.currentPosition.coerceAtLeast(0L)
                val buf = exoPlayer.bufferedPosition.coerceAtLeast(0L)
                val dur = exoPlayer.duration.takeIf { it > 0 } ?: 0L
                _state.update {
                    it.copy(
                        currentPositionMs = pos,
                        bufferedPositionMs = buf,
                        durationMs = if (dur > 0) dur else it.durationMs
                    )
                }
                checkSponsorSkip(pos)
                delay(250L)
            }
        }
    }

    private fun checkSponsorSkip(positionMs: Long) {
        if (!prefs.autoSkipSponsor || !exoPlayer.isPlaying) return
        val segments = _state.value.sponsorSegments
        for (seg in segments) {
            val key = "${seg.category}_${seg.startMs}"
            if (key in skippedSegmentKeys) continue
            if (positionMs in seg.startMs..(seg.endMs - 500L)) {
                skippedSegmentKeys.add(key)
                exoPlayer.seekTo(seg.endMs)
                _state.update { it.copy(lastSkippedLabel = "Melewati ${seg.category}") }
                scope.launch {
                    delay(2000L)
                    _state.update { it.copy(lastSkippedLabel = null) }
                }
                break
            }
        }
    }

    fun playVideo(item: VideoItem, expand: Boolean = true, replaceQueue: List<VideoItem>? = null) {
        startPlaybackService()
        val currentQueue = replaceQueue ?: _state.value.queue
        val updatedQueue = if (currentQueue.any { it.videoId == item.videoId }) {
            currentQueue
        } else {
            listOf(item) + currentQueue
        }
        val idx = updatedQueue.indexOfFirst { it.videoId == item.videoId }
        playVideoById(item.videoId, expand, updatedQueue, idx)
    }

    fun playVideoById(
        videoIdOrUrl: String,
        expand: Boolean = true,
        queue: List<VideoItem> = _state.value.queue,
        queueIndex: Int = _state.value.currentQueueIndex
    ) {
        startPlaybackService()
        loadJob?.cancel()
        skippedSegmentKeys.clear()
        _state.update {
            it.copy(
                isVisible = true,
                isExpanded = expand,
                isLoading = true,
                error = null,
                sponsorSegments = emptyList(),
                estimatedDislikes = 0L,
                queue = queue,
                currentQueueIndex = queueIndex
            )
        }

        loadJob = scope.launch {
            val result = extractor.getVideoDetails(videoIdOrUrl)
            result.onSuccess { details ->
                _state.update {
                    it.copy(
                        details = details,
                        isLoading = false,
                        durationMs = details.durationSec * 1000L,
                        selectedCaption = details.captions.firstOrNull()
                    )
                }
                prepareMediaSource(details, startPosMs = 0L)
                saveHistory(details)
                fetchSponsorSegments(details.videoId)
                fetchRydDislikes(details.videoId)
            }.onFailure { err ->
                _state.update {
                    it.copy(
                        isLoading = false,
                        error = err.message ?: "Gagal memuat stream video."
                    )
                }
            }
        }
    }

    private fun prepareMediaSource(details: VideoDetails, startPosMs: Long) {
        val stateSnap = _state.value
        val metadata = MediaMetadata.Builder()
            .setTitle(details.title)
            .setArtist(details.channelName)
            .setArtworkUri(Uri.parse(details.thumbnailUrl))
            .build()

        val subtitleConfigs = if (stateSnap.captionsEnabled && stateSnap.selectedCaption != null) {
            listOf(
                MediaItem.SubtitleConfiguration.Builder(Uri.parse(stateSnap.selectedCaption.url))
                    .setMimeType("text/vtt")
                    .setLanguage(stateSnap.selectedCaption.languageCode)
                    .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
                    .build()
            )
        } else {
            emptyList()
        }

        val mediaSource = if (stateSnap.audioOnlyMode) {
            val audio = details.audioOptions.firstOrNull()
            val url = audio?.url ?: details.videoOptions.lastOrNull()?.url ?: details.hlsUrl
            requireNotNull(url) { "Stream audio tidak tersedia." }
            val item = MediaItem.Builder()
                .setUri(url)
                .setMediaMetadata(metadata)
                .build()
            ProgressiveMediaSource.Factory(dataSourceFactory).createMediaSource(item)
        } else {
            val chosenVideo = pickBestVideoOption(details.videoOptions, stateSnap.selectedQualityHeight)
            when {
                chosenVideo != null && chosenVideo.isVideoOnly && details.audioOptions.isNotEmpty() -> {
                    val audioUrl = details.audioOptions.first().url
                    val vItem = MediaItem.Builder()
                        .setUri(chosenVideo.url)
                        .setMediaMetadata(metadata)
                        .setSubtitleConfigurations(subtitleConfigs)
                        .build()
                    val aItem = MediaItem.Builder().setUri(audioUrl).build()
                    val vSrc = ProgressiveMediaSource.Factory(dataSourceFactory).createMediaSource(vItem)
                    val aSrc = ProgressiveMediaSource.Factory(dataSourceFactory).createMediaSource(aItem)
                    MergingMediaSource(vSrc, aSrc)
                }
                chosenVideo != null -> {
                    val vItem = MediaItem.Builder()
                        .setUri(chosenVideo.url)
                        .setMediaMetadata(metadata)
                        .setSubtitleConfigurations(subtitleConfigs)
                        .build()
                    ProgressiveMediaSource.Factory(dataSourceFactory).createMediaSource(vItem)
                }
                details.hlsUrl != null -> {
                    val hItem = MediaItem.Builder()
                        .setUri(details.hlsUrl)
                        .setMediaMetadata(metadata)
                        .setSubtitleConfigurations(subtitleConfigs)
                        .build()
                    HlsMediaSource.Factory(dataSourceFactory).createMediaSource(hItem)
                }
                else -> throw IllegalStateException("Tidak ada stream video yang dapat diputar.")
            }
        }

        exoPlayer.setMediaSource(mediaSource, startPosMs)
        exoPlayer.playbackParameters = PlaybackParameters(stateSnap.playbackSpeed)
        exoPlayer.prepare()
        exoPlayer.playWhenReady = true
    }

    private fun pickBestVideoOption(options: List<StreamOption>, targetHeight: Int): StreamOption? {
        if (options.isEmpty()) return null
        return options.firstOrNull { it.height == targetHeight }
            ?: options.filter { it.height <= targetHeight }.maxByOrNull { it.height }
            ?: options.minByOrNull { it.height }
    }

    private fun saveHistory(details: VideoDetails) {
        scope.launch(Dispatchers.IO) {
            dao.upsertHistory(
                WatchHistoryEntity(
                    videoId = details.videoId,
                    title = details.title,
                    channelName = details.channelName,
                    channelUrl = details.channelUrl,
                    thumbnailUrl = details.thumbnailUrl,
                    durationSec = details.durationSec
                )
            )
        }
    }

    private fun fetchSponsorSegments(videoId: String) {
        scope.launch(Dispatchers.IO) {
            runCatching {
                val segments = sponsorBlockApi.getSegments(videoId)
                _state.update { it.copy(sponsorSegments = segments) }
            }
        }
    }

    private fun fetchRydDislikes(videoId: String) {
        scope.launch(Dispatchers.IO) {
            runCatching {
                val cached = dao.getRydCache(videoId)
                val now = System.currentTimeMillis()
                if (cached != null && (now - cached.fetchedAt) < 24 * 60 * 60 * 1000L) {
                    _state.update { it.copy(estimatedDislikes = cached.dislikes) }
                    return@runCatching
                }
                val response = rydApi.getVotes(videoId)
                dao.upsertRydCache(
                    RydCacheEntity(
                        videoId = videoId,
                        likes = response.likes,
                        dislikes = response.dislikes,
                        fetchedAt = now
                    )
                )
                _state.update { it.copy(estimatedDislikes = response.dislikes) }
            }
        }
    }

    fun togglePlayPause() {
        if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
    }

    fun seekTo(ms: Long) {
        exoPlayer.seekTo(ms.coerceIn(0L, _state.value.durationMs.coerceAtLeast(0L)))
    }

    fun seekRelative(deltaMs: Long) {
        seekTo(exoPlayer.currentPosition + deltaMs)
    }

    fun setQuality(height: Int) {
        prefs.preferredQuality = height
        val details = _state.value.details ?: return
        val pos = exoPlayer.currentPosition
        _state.update { it.copy(selectedQualityHeight = height, audioOnlyMode = false) }
        runCatching { prepareMediaSource(details, pos) }
    }

    fun toggleAudioOnly() {
        val details = _state.value.details ?: return
        val pos = exoPlayer.currentPosition
        val next = !_state.value.audioOnlyMode
        _state.update { it.copy(audioOnlyMode = next) }
        runCatching { prepareMediaSource(details, pos) }
    }

    fun setSpeed(speed: Float) {
        exoPlayer.playbackParameters = PlaybackParameters(speed)
        _state.update { it.copy(playbackSpeed = speed) }
    }

    fun toggleCaptions() {
        val details = _state.value.details ?: return
        val pos = exoPlayer.currentPosition
        val next = !_state.value.captionsEnabled
        _state.update { it.copy(captionsEnabled = next) }
        runCatching { prepareMediaSource(details, pos) }
    }

    fun selectCaption(track: CaptionTrack) {
        val details = _state.value.details ?: return
        val pos = exoPlayer.currentPosition
        _state.update { it.copy(selectedCaption = track, captionsEnabled = true) }
        runCatching { prepareMediaSource(details, pos) }
    }

    fun cycleRepeatMode() {
        val next = when (_state.value.repeatMode) {
            RepeatMode.OFF -> RepeatMode.ONE
            RepeatMode.ONE -> RepeatMode.ALL
            RepeatMode.ALL -> RepeatMode.OFF
        }
        _state.update { it.copy(repeatMode = next) }
    }

    fun toggleLock() {
        _state.update { it.copy(isLocked = !it.isLocked) }
    }

    fun setExpanded(expanded: Boolean) {
        _state.update { it.copy(isExpanded = expanded) }
    }

    fun setFullscreen(fullscreen: Boolean) {
        _state.update { it.copy(isFullscreen = fullscreen) }
    }

    fun playNext() {
        val s = _state.value
        if (s.queue.isEmpty()) return
        val nextIdx = s.currentQueueIndex + 1
        if (nextIdx < s.queue.size) {
            val next = s.queue[nextIdx]
            playVideoById(next.videoId, s.isExpanded, s.queue, nextIdx)
        } else if (s.repeatMode == RepeatMode.ALL) {
            val first = s.queue.first()
            playVideoById(first.videoId, s.isExpanded, s.queue, 0)
        }
    }

    fun playPrevious() {
        val s = _state.value
        if (exoPlayer.currentPosition > 4000L || s.currentQueueIndex <= 0) {
            exoPlayer.seekTo(0L)
            return
        }
        val prevIdx = s.currentQueueIndex - 1
        val prev = s.queue[prevIdx]
        playVideoById(prev.videoId, s.isExpanded, s.queue, prevIdx)
    }

    private fun handleTrackEnded() {
        when (_state.value.repeatMode) {
            RepeatMode.ONE -> {
                exoPlayer.seekTo(0L)
                exoPlayer.play()
            }
            RepeatMode.ALL -> playNext()
            RepeatMode.OFF -> {
                if (_state.value.currentQueueIndex < _state.value.queue.lastIndex) {
                    playNext()
                }
            }
        }
    }

    fun closePlayer() {
        loadJob?.cancel()
        exoPlayer.stop()
        exoPlayer.clearMediaItems()
        _state.update {
            PlayerUiState(selectedQualityHeight = prefs.preferredQuality)
        }
    }

    fun retryCurrent() {
        val details = _state.value.details
        if (details != null) {
            playVideoById(details.videoId, _state.value.isExpanded)
        }
    }

    private fun startPlaybackService() {
        val intent = Intent(context, PlaybackService::class.java)
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }
    }
}

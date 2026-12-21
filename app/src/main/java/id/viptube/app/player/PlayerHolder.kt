package id.viptube.app.player

import android.content.Context
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.MimeTypes
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.MergingMediaSource
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import androidx.media3.exoplayer.source.SingleSampleMediaSource
import id.viptube.app.data.StreamOption
import id.viptube.app.data.SubtitleOption
import id.viptube.app.data.VideoItem
import id.viptube.app.data.fallbackThumbnail

@OptIn(UnstableApi::class)
object PlayerHolder {
    private const val USER_AGENT =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64; rv:128.0) Gecko/20100101 Firefox/128.0"

    @Volatile
    private var instance: ExoPlayer? = null

    fun getOrCreate(context: Context): ExoPlayer {
        return instance ?: synchronized(this) {
            instance ?: buildPlayer(context.applicationContext).also { instance = it }
        }
    }

    private fun buildPlayer(appContext: Context): ExoPlayer {
        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()

        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(10_000, 30_000, 1_500, 3_000)
            .setPrioritizeTimeOverSizeThresholds(true)
            .build()

        return ExoPlayer.Builder(appContext)
            .setLoadControl(loadControl)
            .setAudioAttributes(audioAttributes, true)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .build()
    }

    fun playStream(
        context: Context,
        video: VideoItem,
        stream: StreamOption,
        repeatOne: Boolean,
        seekToMs: Long = 0L,
        subtitle: SubtitleOption? = null
    ) {
        val player = getOrCreate(context)
        val dataSourceFactory = DefaultHttpDataSource.Factory()
            .setUserAgent(USER_AGENT)
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(15_000)
            .setReadTimeoutMs(20_000)

        val thumb = fallbackThumbnail(video.id).ifEmpty { video.thumbnailUrl }
        val metadata = MediaMetadata.Builder()
            .setTitle(video.title)
            .setArtist(video.uploaderName)
            .setArtworkUri(if (thumb.isNotBlank()) Uri.parse(thumb) else null)
            .build()

        val primaryItem = MediaItem.Builder()
            .setUri(stream.url)
            .setMediaMetadata(metadata)
            .build()

        val primarySource = ProgressiveMediaSource.Factory(dataSourceFactory)
            .createMediaSource(primaryItem)

        val baseSource = if (stream.isVideoOnly && !stream.audioUrl.isNullOrBlank()) {
            val audioItem = MediaItem.fromUri(stream.audioUrl)
            val audioSource = ProgressiveMediaSource.Factory(dataSourceFactory)
                .createMediaSource(audioItem)
            MergingMediaSource(primarySource, audioSource)
        } else {
            primarySource
        }

        val finalSource = if (subtitle != null) {
            val subConfig = MediaItem.SubtitleConfiguration.Builder(Uri.parse(subtitle.url))
                .setMimeType(MimeTypes.APPLICATION_TTML)
                .setLanguage(subtitle.languageCode)
                .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
                .build()
            val subSource = SingleSampleMediaSource.Factory(dataSourceFactory)
                .createMediaSource(subConfig, C.TIME_UNSET)
            MergingMediaSource(baseSource, subSource)
        } else {
            baseSource
        }

        player.repeatMode = if (repeatOne) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
        player.setMediaSource(finalSource)
        player.prepare()
        if (seekToMs > 0L) player.seekTo(seekToMs)
        player.playWhenReady = true
    }

    fun release() {
        instance?.release()
        instance = null
    }
}

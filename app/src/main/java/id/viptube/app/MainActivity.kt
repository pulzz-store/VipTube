package id.viptube.app

import android.Manifest
import android.app.PictureInPictureParams
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.util.Rational
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.MimeTypes
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.google.common.util.concurrent.ListenableFuture
import id.viptube.app.data.*
import id.viptube.app.player.PlaybackService
import id.viptube.app.ui.components.BottomTab
import id.viptube.app.ui.components.MiniPlayerBar
import id.viptube.app.ui.components.VipTubeBottomBar
import id.viptube.app.ui.screens.*
import id.viptube.app.ui.theme.VipTubeTheme
import id.viptube.app.ui.theme.VtBackground
import kotlinx.coroutines.launch
import java.util.UUID

class MainActivity : ComponentActivity() {
    private lateinit var storage: LocalStorage
    private var controllerFuture: ListenableFuture<MediaController>? = null
    private val mediaControllerState = mutableStateOf<MediaController?>(null)
    private val incomingUrlState = mutableStateOf<String?>(null)

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {}

    override fun onStart() {
        super.onStart()
        val sessionToken = SessionToken(this, ComponentName(this, PlaybackService::class.java))
        controllerFuture = MediaController.Builder(this, sessionToken).buildAsync()
        controllerFuture?.addListener({
            try {
                mediaControllerState.value = controllerFuture?.get()
            } catch (_: Exception) {
                mediaControllerState.value = null
            }
        }, ContextCompat.getMainExecutor(this))
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return
        when (intent.action) {
            Intent.ACTION_VIEW -> {
                intent.dataString?.let { url ->
                    if (extractYouTubeUrlFromText(url) != null || url.contains("youtu")) {
                        incomingUrlState.value = url
                    }
                }
            }
            Intent.ACTION_SEND -> {
                val text = intent.getStringExtra(Intent.EXTRA_TEXT).orEmpty()
                extractYouTubeUrlFromText(text)?.let { incomingUrlState.value = it }
            }
        }
    }

    override fun onDestroy() {
        controllerFuture?.let { MediaController.releaseFuture(it) }
        super.onDestroy()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        storage = LocalStorage(this)
        handleIncomingIntent(intent)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED
            ) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }

        setContent {
            VipTubeTheme {
                val navController = rememberNavController()
                val backStack by navController.currentBackStackEntryAsState()
                val currentRoute = backStack?.destination?.route ?: BottomTab.HOME.route
                val scope = rememberCoroutineScope()

                val player = mediaControllerState.value
                var localState by remember { mutableStateOf(storage.load()) }
                var activeVideo by remember { mutableStateOf<VideoItem?>(null) }
                var activeDetail by remember { mutableStateOf<VideoDetail?>(null) }
                var activeStreamUrl by remember { mutableStateOf<String?>(null) }
                var isPlayerExpanded by remember { mutableStateOf(false) }
                var isMusicMode by remember { mutableStateOf(localState.settings.musicModeDefault) }
                var isRepeatOne by remember { mutableStateOf(false) }
                var isDetailLoading by remember { mutableStateOf(false) }
                var detailError by remember { mutableStateOf<String?>(null) }
                var isPlaying by remember { mutableStateOf(false) }
                var playQueue by remember { mutableStateOf<List<VideoItem>>(emptyList()) }

                fun updateLocal(newState: LocalDataState) {
                    localState = newState
                    storage.save(newState)
                }

                fun buildMediaItem(video: VideoItem, streamUrl: String, subtitle: SubtitleOption? = null): MediaItem {
                    val thumb = fallbackThumbnail(video.id).ifEmpty { video.thumbnailUrl }
                    val metadata = MediaMetadata.Builder()
                        .setTitle(video.title)
                        .setArtist(video.uploaderName)
                        .setArtworkUri(if (thumb.isNotBlank()) Uri.parse(thumb) else null)
                        .build()

                    val builder = MediaItem.Builder()
                        .setUri(streamUrl)
                        .setMediaMetadata(metadata)

                    if (subtitle != null) {
                        val subConfig = MediaItem.SubtitleConfiguration.Builder(Uri.parse(subtitle.url))
                            .setMimeType(MimeTypes.APPLICATION_TTML)
                            .setLanguage(subtitle.languageCode)
                            .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
                            .build()
                        builder.setSubtitleConfigurations(listOf(subConfig))
                    }
                    return builder.build()
                }

                fun playStream(video: VideoItem, streamUrl: String, seekToMs: Long = 0L, subtitle: SubtitleOption? = null) {
                    activeStreamUrl = streamUrl
                    val p = mediaControllerState.value ?: return
                    p.setMediaItem(buildMediaItem(video, streamUrl, subtitle))
                    p.repeatMode = if (isRepeatOne) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
                    p.prepare()
                    if (seekToMs > 0L) p.seekTo(seekToMs)
                    p.playWhenReady = true
                }

                fun pickSmoothVideoStream(streams: List<StreamOption>): StreamOption? {
                    val videos = streams.filter { !it.isAudioOnly }
                    return videos.firstOrNull { it.height == 480 }
                        ?: videos.firstOrNull { it.height == 360 }
                        ?: videos.firstOrNull { it.height == 720 }
                        ?: videos.firstOrNull()
                        ?: streams.firstOrNull()
                }

                fun openVideo(video: VideoItem, expand: Boolean = true) {
                    activeVideo = video
                    if (expand) isPlayerExpanded = true
                    isDetailLoading = true
                    detailError = null

                    val updatedHistory = (listOf(video) + localState.history.filterNot { it.url == video.url }).take(50)
                    updateLocal(localState.copy(history = updatedHistory))

                    scope.launch {
                        val res = YouTubeRepository.fetchVideoDetail(
                            url = video.url,
                            sponsorBlockEnabled = localState.settings.sponsorBlockEnabled,
                            returnDislikeEnabled = localState.settings.returnDislikeEnabled
                        )
                        res.onSuccess { detail ->
                            activeDetail = detail
                            val chosen = if (isMusicMode) {
                                detail.streams.firstOrNull { it.isAudioOnly } ?: detail.streams.firstOrNull()
                            } else {
                                pickSmoothVideoStream(detail.streams)
                            }
                            if (chosen != null) {
                                playStream(detail.video, chosen.url)
                            }
                            isDetailLoading = false
                        }.onFailure { err ->
                            detailError = err.localizedMessage ?: "Gagal memuat stream video"
                            isDetailLoading = false
                        }
                    }
                }

                // Handle YouTube deep links / Share intents from WhatsApp or Chrome
                val pendingUrl = incomingUrlState.value
                LaunchedEffect(pendingUrl) {
                    if (!pendingUrl.isNullOrBlank()) {
                        val vid = extractYouTubeId(pendingUrl)
                        openVideo(
                            VideoItem(
                                id = vid,
                                url = pendingUrl,
                                title = "Memuat video YouTube...",
                                uploaderName = "YouTube",
                                thumbnailUrl = fallbackThumbnail(vid)
                            ),
                            expand = true
                        )
                        incomingUrlState.value = null
                    }
                }

                fun playNextTrack() {
                    if (playQueue.isNotEmpty()) {
                        val next = playQueue.first()
                        playQueue = playQueue.drop(1)
                        openVideo(next, expand = isPlayerExpanded)
                    } else {
                        val rel = activeDetail?.relatedVideos?.firstOrNull()
                        if (rel != null) openVideo(rel, expand = isPlayerExpanded)
                    }
                }

                fun playPrevTrack() {
                    val p = mediaControllerState.value
                    if (p != null && p.currentPosition > 4000L) {
                        p.seekTo(0L)
                        return
                    }
                    val prev = localState.history.getOrNull(1)
                    if (prev != null) openVideo(prev, expand = isPlayerExpanded)
                }

                DisposableEffect(player) {
                    if (player == null) return@DisposableEffect onDispose {}
                    isPlaying = player.isPlaying
                    val listener = object : Player.Listener {
                        override fun onIsPlayingChanged(playing: Boolean) { isPlaying = playing }
                        override fun onPlaybackStateChanged(playbackState: Int) {
                            if (playbackState == Player.STATE_ENDED && !isRepeatOne) playNextTrack()
                        }
                    }
                    player.addListener(listener)
                    onDispose { player.removeListener(listener) }
                }

                Box(modifier = Modifier.fillMaxSize().background(VtBackground).systemBarsPadding()) {
                    Scaffold(
                        containerColor = VtBackground,
                        bottomBar = {
                            if (!isPlayerExpanded && currentRoute != "search" && currentRoute != "google_login") {
                                Column {
                                    activeVideo?.let { vid ->
                                        MiniPlayerBar(
                                            video = vid,
                                            isPlaying = isPlaying,
                                            isMusicMode = isMusicMode,
                                            onTogglePlay = { player?.let { if (it.isPlaying) it.pause() else it.play() } },
                                            onNext = { playNextTrack() },
                                            onExpand = { isPlayerExpanded = true },
                                            onClose = {
                                                player?.stop()
                                                player?.clearMediaItems()
                                                activeVideo = null
                                                activeDetail = null
                                            }
                                        )
                                    }
                                    VipTubeBottomBar(
                                        currentRoute = currentRoute,
                                        onSelect = { tab ->
                                            navController.navigate(tab.route) {
                                                launchSingleTop = true
                                                popUpTo(BottomTab.HOME.route) { saveState = true }
                                                restoreState = true
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    ) { innerPadding ->
                        NavHost(
                            navController = navController,
                            startDestination = BottomTab.HOME.route,
                            modifier = Modifier.padding(innerPadding)
                        ) {
                            composable(BottomTab.HOME.route) {
                                HomeScreen(onVideoClick = { openVideo(it) }, onSearchClick = { navController.navigate("search") })
                            }
                            composable(BottomTab.SHORTS.route) {
                                ShortsScreen(onVideoClick = { openVideo(it) })
                            }
                            composable(BottomTab.SUBS.route) {
                                SubscriptionsScreen(
                                    subscriptions = localState.subscriptions,
                                    onVideoClick = { openVideo(it) },
                                    onSearchClick = { navController.navigate("search") }
                                )
                            }
                            composable(BottomTab.LIBRARY.route) {
                                LibraryScreen(
                                    state = localState,
                                    onVideoClick = { openVideo(it) },
                                    onPlayPlaylist = { pl ->
                                        if (pl.videos.isNotEmpty()) {
                                            playQueue = pl.videos.drop(1)
                                            openVideo(pl.videos.first(), expand = true)
                                        }
                                    },
                                    onDeletePlaylist = { plId ->
                                        updateLocal(localState.copy(playlists = localState.playlists.filterNot { it.id == plId }))
                                    },
                                    onSearchClick = { navController.navigate("search") },
                                    onOpenGoogleLogin = { navController.navigate("google_login") },
                                    onLogoutGoogle = {
                                        updateLocal(localState.copy(settings = localState.settings.copy(isGoogleLoggedIn = false)))
                                    },
                                    onUpdateSettings = { s -> updateLocal(localState.copy(settings = s)) },
                                    onClearHistory = { updateLocal(localState.copy(history = emptyList())) }
                                )
                            }
                            composable("search") {
                                SearchScreen(onBack = { navController.popBackStack() }, onVideoClick = { openVideo(it) })
                            }
                            composable("google_login") {
                                GoogleLoginScreen(
                                    onBack = { navController.popBackStack() },
                                    onLoginDetected = {
                                        updateLocal(localState.copy(settings = localState.settings.copy(isGoogleLoggedIn = true)))
                                    }
                                )
                            }
                        }
                    }

                    if (isPlayerExpanded && activeVideo != null) {
                        val vid = activeVideo!!
                        PlayerScreen(
                            player = player,
                            detail = activeDetail,
                            queue = playQueue,
                            playlists = localState.playlists,
                            isPlaying = isPlaying,
                            isMusicMode = isMusicMode,
                            isRepeatOne = isRepeatOne,
                            isLoading = isDetailLoading,
                            errorMsg = detailError,
                            isSubscribed = localState.subscriptions.any { it.name == vid.uploaderName },
                            isWatchLater = localState.watchLater.any { it.url == vid.url },
                            sponsorBlockEnabled = localState.settings.sponsorBlockEnabled,
                            onToggleMusicMode = {
                                val nextMode = !isMusicMode
                                isMusicMode = nextMode
                                val d = activeDetail
                                if (d != null) {
                                    val pos = player?.currentPosition ?: 0L
                                    val chosen = if (nextMode) {
                                        d.streams.firstOrNull { it.isAudioOnly } ?: d.streams.firstOrNull()
                                    } else {
                                        pickSmoothVideoStream(d.streams)
                                    }
                                    if (chosen != null) playStream(d.video, chosen.url, seekToMs = pos)
                                }
                            },
                            onToggleRepeat = {
                                val next = !isRepeatOne
                                isRepeatOne = next
                                player?.repeatMode = if (next) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
                            },
                            onPrevTrack = { playPrevTrack() },
                            onNextTrack = { playNextTrack() },
                            onAddToQueue = { item ->
                                if (playQueue.none { it.url == item.url }) playQueue = playQueue + item
                            },
                            onRemoveFromQueue = { item ->
                                playQueue = playQueue.filterNot { it.url == item.url }
                            },
                            onCreatePlaylistAndAdd = { name, item ->
                                val newPl = LocalPlaylist(UUID.randomUUID().toString(), name, listOf(item))
                                updateLocal(localState.copy(playlists = listOf(newPl) + localState.playlists))
                            },
                            onToggleVideoInPlaylist = { plId, item ->
                                val updated = localState.playlists.map { pl ->
                                    if (pl.id != plId) pl
                                    else {
                                        val exists = pl.videos.any { it.url == item.url }
                                        pl.copy(videos = if (exists) pl.videos.filterNot { it.url == item.url } else pl.videos + item)
                                    }
                                }
                                updateLocal(localState.copy(playlists = updated))
                            },
                            onSelectStream = { opt ->
                                val d = activeDetail ?: return@PlayerScreen
                                isMusicMode = opt.isAudioOnly
                                val pos = player?.currentPosition ?: 0L
                                playStream(d.video, opt.url, seekToMs = pos)
                            },
                            onSelectSubtitle = { sub ->
                                val d = activeDetail ?: return@PlayerScreen
                                val url = activeStreamUrl ?: return@PlayerScreen
                                val pos = player?.currentPosition ?: 0L
                                playStream(d.video, url, seekToMs = pos, subtitle = sub)
                            },
                            onToggleSubscribe = { ch ->
                                val exists = localState.subscriptions.any { it.name == ch.name }
                                val updated = if (exists) localState.subscriptions.filterNot { it.name == ch.name }
                                else localState.subscriptions + ch
                                updateLocal(localState.copy(subscriptions = updated))
                            },
                            onToggleWatchLater = { item ->
                                val exists = localState.watchLater.any { it.url == item.url }
                                val updated = if (exists) localState.watchLater.filterNot { it.url == item.url }
                                else listOf(item) + localState.watchLater
                                updateLocal(localState.copy(watchLater = updated))
                            },
                            onRelatedClick = { openVideo(it) },
                            onMinimize = { isPlayerExpanded = false },
                            onEnterPip = { enterPipIfSupported() },
                            onRetry = { openVideo(vid) }
                        )
                    }
                }
            }
        }
    }

    private fun enterPipIfSupported() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val params = PictureInPictureParams.Builder()
                .setAspectRatio(Rational(16, 9))
                .build()
            enterPictureInPictureMode(params)
        }
    }
}

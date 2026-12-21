package id.viptube.app

import android.Manifest
import android.app.PictureInPictureParams
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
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
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.Player
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import id.viptube.app.data.*
import id.viptube.app.player.PlaybackService
import id.viptube.app.player.PlayerHolder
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
    private val incomingUrlState = mutableStateOf<String?>(null)

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {}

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

    private fun applyFullscreenSystemBars(fullscreen: Boolean) {
        requestedOrientation = if (fullscreen) {
            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        } else {
            ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        }
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        if (fullscreen) {
            controller.hide(WindowInsetsCompat.Type.systemBars())
            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        } else {
            controller.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        storage = LocalStorage(this)
        handleIncomingIntent(intent)

        // Direct in-process ExoPlayer shared with PlaybackService (NO IPC black video!)
        val player = PlayerHolder.getOrCreate(this)
        try {
            startService(Intent(this, PlaybackService::class.java))
        } catch (_: Exception) {}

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

                var localState by remember { mutableStateOf(storage.load()) }
                var activeVideo by remember { mutableStateOf<VideoItem?>(null) }
                var activeDetail by remember { mutableStateOf<VideoDetail?>(null) }
                var activeStream by remember { mutableStateOf<StreamOption?>(null) }
                var isPlayerExpanded by remember { mutableStateOf(false) }
                var isFullscreen by remember { mutableStateOf(false) }
                var isMusicMode by remember { mutableStateOf(localState.settings.musicModeDefault) }
                var isRepeatOne by remember { mutableStateOf(false) }
                var isDetailLoading by remember { mutableStateOf(false) }
                var detailError by remember { mutableStateOf<String?>(null) }
                var isPlaying by remember { mutableStateOf(player.isPlaying) }
                var playQueue by remember { mutableStateOf<List<VideoItem>>(emptyList()) }

                fun updateLocal(newState: LocalDataState) {
                    localState = newState
                    storage.save(newState)
                }

                // NEVER fall back to audio-only when picking a video stream!
                fun pickBestVideoStream(streams: List<StreamOption>): StreamOption? {
                    val videoStreams = streams.filter { !it.isAudioOnly }
                    return videoStreams.firstOrNull { it.isH264 && !it.isVideoOnly && it.height == 480 }
                        ?: videoStreams.firstOrNull { it.isH264 && !it.isVideoOnly && it.height == 360 }
                        ?: videoStreams.firstOrNull { it.isH264 && !it.isVideoOnly && it.height == 720 }
                        ?: videoStreams.firstOrNull { it.isH264 && it.height == 480 }
                        ?: videoStreams.firstOrNull { it.isH264 && it.height == 360 }
                        ?: videoStreams.firstOrNull { it.isH264 && it.height == 720 }
                        ?: videoStreams.firstOrNull { it.isH264 }
                        ?: videoStreams.firstOrNull()
                }

                fun startStream(video: VideoItem, stream: StreamOption, seekToMs: Long = 0L, subtitle: SubtitleOption? = null) {
                    activeStream = stream
                    PlayerHolder.playStream(
                        context = this@MainActivity,
                        video = video,
                        stream = stream,
                        repeatOne = isRepeatOne,
                        seekToMs = seekToMs,
                        subtitle = subtitle
                    )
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
                                detail.streams.firstOrNull { it.isAudioOnly } ?: pickBestVideoStream(detail.streams)
                            } else {
                                pickBestVideoStream(detail.streams) ?: detail.streams.firstOrNull()
                            }
                            if (chosen != null) {
                                startStream(detail.video, chosen)
                            } else {
                                detailError = "Stream video tidak ditemukan."
                            }
                            isDetailLoading = false
                        }.onFailure { err ->
                            detailError = err.localizedMessage ?: "Gagal memuat stream video"
                            isDetailLoading = false
                        }
                    }
                }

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
                        activeDetail?.relatedVideos?.firstOrNull()?.let { openVideo(it, expand = isPlayerExpanded) }
                    }
                }

                fun playPrevTrack() {
                    if (player.currentPosition > 4000L) {
                        player.seekTo(0L)
                        return
                    }
                    localState.history.getOrNull(1)?.let { openVideo(it, expand = isPlayerExpanded) }
                }

                DisposableEffect(player) {
                    val listener = object : Player.Listener {
                        override fun onIsPlayingChanged(playing: Boolean) { isPlaying = playing }
                        override fun onPlaybackStateChanged(playbackState: Int) {
                            if (playbackState == Player.STATE_ENDED && !isRepeatOne) playNextTrack()
                        }
                    }
                    player.addListener(listener)
                    onDispose { player.removeListener(listener) }
                }

                val rootModifier = if (isFullscreen) {
                    Modifier.fillMaxSize().background(VtBackground)
                } else {
                    Modifier.fillMaxSize().background(VtBackground).systemBarsPadding()
                }

                Box(modifier = rootModifier) {
                    Scaffold(
                        containerColor = VtBackground,
                        bottomBar = {
                            if (!isPlayerExpanded && !isFullscreen && currentRoute != "search" && currentRoute != "google_login") {
                                Column {
                                    activeVideo?.let { vid ->
                                        MiniPlayerBar(
                                            video = vid,
                                            isPlaying = isPlaying,
                                            isMusicMode = isMusicMode,
                                            onTogglePlay = { if (player.isPlaying) player.pause() else player.play() },
                                            onNext = { playNextTrack() },
                                            onExpand = { isPlayerExpanded = true },
                                            onClose = {
                                                player.stop()
                                                player.clearMediaItems()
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
                            activeStreamLabel = activeStream?.label ?: "",
                            queue = playQueue,
                            playlists = localState.playlists,
                            isPlaying = isPlaying,
                            isMusicMode = isMusicMode,
                            isRepeatOne = isRepeatOne,
                            isFullscreen = isFullscreen,
                            isLoading = isDetailLoading,
                            errorMsg = detailError,
                            isSubscribed = localState.subscriptions.any { it.name == vid.uploaderName },
                            isWatchLater = localState.watchLater.any { it.url == vid.url },
                            sponsorBlockEnabled = localState.settings.sponsorBlockEnabled,
                            onToggleFullscreen = {
                                val next = !isFullscreen
                                isFullscreen = next
                                applyFullscreenSystemBars(next)
                            },
                            onToggleMusicMode = {
                                val nextMode = !isMusicMode
                                isMusicMode = nextMode
                                val d = activeDetail
                                if (d != null) {
                                    val pos = player.currentPosition
                                    val chosen = if (nextMode) {
                                        d.streams.firstOrNull { it.isAudioOnly } ?: d.streams.firstOrNull()
                                    } else {
                                        pickBestVideoStream(d.streams)
                                    }
                                    if (chosen != null) startStream(d.video, chosen, seekToMs = pos)
                                }
                            },
                            onToggleRepeat = {
                                val next = !isRepeatOne
                                isRepeatOne = next
                                player.repeatMode = if (next) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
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
                                startStream(d.video, opt, seekToMs = player.currentPosition)
                            },
                            onSelectSubtitle = { sub ->
                                val d = activeDetail ?: return@PlayerScreen
                                val st = activeStream ?: return@PlayerScreen
                                startStream(d.video, st, seekToMs = player.currentPosition, subtitle = sub)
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
                            onMinimize = {
                                if (isFullscreen) {
                                    isFullscreen = false
                                    applyFullscreenSystemBars(false)
                                }
                                isPlayerExpanded = false
                            },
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

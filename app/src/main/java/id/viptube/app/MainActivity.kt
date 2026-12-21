package id.viptube.app

import android.Manifest
import android.app.PictureInPictureParams
import android.content.ComponentName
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
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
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

class MainActivity : ComponentActivity() {
    private lateinit var storage: LocalStorage
    private var controllerFuture: ListenableFuture<MediaController>? = null
    private val mediaControllerState = mutableStateOf<MediaController?>(null)

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* optional */ }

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

    override fun onStop() {
        // Do NOT stop playback here so background audio keeps running seamlessly!
        super.onStop()
    }

    override fun onDestroy() {
        controllerFuture?.let { MediaController.releaseFuture(it) }
        super.onDestroy()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        storage = LocalStorage(this)

        // Request notification permission on Android 13+ for lock-screen media controls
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
                var isPlayerExpanded by remember { mutableStateOf(false) }
                var isMusicMode by remember { mutableStateOf(localState.settings.musicModeDefault) }
                var isRepeatOne by remember { mutableStateOf(false) }
                var isDetailLoading by remember { mutableStateOf(false) }
                var detailError by remember { mutableStateOf<String?>(null) }
                var isPlaying by remember { mutableStateOf(false) }
                var recentQueue by remember { mutableStateOf<List<VideoItem>>(emptyList()) }

                fun updateLocal(newState: LocalDataState) {
                    localState = newState
                    storage.save(newState)
                }

                fun buildMediaItem(video: VideoItem, streamUrl: String): MediaItem {
                    val metadata = MediaMetadata.Builder()
                        .setTitle(video.title)
                        .setArtist(video.uploaderName)
                        .setArtworkUri(if (video.thumbnailUrl.isNotBlank()) Uri.parse(video.thumbnailUrl) else null)
                        .build()
                    return MediaItem.Builder()
                        .setUri(streamUrl)
                        .setMediaMetadata(metadata)
                        .build()
                }

                fun playStream(video: VideoItem, streamUrl: String, seekToMs: Long = 0L) {
                    val p = mediaControllerState.value ?: return
                    p.setMediaItem(buildMediaItem(video, streamUrl))
                    p.repeatMode = if (isRepeatOne) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
                    p.prepare()
                    if (seekToMs > 0L) p.seekTo(seekToMs)
                    p.playWhenReady = true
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
                            if (detail.relatedVideos.isNotEmpty()) {
                                recentQueue = detail.relatedVideos
                            }
                            val chosen = if (isMusicMode) {
                                detail.streams.firstOrNull { it.isAudioOnly } ?: detail.streams.firstOrNull()
                            } else {
                                detail.streams.firstOrNull { !it.isAudioOnly } ?: detail.streams.firstOrNull()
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

                fun playNextTrack() {
                    val next = activeDetail?.relatedVideos?.firstOrNull() ?: recentQueue.firstOrNull()
                    if (next != null) {
                        openVideo(next, expand = isPlayerExpanded)
                    }
                }

                fun playPrevTrack() {
                    val p = mediaControllerState.value
                    if (p != null && p.currentPosition > 4000L) {
                        p.seekTo(0L)
                        return
                    }
                    val prev = localState.history.getOrNull(1)
                    if (prev != null) {
                        openVideo(prev, expand = isPlayerExpanded)
                    }
                }

                DisposableEffect(player) {
                    if (player == null) return@DisposableEffect onDispose {}
                    isPlaying = player.isPlaying
                    val listener = object : Player.Listener {
                        override fun onIsPlayingChanged(playing: Boolean) {
                            isPlaying = playing
                        }

                        override fun onPlaybackStateChanged(playbackState: Int) {
                            if (playbackState == Player.STATE_ENDED && !isRepeatOne) {
                                playNextTrack()
                            }
                        }
                    }
                    player.addListener(listener)
                    onDispose { player.removeListener(listener) }
                }

                Box(modifier = Modifier.fillMaxSize().background(VtBackground).systemBarsPadding()) {
                    Scaffold(
                        containerColor = VtBackground,
                        bottomBar = {
                            if (!isPlayerExpanded && currentRoute != "search") {
                                Column {
                                    activeVideo?.let { vid ->
                                        MiniPlayerBar(
                                            video = vid,
                                            isPlaying = isPlaying,
                                            isMusicMode = isMusicMode,
                                            onTogglePlay = {
                                                player?.let { if (it.isPlaying) it.pause() else it.play() }
                                            },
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
                                HomeScreen(
                                    onVideoClick = { openVideo(it) },
                                    onSearchClick = { navController.navigate("search") }
                                )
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
                                    onSearchClick = { navController.navigate("search") },
                                    onUpdateSettings = { s -> updateLocal(localState.copy(settings = s)) },
                                    onClearHistory = { updateLocal(localState.copy(history = emptyList())) }
                                )
                            }
                            composable("search") {
                                SearchScreen(
                                    onBack = { navController.popBackStack() },
                                    onVideoClick = { openVideo(it) }
                                )
                            }
                        }
                    }

                    if (isPlayerExpanded && activeVideo != null) {
                        val vid = activeVideo!!
                        PlayerScreen(
                            player = player,
                            detail = activeDetail,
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
                                        d.streams.firstOrNull { !it.isAudioOnly } ?: d.streams.firstOrNull()
                                    }
                                    if (chosen != null) {
                                        playStream(d.video, chosen.url, seekToMs = pos)
                                    }
                                }
                            },
                            onToggleRepeat = {
                                val next = !isRepeatOne
                                isRepeatOne = next
                                player?.repeatMode = if (next) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
                            },
                            onPrevTrack = { playPrevTrack() },
                            onNextTrack = { playNextTrack() },
                            onSelectStream = { opt ->
                                val d = activeDetail ?: return@PlayerScreen
                                isMusicMode = opt.isAudioOnly
                                val pos = player?.currentPosition ?: 0L
                                playStream(d.video, opt.url, seekToMs = pos)
                            },
                            onToggleSubscribe = { ch ->
                                val exists = localState.subscriptions.any { it.name == ch.name }
                                val updated = if (exists) {
                                    localState.subscriptions.filterNot { it.name == ch.name }
                                } else {
                                    localState.subscriptions + ch
                                }
                                updateLocal(localState.copy(subscriptions = updated))
                            },
                            onToggleWatchLater = { item ->
                                val exists = localState.watchLater.any { it.url == item.url }
                                val updated = if (exists) {
                                    localState.watchLater.filterNot { it.url == item.url }
                                } else {
                                    listOf(item) + localState.watchLater
                                }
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

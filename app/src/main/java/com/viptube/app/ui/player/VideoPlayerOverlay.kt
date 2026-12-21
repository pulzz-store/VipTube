package com.viptube.app.ui.player

import android.app.Activity
import android.content.Intent
import android.content.pm.ActivityInfo
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.ClosedCaption
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.ThumbDown
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.ui.PlayerView
import com.viptube.app.AppContainer
import com.viptube.app.core.database.SubscriptionEntity
import com.viptube.app.core.database.WatchLaterEntity
import com.viptube.app.core.theme.TabularNumberStyle
import com.viptube.app.core.theme.VipColors
import com.viptube.app.core.util.Formatters
import com.viptube.app.download.DownloadWorker
import com.viptube.app.player.PlayerUiState
import com.viptube.app.player.RepeatMode
import com.viptube.app.ui.components.GlassIconPill
import com.viptube.app.ui.components.VideoFeedCard
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun VideoPlayerOverlay(
    container: AppContainer,
    playerState: PlayerUiState
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val scope = rememberCoroutineScope()
    val controller = container.playerController

    var showControls by remember { mutableStateOf(true) }
    var showQualityDialog by remember { mutableStateOf(false) }
    var showSpeedDialog by remember { mutableStateOf(false) }
    var showDownloadDialog by remember { mutableStateOf(false) }
    var showAiDialog by remember { mutableStateOf(false) }
    var aiSummaryText by remember { mutableStateOf("") }
    var aiLoading by remember { mutableStateOf(false) }

    val details = playerState.details
    val isSubscribed by remember(details?.channelUrl) {
        container.dao.observeIsSubscribed(details?.channelUrl ?: "")
    }.collectAsState(initial = false)

    LaunchedEffect(showControls, playerState.isPlaying, playerState.isLocked) {
        if (showControls && playerState.isPlaying && !playerState.isLocked) {
            delay(3200L)
            showControls = false
        }
    }

    LaunchedEffect(playerState.isFullscreen) {
        activity?.let { act ->
            val window = act.window
            val insetsController = WindowCompat.getInsetsController(window, window.decorView)
            if (playerState.isFullscreen) {
                act.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                insetsController.systemBarsBehavior =
                    WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                insetsController.hide(WindowInsetsCompat.Type.systemBars())
            } else {
                act.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                insetsController.show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(VipColors.BgObsidian)
            .then(if (playerState.isFullscreen) Modifier else Modifier.statusBarsPadding())
    ) {
        // Area Video Surface
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (playerState.isFullscreen) Modifier.fillMaxSize()
                    else Modifier.aspectRatio(16f / 9f)
                )
                .background(Color.Black)
                .pointerInput(playerState.isLocked) {
                    detectTapGestures(
                        onTap = { showControls = !showControls },
                        onDoubleTap = { offset ->
                            if (!playerState.isLocked) {
                                if (offset.x < size.width / 2f) {
                                    controller.seekRelative(-10_000L)
                                } else {
                                    controller.seekRelative(10_000L)
                                }
                            }
                        }
                    )
                }
        ) {
            if (!playerState.audioOnlyMode) {
                AndroidView(
                    factory = { ctx ->
                        PlayerView(ctx).apply {
                            useController = false
                            player = controller.exoPlayer
                        }
                    },
                    update = { view -> view.player = controller.exoPlayer },
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Column(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(Icons.Filled.Headphones, null, tint = VipColors.TextSecondary, modifier = Modifier.size(36.dp))
                    Spacer(modifier = Modifier.height(6.dp))
                    Text("Mode Musik Aktif (Audio Saja)", color = VipColors.TextSecondary, fontSize = 12.sp)
                }
            }

            if (playerState.isLoading) {
                CircularProgressIndicator(
                    color = VipColors.AccentNeutral,
                    strokeWidth = 2.dp,
                    modifier = Modifier.align(Alignment.Center)
                )
            }

            if (playerState.error != null) {
                Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .clip(RoundedCornerShape(12.dp))
                        .background(VipColors.SurfaceGlassStrong)
                        .border(1.dp, VipColors.BorderHairline, RoundedCornerShape(12.dp))
                        .padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(playerState.error, color = VipColors.TextPrimary, fontSize = 12.sp)
                    Spacer(modifier = Modifier.height(8.dp))
                    TextButton(onClick = { controller.retryCurrent() }) {
                        Text("Coba Lagi", color = VipColors.TextPrimary)
                    }
                }
            }

            if (playerState.lastSkippedLabel != null) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 12.dp)
                        .clip(CircleShape)
                        .background(Color(0xCC121215))
                        .border(1.dp, VipColors.BorderHairline, CircleShape)
                        .padding(horizontal = 12.dp, vertical = 5.dp)
                ) {
                    Text(playerState.lastSkippedLabel, color = VipColors.TextPrimary, fontSize = 11.sp)
                }
            }

            // Overlay Kontrol
            if (showControls) {
                if (playerState.isLocked) {
                    IconButton(
                        onClick = { controller.toggleLock() },
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .padding(end = 16.dp)
                            .clip(CircleShape)
                            .background(VipColors.SurfaceGlassStrong)
                    ) {
                        Icon(Icons.Filled.Lock, contentDescription = "Buka kunci", tint = VipColors.TextPrimary)
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color(0x66000000))
                    ) {
                        // Top bar
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .align(Alignment.TopCenter)
                                .padding(horizontal = 6.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(onClick = {
                                if (playerState.isFullscreen) controller.setFullscreen(false)
                                else controller.setExpanded(false)
                            }) {
                                Icon(Icons.Filled.KeyboardArrowDown, null, tint = VipColors.TextPrimary)
                            }
                            Row {
                                IconButton(onClick = { controller.toggleCaptions() }) {
                                    Icon(
                                        Icons.Filled.ClosedCaption,
                                        null,
                                        tint = if (playerState.captionsEnabled) VipColors.TextPrimary else VipColors.TextTertiary
                                    )
                                }
                                IconButton(onClick = { showSpeedDialog = true }) {
                                    Icon(Icons.Filled.Speed, null, tint = VipColors.TextPrimary)
                                }
                                IconButton(onClick = { showQualityDialog = true }) {
                                    Icon(Icons.Filled.Settings, null, tint = VipColors.TextPrimary)
                                }
                                IconButton(onClick = { controller.toggleLock() }) {
                                    Icon(Icons.Filled.LockOpen, null, tint = VipColors.TextPrimary)
                                }
                            }
                        }

                        // Center controls
                        Row(
                            modifier = Modifier.align(Alignment.Center),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(18.dp)
                        ) {
                            IconButton(onClick = { controller.playPrevious() }) {
                                Icon(Icons.Filled.SkipPrevious, null, tint = VipColors.TextPrimary, modifier = Modifier.size(28.dp))
                            }
                            IconButton(onClick = { controller.seekRelative(-10_000L) }) {
                                Icon(Icons.Filled.Replay10, null, tint = VipColors.TextPrimary, modifier = Modifier.size(28.dp))
                            }
                            Box(
                                modifier = Modifier
                                    .size(52.dp)
                                    .clip(CircleShape)
                                    .background(VipColors.SurfaceGlassStrong)
                                    .border(1.dp, VipColors.BorderHairline, CircleShape)
                                    .clickable { controller.togglePlayPause() },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (playerState.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                    contentDescription = null,
                                    tint = VipColors.TextPrimary,
                                    modifier = Modifier.size(30.dp)
                                )
                            }
                            IconButton(onClick = { controller.seekRelative(10_000L) }) {
                                Icon(Icons.Filled.Forward10, null, tint = VipColors.TextPrimary, modifier = Modifier.size(28.dp))
                            }
                            IconButton(onClick = { controller.playNext() }) {
                                Icon(Icons.Filled.SkipNext, null, tint = VipColors.TextPrimary, modifier = Modifier.size(28.dp))
                            }
                        }

                        // Bottom seekbar + timestamp + fullscreen
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .align(Alignment.BottomCenter)
                                .padding(horizontal = 12.dp, vertical = 4.dp)
                        ) {
                            val dur = playerState.durationMs.coerceAtLeast(1L)
                            Box(modifier = Modifier.fillMaxWidth()) {
                                // Indikator SponsorBlock pada seekbar
                                if (playerState.sponsorSegments.isNotEmpty()) {
                                    Canvas(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(4.dp)
                                            .align(Alignment.Center)
                                            .padding(horizontal = 8.dp)
                                    ) {
                                        playerState.sponsorSegments.forEach { seg ->
                                            val sx = (seg.startMs.toFloat() / dur).coerceIn(0f, 1f) * size.width
                                            val ex = (seg.endMs.toFloat() / dur).coerceIn(0f, 1f) * size.width
                                            drawLine(
                                                color = if (seg.category == "sponsor") VipColors.SponsorSegment else VipColors.IntroSegment,
                                                start = Offset(sx, size.height / 2f),
                                                end = Offset(ex, size.height / 2f),
                                                strokeWidth = 8f
                                            )
                                        }
                                    }
                                }
                                Slider(
                                    value = playerState.currentPositionMs.toFloat().coerceIn(0f, dur.toFloat()),
                                    onValueChange = { controller.seekTo(it.toLong()) },
                                    valueRange = 0f..dur.toFloat(),
                                    colors = SliderDefaults.colors(
                                        thumbColor = VipColors.AccentNeutral,
                                        activeTrackColor = VipColors.AccentNeutral,
                                        inactiveTrackColor = Color(0x40FFFFFF)
                                    ),
                                    modifier = Modifier.height(26.dp)
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "${Formatters.formatDuration(playerState.currentPositionMs)} / ${Formatters.formatDuration(dur)}",
                                    style = TabularNumberStyle.copy(color = VipColors.TextPrimary, fontSize = 11.sp)
                                )
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(onClick = { controller.cycleRepeatMode() }, modifier = Modifier.size(32.dp)) {
                                        Icon(
                                            imageVector = if (playerState.repeatMode == RepeatMode.ONE) Icons.Filled.RepeatOne else Icons.Filled.Repeat,
                                            contentDescription = "Ulangi",
                                            tint = if (playerState.repeatMode == RepeatMode.OFF) VipColors.TextTertiary else VipColors.TextPrimary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    IconButton(onClick = { controller.setFullscreen(!playerState.isFullscreen) }, modifier = Modifier.size(32.dp)) {
                                        Icon(
                                            imageVector = if (playerState.isFullscreen) Icons.Filled.FullscreenExit else Icons.Filled.Fullscreen,
                                            contentDescription = "Fullscreen",
                                            tint = VipColors.TextPrimary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Detail Video & Action Pills (Portrait)
        if (!playerState.isFullscreen && details != null) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                        Text(
                            text = details.title,
                            color = VipColors.TextPrimary,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                            lineHeight = 22.sp
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "${Formatters.formatCount(details.viewCount)} tayangan",
                            style = TabularNumberStyle.copy(color = VipColors.TextSecondary, fontSize = 12.sp)
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = details.channelName,
                                color = VipColors.TextPrimary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(if (isSubscribed) VipColors.SurfaceElevated else VipColors.TextPrimary)
                                    .border(1.dp, VipColors.BorderHairline, CircleShape)
                                    .clickable {
                                        scope.launch {
                                            if (isSubscribed) {
                                                container.dao.removeSubscription(details.channelUrl)
                                            } else {
                                                container.dao.upsertSubscription(
                                                    SubscriptionEntity(
                                                        channelUrl = details.channelUrl,
                                                        channelName = details.channelName,
                                                        avatarUrl = details.channelAvatarUrl
                                                    )
                                                )
                                            }
                                        }
                                    }
                                    .padding(horizontal = 14.dp, vertical = 7.dp)
                            ) {
                                Text(
                                    text = if (isSubscribed) "Mengikuti" else "Langganan",
                                    color = if (isSubscribed) VipColors.TextPrimary else VipColors.BgObsidian,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            GlassIconPill(Icons.Filled.ThumbUp, Formatters.formatCount(details.likeCount)) {}
                            GlassIconPill(
                                Icons.Filled.ThumbDown,
                                if (playerState.estimatedDislikes > 0) Formatters.formatCount(playerState.estimatedDislikes) else "—"
                            ) {}
                            GlassIconPill(
                                Icons.Filled.Headphones,
                                if (playerState.audioOnlyMode) "Mode Video" else "Mode Musik",
                                active = playerState.audioOnlyMode
                            ) {
                                controller.toggleAudioOnly()
                            }
                            GlassIconPill(Icons.Filled.Download, "Unduh") {
                                showDownloadDialog = true
                            }
                            GlassIconPill(Icons.Filled.BookmarkAdd, "Tonton Nanti") {
                                scope.launch {
                                    container.dao.upsertWatchLater(
                                        WatchLaterEntity(
                                            videoId = details.videoId,
                                            title = details.title,
                                            channelName = details.channelName,
                                            channelUrl = details.channelUrl,
                                            thumbnailUrl = details.thumbnailUrl,
                                            durationSec = details.durationSec
                                        )
                                    )
                                    Toast.makeText(context, "Disimpan ke Tonton Nanti", Toast.LENGTH_SHORT).show()
                                }
                            }
                            GlassIconPill(Icons.Filled.AutoAwesome, "Ringkas AI") {
                                showAiDialog = true
                                val key = container.prefs.geminiApiKey
                                if (key.isNotBlank()) {
                                    aiLoading = true
                                    aiSummaryText = ""
                                    scope.launch {
                                        container.geminiSummaryClient.summarize(
                                            apiKey = key,
                                            title = details.title,
                                            description = details.description,
                                            videoUrl = Formatters.canonicalWatchUrl(details.videoId)
                                        ).onSuccess {
                                            aiSummaryText = it
                                        }.onFailure {
                                            aiSummaryText = "Gagal meringkas: ${it.message}"
                                        }
                                        aiLoading = false
                                    }
                                } else {
                                    aiSummaryText = "API Key Gemini belum diatur di menu Koleksi. Tekan tombol di bawah untuk langsung membahas video di Gemini Web/App."
                                }
                            }
                            GlassIconPill(Icons.Filled.AutoAwesome, "Tanya Gemini") {
                                val url = Formatters.canonicalWatchUrl(details.videoId)
                                val encoded = Uri.encode("Bahas dan ringkas video YouTube ini: $url")
                                context.startActivity(
                                    Intent(Intent.ACTION_VIEW, Uri.parse("https://gemini.google.com/app?q=$encoded"))
                                )
                            }
                            GlassIconPill(Icons.Filled.Share, "Bagikan") {
                                val share = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, Formatters.canonicalWatchUrl(details.videoId))
                                }
                                context.startActivity(Intent.createChooser(share, "Bagikan Video"))
                            }
                        }
                    }
                }

                items(details.relatedVideos, key = { it.videoId }) { rel ->
                    VideoFeedCard(
                        item = rel,
                        onClick = { controller.playVideo(rel, expand = true) }
                    )
                }
            }
        }
    }

    if (showQualityDialog) {
        AlertDialog(
            onDismissRequest = { showQualityDialog = false },
            containerColor = VipColors.SurfaceElevated,
            title = { Text("Pilih Kualitas Video", color = VipColors.TextPrimary) },
            text = {
                Column {
                    listOf(360, 480, 720, 1080).forEach { h ->
                        Text(
                            text = "${h}p" + if (h == playerState.selectedQualityHeight) "  ✓" else "",
                            color = VipColors.TextPrimary,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    controller.setQuality(h)
                                    showQualityDialog = false
                                }
                                .padding(vertical = 10.dp)
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showQualityDialog = false }) {
                    Text("Tutup", color = VipColors.TextSecondary)
                }
            }
        )
    }

    if (showSpeedDialog) {
        AlertDialog(
            onDismissRequest = { showSpeedDialog = false },
            containerColor = VipColors.SurfaceElevated,
            title = { Text("Kecepatan Putar", color = VipColors.TextPrimary) },
            text = {
                Column {
                    listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 1.75f, 2.0f).forEach { sp ->
                        Text(
                            text = "${sp}x" + if (sp == playerState.playbackSpeed) "  ✓" else "",
                            style = TabularNumberStyle.copy(color = VipColors.TextPrimary),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    controller.setSpeed(sp)
                                    showSpeedDialog = false
                                }
                                .padding(vertical = 8.dp)
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showSpeedDialog = false }) {
                    Text("Tutup", color = VipColors.TextSecondary)
                }
            }
        )
    }

    if (showDownloadDialog && details != null) {
        AlertDialog(
            onDismissRequest = { showDownloadDialog = false },
            containerColor = VipColors.SurfaceElevated,
            title = { Text("Unduh Media", color = VipColors.TextPrimary) },
            text = {
                Column {
                    val muxedVideo = details.videoOptions.firstOrNull { !it.isVideoOnly }
                    val bestAudio = details.audioOptions.firstOrNull()
                    if (muxedVideo != null) {
                        Text(
                            text = "Video MP4 (${muxedVideo.label})",
                            color = VipColors.TextPrimary,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    DownloadWorker.enqueue(
                                        context, details.videoId, details.title,
                                        details.channelName, muxedVideo.url, isAudio = false
                                    )
                                    Toast.makeText(context, "Unduhan video dimulai", Toast.LENGTH_SHORT).show()
                                    showDownloadDialog = false
                                }
                                .padding(vertical = 10.dp)
                        )
                    }
                    if (bestAudio != null) {
                        Text(
                            text = "Audio M4A (${bestAudio.bitrate} kbps)",
                            color = VipColors.TextPrimary,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    DownloadWorker.enqueue(
                                        context, details.videoId, details.title,
                                        details.channelName, bestAudio.url, isAudio = true
                                    )
                                    Toast.makeText(context, "Unduhan audio dimulai", Toast.LENGTH_SHORT).show()
                                    showDownloadDialog = false
                                }
                                .padding(vertical = 10.dp)
                        )
                    }
                    if (muxedVideo == null && bestAudio == null) {
                        Text("Stream unduhan langsung tidak tersedia.", color = VipColors.TextSecondary, fontSize = 12.sp)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showDownloadDialog = false }) {
                    Text("Batal", color = VipColors.TextSecondary)
                }
            }
        )
    }

    if (showAiDialog && details != null) {
        AlertDialog(
            onDismissRequest = { showAiDialog = false },
            containerColor = VipColors.SurfaceElevated,
            title = { Text("Ringkas AI", color = VipColors.TextPrimary) },
            text = {
                if (aiLoading) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(color = VipColors.AccentNeutral, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(10.dp))
                        Text("Meringkas video...", color = VipColors.TextSecondary, fontSize = 13.sp)
                    }
                } else {
                    Text(aiSummaryText, color = VipColors.TextPrimary, fontSize = 13.sp, lineHeight = 19.sp)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val url = Formatters.canonicalWatchUrl(details.videoId)
                    val encoded = Uri.encode("Ringkas video YouTube ini dalam 5 poin: $url")
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://gemini.google.com/app?q=$encoded")))
                }) {
                    Text("Buka Gemini", color = VipColors.TextPrimary)
                }
            },
            dismissButton = {
                TextButton(onClick = { showAiDialog = false }) {
                    Text("Tutup", color = VipColors.TextSecondary)
                }
            }
        )
    }
}

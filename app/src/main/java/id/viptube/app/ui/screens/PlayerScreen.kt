package id.viptube.app.ui.screens

import android.app.Activity
import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.media.AudioManager
import android.net.Uri
import android.os.Environment
import android.view.LayoutInflater
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.Player
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import id.viptube.app.R
import id.viptube.app.data.*
import id.viptube.app.ui.components.VideoCard
import id.viptube.app.ui.theme.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun PlayerScreen(
    player: Player,
    detail: VideoDetail?,
    activeStreamLabel: String,
    queue: List<VideoItem>,
    playlists: List<LocalPlaylist>,
    isPlaying: Boolean,
    isMusicMode: Boolean,
    isRepeatOne: Boolean,
    isFullscreen: Boolean,
    isLoading: Boolean,
    errorMsg: String?,
    isSubscribed: Boolean,
    isWatchLater: Boolean,
    sponsorBlockEnabled: Boolean,
    onToggleFullscreen: () -> Unit,
    onToggleMusicMode: () -> Unit,
    onToggleRepeat: () -> Unit,
    onPrevTrack: () -> Unit,
    onNextTrack: () -> Unit,
    onAddToQueue: (VideoItem) -> Unit,
    onRemoveFromQueue: (VideoItem) -> Unit,
    onCreatePlaylistAndAdd: (String, VideoItem) -> Unit,
    onToggleVideoInPlaylist: (String, VideoItem) -> Unit,
    onSelectStream: (StreamOption) -> Unit,
    onSelectSubtitle: (SubtitleOption?) -> Unit,
    onToggleSubscribe: (ChannelSub) -> Unit,
    onToggleWatchLater: (VideoItem) -> Unit,
    onRelatedClick: (VideoItem) -> Unit,
    onMinimize: () -> Unit,
    onEnterPip: () -> Unit,
    onRetry: () -> Unit
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val scope = rememberCoroutineScope()

    var showQualityDialog by remember { mutableStateOf(false) }
    var showSpeedDialog by remember { mutableStateOf(false) }
    var showSubtitleDialog by remember { mutableStateOf(false) }
    var showQueueDialog by remember { mutableStateOf(false) }
    var showPlaylistDialog by remember { mutableStateOf(false) }
    var showAiDialog by remember { mutableStateOf(false) }
    var aiSummaryText by remember { mutableStateOf("") }
    var isAiLoading by remember { mutableStateOf(false) }
    var newPlaylistName by remember { mutableStateOf("") }

    var currentSpeed by remember { mutableFloatStateOf(1f) }
    var activeSubtitleLabel by remember { mutableStateOf("Off") }
    var expandDesc by remember { mutableStateOf(false) }
    var isTouchLocked by remember { mutableStateOf(false) }
    var showControls by remember { mutableStateOf(true) }
    var skippedBadge by remember { mutableStateOf<String?>(null) }

    // Auto-hide controls after 3.5s while playing
    LaunchedEffect(showControls, isPlaying, isTouchLocked) {
        if (showControls && isPlaying && !isTouchLocked) {
            delay(3500)
            showControls = false
        }
    }

    // SponsorBlock auto-skip loop
    LaunchedEffect(player, detail, sponsorBlockEnabled) {
        if (!sponsorBlockEnabled || detail == null || detail.sponsorSegments.isEmpty()) return@LaunchedEffect
        while (true) {
            delay(700)
            val posSec = player.currentPosition / 1000.0
            val hit = detail.sponsorSegments.firstOrNull { posSec >= it.startSec && posSec < it.endSec - 0.5 }
            if (hit != null) {
                player.seekTo((hit.endSec * 1000).toLong())
                skippedBadge = "Melewati ${hit.category}"
                delay(1800)
                skippedBadge = null
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize().background(VtBackground)) {
        if (isMusicMode && !isFullscreen) {
            MusicPlayerHeader(
                player = player,
                detail = detail,
                isPlaying = isPlaying,
                isRepeatOne = isRepeatOne,
                queueCount = queue.size,
                onOpenQueue = { showQueueDialog = true },
                onTogglePlay = { if (player.isPlaying) player.pause() else player.play() },
                onPrev = onPrevTrack,
                onNext = onNextTrack,
                onToggleRepeat = onToggleRepeat,
                onSwitchToVideo = onToggleMusicMode,
                onMinimize = onMinimize
            )
        } else {
            val videoBoxModifier = if (isFullscreen) {
                Modifier.fillMaxSize().background(Color.Black)
            } else {
                Modifier.fillMaxWidth().aspectRatio(16f / 9f).background(Color.Black)
            }

            Box(modifier = videoBoxModifier) {
                // Direct in-process ExoPlayer + XML TextureView -> 100% visible video!
                AndroidView(
                    factory = { ctx ->
                        (LayoutInflater.from(ctx).inflate(R.layout.player_texture_view, null, false) as PlayerView).apply {
                            this.player = player
                            this.useController = false
                        }
                    },
                    update = { view ->
                        if (view.player != player) view.player = player
                    },
                    modifier = Modifier
                        .fillMaxSize()
                        .clickable { if (!isTouchLocked) showControls = !showControls }
                )

                // Clean Compose Controls Overlay (ZERO touch conflicts with seekbar!)
                if (showControls && !isTouchLocked) {
                    VideoControlsOverlay(
                        player = player,
                        isPlaying = isPlaying,
                        isFullscreen = isFullscreen,
                        streamBadge = activeStreamLabel,
                        onMinimize = {
                            if (isFullscreen) onToggleFullscreen() else onMinimize()
                        },
                        onTogglePlay = { if (player.isPlaying) player.pause() else player.play() },
                        onRewind = { player.seekTo((player.currentPosition - 10_000L).coerceAtLeast(0L)) },
                        onForward = { player.seekTo(player.currentPosition + 10_000L) },
                        onToggleFullscreen = onToggleFullscreen,
                        onLock = { isTouchLocked = true; showControls = false }
                    )
                }

                // Touch Lock unlock button
                if (isTouchLocked) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(12.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(VtAccentRed)
                            .clickable { isTouchLocked = false; showControls = true }
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Lock, contentDescription = "Buka Kunci", tint = Color.White, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Buka Kunci", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                if (skippedBadge != null) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 12.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(VtSponsorGreen)
                            .padding(horizontal = 12.dp, vertical = 5.dp)
                    ) {
                        Text(skippedBadge ?: "", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        if (!isFullscreen) {
            when {
                isLoading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = VtAccentRed)
                }
                errorMsg != null -> Column(
                    modifier = Modifier.fillMaxSize().padding(24.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(errorMsg, color = VtTextSecondary)
                    Spacer(Modifier.height(10.dp))
                    Button(onClick = onRetry, colors = ButtonDefaults.buttonColors(containerColor = VtAccentRed)) {
                        Text("Coba Lagi")
                    }
                }
                detail != null -> {
                    val video = detail.video
                    LazyColumn(modifier = Modifier.fillMaxSize()) {
                        item {
                            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
                                if (!isMusicMode) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(Color(0x2830D158))
                                                .border(0.75.dp, Color(0x4030D158), RoundedCornerShape(12.dp))
                                                .padding(horizontal = 10.dp, vertical = 4.dp)
                                        ) {
                                            Text(
                                                "Tanpa Iklan • $activeStreamLabel",
                                                color = VtSponsorGreen,
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                    }
                                    Spacer(Modifier.height(8.dp))
                                    Text(
                                        text = video.title,
                                        color = VtTextPrimary,
                                        fontSize = 18.sp,
                                        fontWeight = FontWeight.Bold,
                                        lineHeight = 23.sp
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = listOf(formatViews(video.viewCount), formatUploadDate(video.uploadDate))
                                            .filter { it.isNotBlank() }.joinToString(" • "),
                                        color = VtTextSecondary,
                                        fontSize = 12.sp,
                                        modifier = Modifier.clickable { expandDesc = !expandDesc }
                                    )
                                    if (expandDesc && detail.description.isNotBlank()) {
                                        Spacer(Modifier.height(8.dp))
                                        Text(detail.description, color = VtTextSecondary, fontSize = 13.sp, maxLines = 10, overflow = TextOverflow.Ellipsis)
                                    }
                                    Spacer(Modifier.height(12.dp))
                                }

                                // Frosted Glass Channel Card
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(20.dp))
                                        .background(VtSurface)
                                        .border(0.75.dp, VtGlassBorder, RoundedCornerShape(20.dp))
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    AsyncImage(
                                        model = video.uploaderAvatar,
                                        contentDescription = video.uploaderName,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.size(38.dp).clip(CircleShape).background(VtChip)
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Text(
                                        video.uploaderName,
                                        color = VtTextPrimary,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.weight(1f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Button(
                                        onClick = {
                                            onToggleSubscribe(ChannelSub(video.uploaderName, video.uploaderUrl, video.uploaderAvatar))
                                        },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = if (isSubscribed) VtChip else Color.White,
                                            contentColor = if (isSubscribed) Color.White else Color.Black
                                        ),
                                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                                        shape = RoundedCornerShape(20.dp)
                                    ) {
                                        Text(if (isSubscribed) "Disubscribe" else "Subscribe", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                    }
                                }
                                Spacer(Modifier.height(10.dp))

                                // Action Pills (including Ringkas AI & Tanya Gemini!)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    ActionPill(
                                        icon = Icons.Rounded.AutoAwesome,
                                        label = "Ringkas AI",
                                        highlighted = true
                                    ) {
                                        showAiDialog = true
                                        isAiLoading = true
                                        aiSummaryText = ""
                                        scope.launch {
                                            aiSummaryText = ExternalApis.summarizeVideoWithFreeAi(detail)
                                            isAiLoading = false
                                        }
                                    }
                                    ActionPill(Icons.Rounded.Share, "Tanya Gemini") {
                                        shareToGemini(context, video.title, video.url)
                                    }
                                    ActionPill(
                                        icon = if (isMusicMode) Icons.Rounded.Videocam else Icons.Rounded.MusicNote,
                                        label = if (isMusicMode) "Mode Video" else "Mode Musik",
                                        highlighted = isMusicMode
                                    ) { onToggleMusicMode() }
                                    ActionPill(Icons.Rounded.QueueMusic, "Antrean (${queue.size})") { showQueueDialog = true }
                                    ActionPill(Icons.Rounded.PlaylistAdd, "Playlist") { showPlaylistDialog = true }
                                    ActionPill(Icons.Rounded.ClosedCaption, "CC: $activeSubtitleLabel") { showSubtitleDialog = true }
                                    ActionPill(Icons.Rounded.HighQuality, "Kualitas") { showQualityDialog = true }
                                    ActionPill(Icons.Rounded.Speed, "${currentSpeed}x") { showSpeedDialog = true }
                                    ActionPill(Icons.Rounded.PictureInPictureAlt, "PiP") { onEnterPip() }
                                    ActionPill(Icons.Rounded.ThumbUp, formatCompactCount(detail.likeCount)) {}
                                    ActionPill(Icons.Rounded.ThumbDown, detail.dislikeCount?.let { formatCompactCount(it) } ?: "Dislike") {}
                                    ActionPill(Icons.Rounded.WatchLater, if (isWatchLater) "Tersimpan" else "Nanti") { onToggleWatchLater(video) }
                                    ActionPill(Icons.Rounded.Download, "Unduh") {
                                        val stream = if (isMusicMode) {
                                            detail.streams.firstOrNull { it.isAudioOnly } ?: detail.streams.firstOrNull()
                                        } else {
                                            detail.streams.firstOrNull { !it.isAudioOnly && !it.isVideoOnly } ?: detail.streams.firstOrNull()
                                        }
                                        if (stream != null) enqueueDownload(context, video.title, stream.url, stream.isAudioOnly)
                                        else Toast.makeText(context, "Stream unduhan tidak tersedia", Toast.LENGTH_SHORT).show()
                                    }
                                }

                                if (detail.comments.isNotEmpty() && !isMusicMode) {
                                    Spacer(Modifier.height(12.dp))
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(20.dp))
                                            .background(VtSurface)
                                            .border(0.75.dp, VtGlassBorder, RoundedCornerShape(20.dp))
                                            .padding(14.dp)
                                    ) {
                                        Text("Komentar (${detail.comments.size})", color = VtTextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                        Spacer(Modifier.height(6.dp))
                                        val first = detail.comments.first()
                                        Text("${first.author}: ${first.text}", color = VtTextSecondary, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                                Spacer(Modifier.height(14.dp))
                                Text(if (isMusicMode) "Antrean Berikutnya" else "Video Terkait", color = VtTextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }

                        items(detail.relatedVideos, key = { it.url }) { rel ->
                            Column {
                                VideoCard(video = rel, onClick = { onRelatedClick(rel) })
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).offset(y = (-6).dp),
                                    horizontalArrangement = Arrangement.End
                                ) {
                                    TextButton(onClick = {
                                        onAddToQueue(rel)
                                        Toast.makeText(context, "Ditambahkan ke Antrean", Toast.LENGTH_SHORT).show()
                                    }) {
                                        Icon(Icons.Rounded.AddToQueue, contentDescription = null, tint = VtSponsorGreen, modifier = Modifier.size(15.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("+ Antrean", color = VtSponsorGreen, fontSize = 12.sp)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // AI Summary dialog (zero API key!)
    if (showAiDialog && detail != null) {
        AlertDialog(
            onDismissRequest = { showAiDialog = false },
            containerColor = VtGlassSolid,
            title = { Text("Ringkas AI Instan", color = VtTextPrimary) },
            text = {
                if (isAiLoading) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(color = VtSponsorGreen, modifier = Modifier.size(22.dp))
                        Spacer(Modifier.width(12.dp))
                        Text("Sedang meringkas video...", color = VtTextSecondary, fontSize = 13.sp)
                    }
                } else {
                    Text(aiSummaryText, color = VtTextPrimary, fontSize = 13.sp, lineHeight = 20.sp)
                }
            },
            confirmButton = {
                TextButton(onClick = { shareToGemini(context, detail.video.title, detail.video.url) }) {
                    Text("Tanya Gemini", color = VtSponsorGreen)
                }
            },
            dismissButton = {
                TextButton(onClick = { showAiDialog = false }) { Text("Tutup", color = VtTextSecondary) }
            }
        )
    }

    if (showQualityDialog && detail != null) {
        AlertDialog(
            onDismissRequest = { showQualityDialog = false },
            containerColor = VtGlassSolid,
            title = { Text("Pilih Kualitas / Mode", color = VtTextPrimary) },
            text = {
                Column {
                    detail.streams.forEach { opt ->
                        Text(
                            text = opt.label,
                            color = if (opt.label == activeStreamLabel) VtSponsorGreen else VtTextPrimary,
                            modifier = Modifier.fillMaxWidth().clickable {
                                onSelectStream(opt)
                                showQualityDialog = false
                            }.padding(vertical = 12.dp)
                        )
                    }
                }
            },
            confirmButton = {}
        )
    }

    if (showSubtitleDialog && detail != null) {
        AlertDialog(
            onDismissRequest = { showSubtitleDialog = false },
            containerColor = VtGlassSolid,
            title = { Text("Subtitle / CC", color = VtTextPrimary) },
            text = {
                Column {
                    Text(
                        "Matikan Subtitle",
                        color = if (activeSubtitleLabel == "Off") VtAccentRed else VtTextPrimary,
                        modifier = Modifier.fillMaxWidth().clickable {
                            activeSubtitleLabel = "Off"
                            onSelectSubtitle(null)
                            showSubtitleDialog = false
                        }.padding(vertical = 10.dp)
                    )
                    if (detail.subtitles.isEmpty()) {
                        Text("Video ini belum menyediakan subtitle.", color = VtTextSecondary, fontSize = 13.sp, modifier = Modifier.padding(vertical = 8.dp))
                    } else {
                        detail.subtitles.forEach { sub ->
                            Text(
                                text = sub.label,
                                color = if (activeSubtitleLabel == sub.languageCode) VtAccentRed else VtTextPrimary,
                                modifier = Modifier.fillMaxWidth().clickable {
                                    activeSubtitleLabel = sub.languageCode.uppercase()
                                    onSelectSubtitle(sub)
                                    showSubtitleDialog = false
                                }.padding(vertical = 10.dp)
                            )
                        }
                    }
                }
            },
            confirmButton = {}
        )
    }

    if (showQueueDialog) {
        AlertDialog(
            onDismissRequest = { showQueueDialog = false },
            containerColor = VtGlassSolid,
            title = { Text("Antrean Putar (${queue.size})", color = VtTextPrimary) },
            text = {
                if (queue.isEmpty()) {
                    Text("Antrean masih kosong. Ketuk '+ Antrean' pada video terkait.", color = VtTextSecondary, fontSize = 13.sp)
                } else {
                    Column(modifier = Modifier.heightIn(max = 320.dp)) {
                        queue.forEach { q ->
                            Row(
                                modifier = Modifier.fillMaxWidth().clickable {
                                    onRelatedClick(q)
                                    showQueueDialog = false
                                }.padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(q.title, color = VtTextPrimary, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                IconButton(onClick = { onRemoveFromQueue(q) }, modifier = Modifier.size(30.dp)) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Hapus", tint = VtTextSecondary, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showQueueDialog = false }) { Text("Tutup", color = VtAccentRed) }
            }
        )
    }

    if (showPlaylistDialog && detail != null) {
        val currentVideo = detail.video
        AlertDialog(
            onDismissRequest = { showPlaylistDialog = false },
            containerColor = VtGlassSolid,
            title = { Text("Simpan ke Playlist Lokal", color = VtTextPrimary) },
            text = {
                Column {
                    OutlinedTextField(
                        value = newPlaylistName,
                        onValueChange = { newPlaylistName = it },
                        placeholder = { Text("Nama playlist baru (mis. Musik Santai)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(6.dp))
                    Button(
                        onClick = {
                            if (newPlaylistName.isNotBlank()) {
                                onCreatePlaylistAndAdd(newPlaylistName.trim(), currentVideo)
                                newPlaylistName = ""
                                Toast.makeText(context, "Playlist dibuat & video disimpan", Toast.LENGTH_SHORT).show()
                                showPlaylistDialog = false
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = VtAccentRed),
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("+ Buat Playlist Baru") }
                    Spacer(Modifier.height(8.dp))
                    playlists.forEach { pl ->
                        val inside = pl.videos.any { it.url == currentVideo.url }
                        Row(
                            modifier = Modifier.fillMaxWidth().clickable {
                                onToggleVideoInPlaylist(pl.id, currentVideo)
                                Toast.makeText(context, if (inside) "Dihapus dari ${pl.name}" else "Disimpan ke ${pl.name}", Toast.LENGTH_SHORT).show()
                            }.padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(if (inside) Icons.Rounded.CheckCircle else Icons.Rounded.PlaylistPlay, contentDescription = null, tint = if (inside) VtSponsorGreen else VtTextSecondary)
                            Spacer(Modifier.width(8.dp))
                            Text("${pl.name} (${pl.videos.size})", color = VtTextPrimary, fontSize = 14.sp)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showPlaylistDialog = false }) { Text("Selesai", color = VtTextSecondary) }
            }
        )
    }

    if (showSpeedDialog) {
        val speeds = listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f)
        AlertDialog(
            onDismissRequest = { showSpeedDialog = false },
            containerColor = VtGlassSolid,
            title = { Text("Kecepatan Putar", color = VtTextPrimary) },
            text = {
                Column {
                    speeds.forEach { sp ->
                        Text(
                            text = "${sp}x",
                            color = if (sp == currentSpeed) VtAccentRed else VtTextPrimary,
                            modifier = Modifier.fillMaxWidth().clickable {
                                currentSpeed = sp
                                player.setPlaybackSpeed(sp)
                                showSpeedDialog = false
                            }.padding(vertical = 10.dp)
                        )
                    }
                }
            },
            confirmButton = {}
        )
    }
}

@Composable
private fun VideoControlsOverlay(
    player: Player,
    isPlaying: Boolean,
    isFullscreen: Boolean,
    streamBadge: String,
    onMinimize: () -> Unit,
    onTogglePlay: () -> Unit,
    onRewind: () -> Unit,
    onForward: () -> Unit,
    onToggleFullscreen: () -> Unit,
    onLock: () -> Unit
) {
    var positionMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(1L) }
    var isDragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(player) {
        while (true) {
            if (!isDragging) {
                positionMs = player.currentPosition.coerceAtLeast(0L)
            }
            val d = player.duration
            if (d > 0L) durationMs = d
            delay(350)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0x66000000))
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // Top bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(onClick = onMinimize, modifier = Modifier.size(34.dp)) {
                Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Minimize", tint = Color.White)
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (streamBadge.isNotBlank()) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0xAA000000))
                            .padding(horizontal = 7.dp, vertical = 2.dp)
                    ) {
                        Text(streamBadge, color = VtSponsorGreen, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                }
                IconButton(onClick = onLock, modifier = Modifier.size(34.dp)) {
                    Icon(Icons.Rounded.LockOpen, contentDescription = "Kunci Layar", tint = Color.White, modifier = Modifier.size(18.dp))
                }
            }
        }

        // Center controls: -10s | Play/Pause | +10s
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onRewind, modifier = Modifier.size(46.dp)) {
                Icon(Icons.Rounded.Replay10, contentDescription = "-10 dtk", tint = Color.White, modifier = Modifier.size(32.dp))
            }
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(Color(0xAA000000))
                    .border(1.dp, Color(0x55FFFFFF), CircleShape)
                    .clickable { onTogglePlay() },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = "Putar/Jeda",
                    tint = Color.White,
                    modifier = Modifier.size(32.dp)
                )
            }
            IconButton(onClick = onForward, modifier = Modifier.size(46.dp)) {
                Icon(Icons.Rounded.Forward10, contentDescription = "+10 dtk", tint = Color.White, modifier = Modifier.size(32.dp))
            }
        }

        // Bottom smooth draggable Seekbar + Fullscreen/Rotate button!
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val shownMs = if (isDragging) (dragFraction * durationMs).toLong() else positionMs
            Text(formatDuration(shownMs / 1000), color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Medium)
            Slider(
                value = if (isDragging) dragFraction else (positionMs.toFloat() / durationMs.coerceAtLeast(1L).toFloat()).coerceIn(0f, 1f),
                onValueChange = { f ->
                    isDragging = true
                    dragFraction = f
                },
                onValueChangeFinished = {
                    val targetMs = (dragFraction * durationMs).toLong()
                    player.seekTo(targetMs)
                    positionMs = targetMs
                    isDragging = false
                },
                colors = SliderDefaults.colors(
                    thumbColor = VtAccentRed,
                    activeTrackColor = VtAccentRed,
                    inactiveTrackColor = Color(0x66FFFFFF)
                ),
                modifier = Modifier.weight(1f).padding(horizontal = 6.dp).height(26.dp)
            )
            Text(formatDuration(durationMs / 1000), color = Color.White, fontSize = 11.sp)
            IconButton(onClick = onToggleFullscreen, modifier = Modifier.size(34.dp)) {
                Icon(
                    imageVector = if (isFullscreen) Icons.Rounded.FullscreenExit else Icons.Rounded.Fullscreen,
                    contentDescription = "Rotasi Fullscreen",
                    tint = Color.White,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}

@Composable
private fun MusicPlayerHeader(
    player: Player,
    detail: VideoDetail?,
    isPlaying: Boolean,
    isRepeatOne: Boolean,
    queueCount: Int,
    onOpenQueue: () -> Unit,
    onTogglePlay: () -> Unit,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onToggleRepeat: () -> Unit,
    onSwitchToVideo: () -> Unit,
    onMinimize: () -> Unit
) {
    var positionMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(1L) }
    LaunchedEffect(player) {
        while (true) {
            positionMs = player.currentPosition.coerceAtLeast(0L)
            val d = player.duration
            if (d > 0) durationMs = d
            delay(400)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(Brush.verticalGradient(listOf(Color(0xFF1F161D), VtBackground)))
            .padding(horizontal = 20.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Box(
                modifier = Modifier.size(36.dp).clip(CircleShape).background(VtSurface).border(0.75.dp, VtGlassBorder, CircleShape).clickable { onMinimize() },
                contentAlignment = Alignment.Center
            ) { Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Minimize", tint = VtTextPrimary) }
            Text("Mode Musik • Latar Belakang", color = VtSponsorGreen, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            Box(
                modifier = Modifier.size(36.dp).clip(CircleShape).background(VtSurface).border(0.75.dp, VtGlassBorder, CircleShape).clickable { onOpenQueue() },
                contentAlignment = Alignment.Center
            ) { Icon(Icons.Rounded.QueueMusic, contentDescription = "Antrean ($queueCount)", tint = VtTextPrimary, modifier = Modifier.size(18.dp)) }
        }
        Spacer(Modifier.height(14.dp))
        AsyncImage(
            model = detail?.video?.thumbnailUrl ?: "",
            contentDescription = detail?.video?.title ?: "",
            contentScale = ContentScale.Crop,
            modifier = Modifier.size(210.dp).clip(RoundedCornerShape(24.dp)).border(1.dp, VtGlassBorder, RoundedCornerShape(24.dp)).background(VtChip)
        )
        Spacer(Modifier.height(14.dp))
        Text(detail?.video?.title ?: "Memuat...", color = VtTextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
        Spacer(Modifier.height(4.dp))
        Text(detail?.video?.uploaderName ?: "", color = VtTextSecondary, fontSize = 13.sp, maxLines = 1)
        Spacer(Modifier.height(10.dp))
        Slider(
            value = (positionMs.toFloat() / durationMs.coerceAtLeast(1L).toFloat()).coerceIn(0f, 1f),
            onValueChange = { frac -> player.seekTo((frac * durationMs).toLong()) },
            colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = VtAccentRed, inactiveTrackColor = VtChip),
            modifier = Modifier.fillMaxWidth()
        )
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(formatDuration(positionMs / 1000), color = VtTextSecondary, fontSize = 11.sp)
            Text(formatDuration(durationMs / 1000), color = VtTextSecondary, fontSize = 11.sp)
        }
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onToggleRepeat) {
                Icon(if (isRepeatOne) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat, contentDescription = "Ulangi", tint = if (isRepeatOne) VtAccentRed else VtTextSecondary)
            }
            Box(
                modifier = Modifier.size(48.dp).clip(CircleShape).background(VtSurface).border(0.75.dp, VtGlassBorder, CircleShape).clickable { onPrev() },
                contentAlignment = Alignment.Center
            ) { Icon(Icons.Rounded.SkipPrevious, contentDescription = "Sebelumnya", tint = VtTextPrimary, modifier = Modifier.size(28.dp)) }
            Box(
                modifier = Modifier.size(64.dp).clip(CircleShape).background(Color.White).clickable { onTogglePlay() },
                contentAlignment = Alignment.Center
            ) { Icon(if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, contentDescription = "Putar/Jeda", tint = Color.Black, modifier = Modifier.size(34.dp)) }
            Box(
                modifier = Modifier.size(48.dp).clip(CircleShape).background(VtSurface).border(0.75.dp, VtGlassBorder, CircleShape).clickable { onNext() },
                contentAlignment = Alignment.Center
            ) { Icon(Icons.Rounded.SkipNext, contentDescription = "Berikutnya", tint = VtTextPrimary, modifier = Modifier.size(28.dp)) }
            IconButton(onClick = onSwitchToVideo) {
                Icon(Icons.Rounded.OndemandVideo, contentDescription = "Video", tint = VtTextSecondary)
            }
        }
    }
}

@Composable
private fun ActionPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    highlighted: Boolean = false,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .background(if (highlighted) Color(0x2830D158) else VtSurface)
            .border(0.75.dp, if (highlighted) Color(0x5530D158) else VtGlassBorder, RoundedCornerShape(20.dp))
            .clickable { onClick() }
            .padding(horizontal = 13.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = label, tint = if (highlighted) VtSponsorGreen else VtTextPrimary, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text(label, color = if (highlighted) VtSponsorGreen else VtTextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Medium)
    }
}

private fun shareToGemini(context: Context, title: String, url: String) {
    val promptText = "Tolong ringkas dan jelaskan isi video YouTube ini secara singkat:\n$title\n$url"
    try {
        val geminiIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, promptText)
            setPackage("com.google.android.apps.bard")
        }
        context.startActivity(geminiIntent)
    } catch (_: Exception) {
        val fallback = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, promptText)
        }
        context.startActivity(Intent.createChooser(fallback, "Kirim ke Gemini / AI"))
    }
}

private fun enqueueDownload(context: Context, title: String, url: String, isAudio: Boolean) {
    try {
        val safeName = title.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(40)
        val ext = if (isAudio) "m4a" else "mp4"
        val req = DownloadManager.Request(Uri.parse(url))
            .setTitle("VipTube: $title")
            .setDescription("Mengunduh media...")
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, "VipTube_${safeName}.$ext")
        val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        dm.enqueue(req)
        Toast.makeText(context, "Unduhan dimulai ke folder Downloads", Toast.LENGTH_SHORT).show()
    } catch (e: Exception) {
        Toast.makeText(context, "Gagal mengunduh: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
    }
}

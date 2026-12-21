package id.viptube.app.ui.screens

import android.app.Activity
import android.app.DownloadManager
import android.content.Context
import android.media.AudioManager
import android.net.Uri
import android.os.Environment
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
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
import id.viptube.app.data.*
import id.viptube.app.ui.components.VideoCard
import id.viptube.app.ui.theme.*
import kotlinx.coroutines.delay

@Composable
fun PlayerScreen(
    player: Player?,
    detail: VideoDetail?,
    queue: List<VideoItem>,
    playlists: List<LocalPlaylist>,
    isPlaying: Boolean,
    isMusicMode: Boolean,
    isRepeatOne: Boolean,
    isLoading: Boolean,
    errorMsg: String?,
    isSubscribed: Boolean,
    isWatchLater: Boolean,
    sponsorBlockEnabled: Boolean,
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
    val audioManager = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }

    var showQualityDialog by remember { mutableStateOf(false) }
    var showSpeedDialog by remember { mutableStateOf(false) }
    var showSubtitleDialog by remember { mutableStateOf(false) }
    var showQueueDialog by remember { mutableStateOf(false) }
    var showPlaylistDialog by remember { mutableStateOf(false) }
    var newPlaylistName by remember { mutableStateOf("") }

    var currentSpeed by remember { mutableFloatStateOf(1f) }
    var activeSubtitleLabel by remember { mutableStateOf("Off") }
    var expandDesc by remember { mutableStateOf(false) }
    var isTouchLocked by remember { mutableStateOf(false) }
    var gestureHudText by remember { mutableStateOf<String?>(null) }
    var skippedBadge by remember { mutableStateOf<String?>(null) }

    // SponsorBlock auto-skip loop (isolated so it won't recompose unrelated lists)
    LaunchedEffect(player, detail, sponsorBlockEnabled) {
        if (!sponsorBlockEnabled || detail == null || detail.sponsorSegments.isEmpty()) return@LaunchedEffect
        while (true) {
            delay(700)
            val posSec = (player?.currentPosition ?: 0L) / 1000.0
            val hit = detail.sponsorSegments.firstOrNull { posSec >= it.startSec && posSec < it.endSec - 0.5 }
            if (hit != null) {
                player?.seekTo((hit.endSec * 1000).toLong())
                skippedBadge = "Melewati ${hit.category}"
                delay(1800)
                skippedBadge = null
            }
        }
    }

    LaunchedEffect(gestureHudText) {
        if (gestureHudText != null) {
            delay(900)
            gestureHudText = null
        }
    }

    Column(modifier = Modifier.fillMaxSize().background(VtBackground)) {
        if (isMusicMode) {
            MusicPlayerHeader(
                player = player,
                detail = detail,
                isPlaying = isPlaying,
                isRepeatOne = isRepeatOne,
                queueCount = queue.size,
                onOpenQueue = { showQueueDialog = true },
                onTogglePlay = { player?.let { if (it.isPlaying) it.pause() else it.play() } },
                onPrev = onPrevTrack,
                onNext = onNextTrack,
                onToggleRepeat = onToggleRepeat,
                onSwitchToVideo = onToggleMusicMode,
                onMinimize = onMinimize
            )
        } else {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .background(Color.Black)
            ) {
                val widthPx = constraints.maxWidth.toFloat().coerceAtLeast(1f)
                if (player != null) {
                    AndroidView(
                        factory = { ctx ->
                            PlayerView(ctx).apply {
                                this.player = player
                                useController = !isTouchLocked
                            }
                        },
                        update = {
                            it.player = player
                            it.useController = !isTouchLocked
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                }

                // Gesture overlay: Double-tap ±10s + Swipe brightness (left) / volume (right)
                if (!isTouchLocked) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(player) {
                                detectTapGestures(
                                    onDoubleTap = { offset ->
                                        val p = player ?: return@detectTapGestures
                                        if (offset.x < widthPx / 2f) {
                                            p.seekTo((p.currentPosition - 10_000L).coerceAtLeast(0L))
                                            gestureHudText = "⏪ -10 dtk"
                                        } else {
                                            p.seekTo(p.currentPosition + 10_000L)
                                            gestureHudText = "+10 dtk ⏩"
                                        }
                                    }
                                )
                            }
                            .pointerInput(player) {
                                detectVerticalDragGestures { change, dragAmount ->
                                    if (change.position.x < widthPx / 2f) {
                                        // Brightness (left half)
                                        val lp = activity?.window?.attributes
                                        if (lp != null) {
                                            val cur = if (lp.screenBrightness < 0f) 0.5f else lp.screenBrightness
                                            val next = (cur - dragAmount / 500f).coerceIn(0.05f, 1f)
                                            lp.screenBrightness = next
                                            activity.window.attributes = lp
                                            gestureHudText = "☀ ${(next * 100).toInt()}%"
                                        }
                                    } else {
                                        // Volume (right half)
                                        val maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
                                        val curVol = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
                                        if (dragAmount < -18f) {
                                            val nv = (curVol + 1).coerceAtMost(maxVol)
                                            audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, nv, 0)
                                            gestureHudText = "🔊 ${(nv * 100 / maxVol)}%"
                                        } else if (dragAmount > 18f) {
                                            val nv = (curVol - 1).coerceAtLeast(0)
                                            audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, nv, 0)
                                            gestureHudText = "🔉 ${(nv * 100 / maxVol)}%"
                                        }
                                    }
                                }
                            }
                    )
                }

                // Top-left minimize button (hidden when locked)
                if (!isTouchLocked) {
                    IconButton(
                        onClick = onMinimize,
                        modifier = Modifier.align(Alignment.TopStart).padding(4.dp)
                    ) {
                        Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Minimize", tint = Color.White)
                    }
                }

                // Touch Lock pill button
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(8.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (isTouchLocked) VtAccentRed else Color(0xAA000000))
                        .clickable { isTouchLocked = !isTouchLocked }
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            if (isTouchLocked) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                            contentDescription = "Kunci Layar",
                            tint = Color.White,
                            modifier = Modifier.size(14.dp)
                        )
                        if (isTouchLocked) {
                            Spacer(Modifier.width(4.dp))
                            Text("Buka Kunci", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                // Gesture / SponsorBlock HUD
                val hud = gestureHudText ?: skippedBadge
                if (hud != null) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 12.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (skippedBadge != null && gestureHudText == null) VtSponsorGreen else Color(0xCC000000))
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text(hud, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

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
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(Color(0xFF1E3A24))
                                        .padding(horizontal = 8.dp, vertical = 3.dp)
                                ) {
                                    Text(
                                        "Tanpa Iklan • Geser Kiri/Kanan Layar untuk Kecerahan/Vol",
                                        color = VtSponsorGreen,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = video.title,
                                    color = VtTextPrimary,
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.Bold,
                                    lineHeight = 22.sp
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = listOf(formatViews(video.viewCount), video.uploadDate)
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

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                AsyncImage(
                                    model = video.uploaderAvatar,
                                    contentDescription = video.uploaderName,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.size(36.dp).clip(CircleShape).background(VtChip)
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
                            Spacer(Modifier.height(12.dp))

                            // Action pills
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                ActionPill(
                                    icon = if (isMusicMode) Icons.Rounded.Videocam else Icons.Rounded.MusicNote,
                                    label = if (isMusicMode) "Mode Video" else "Mode Musik",
                                    highlighted = isMusicMode
                                ) { onToggleMusicMode() }
                                ActionPill(Icons.Rounded.QueueMusic, "Antrean (${queue.size})") { showQueueDialog = true }
                                ActionPill(Icons.Rounded.PlaylistAdd, "Playlist") { showPlaylistDialog = true }
                                ActionPill(Icons.Rounded.ClosedCaption, "CC: $activeSubtitleLabel") { showSubtitleDialog = true }
                                ActionPill(Icons.Rounded.ThumbUp, formatCompactCount(detail.likeCount)) {}
                                ActionPill(
                                    Icons.Rounded.ThumbDown,
                                    detail.dislikeCount?.let { formatCompactCount(it) } ?: "Dislike"
                                ) {}
                                ActionPill(Icons.Rounded.HighQuality, "Kualitas") { showQualityDialog = true }
                                ActionPill(Icons.Rounded.Speed, "${currentSpeed}x") { showSpeedDialog = true }
                                ActionPill(Icons.Rounded.PictureInPictureAlt, "PiP") { onEnterPip() }
                                ActionPill(
                                    Icons.Rounded.WatchLater,
                                    if (isWatchLater) "Tersimpan" else "Nanti"
                                ) { onToggleWatchLater(video) }
                                ActionPill(Icons.Rounded.Download, "Unduh") {
                                    val stream = if (isMusicMode) {
                                        detail.streams.firstOrNull { it.isAudioOnly } ?: detail.streams.firstOrNull()
                                    } else {
                                        detail.streams.firstOrNull { !it.isAudioOnly } ?: detail.streams.firstOrNull()
                                    }
                                    if (stream != null) {
                                        enqueueDownload(context, video.title, stream.url, stream.isAudioOnly)
                                    } else {
                                        Toast.makeText(context, "Stream unduhan tidak tersedia", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            }

                            if (detail.comments.isNotEmpty() && !isMusicMode) {
                                Spacer(Modifier.height(14.dp))
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(VtSurface)
                                        .padding(12.dp)
                                ) {
                                    Text(
                                        "Komentar (${detail.comments.size})",
                                        color = VtTextPrimary,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Spacer(Modifier.height(6.dp))
                                    val first = detail.comments.first()
                                    Text(
                                        "${first.author}: ${first.text}",
                                        color = VtTextSecondary,
                                        fontSize = 12.sp,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Spacer(Modifier.height(14.dp))
                            Text(
                                if (isMusicMode) "Antrean Berikutnya" else "Video Terkait",
                                color = VtTextPrimary,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    items(detail.relatedVideos, key = { it.url }) { rel ->
                        Column {
                            VideoCard(video = rel, onClick = { onRelatedClick(rel) })
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp)
                                    .offset(y = (-12).dp),
                                horizontalArrangement = Arrangement.End
                            ) {
                                TextButton(onClick = {
                                    onAddToQueue(rel)
                                    Toast.makeText(context, "Ditambahkan ke Antrean", Toast.LENGTH_SHORT).show()
                                }) {
                                    Icon(Icons.Rounded.AddToQueue, contentDescription = null, tint = VtSponsorGreen, modifier = Modifier.size(16.dp))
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

    // Quality dialog
    if (showQualityDialog && detail != null) {
        AlertDialog(
            onDismissRequest = { showQualityDialog = false },
            containerColor = VtSurface,
            title = { Text("Pilih Kualitas / Mode", color = VtTextPrimary) },
            text = {
                Column {
                    detail.streams.forEach { opt ->
                        Text(
                            text = opt.label,
                            color = VtTextPrimary,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onSelectStream(opt)
                                    showQualityDialog = false
                                }
                                .padding(vertical = 12.dp)
                        )
                    }
                }
            },
            confirmButton = {}
        )
    }

    // Subtitle/CC dialog
    if (showSubtitleDialog && detail != null) {
        AlertDialog(
            onDismissRequest = { showSubtitleDialog = false },
            containerColor = VtSurface,
            title = { Text("Subtitle / CC", color = VtTextPrimary) },
            text = {
                Column {
                    Text(
                        "Matikan Subtitle",
                        color = if (activeSubtitleLabel == "Off") VtAccentRed else VtTextPrimary,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                activeSubtitleLabel = "Off"
                                onSelectSubtitle(null)
                                showSubtitleDialog = false
                            }
                            .padding(vertical = 10.dp)
                    )
                    if (detail.subtitles.isEmpty()) {
                        Text("Video ini belum menyediakan subtitle.", color = VtTextSecondary, fontSize = 13.sp, modifier = Modifier.padding(vertical = 8.dp))
                    } else {
                        detail.subtitles.forEach { sub ->
                            Text(
                                text = sub.label,
                                color = if (activeSubtitleLabel == sub.languageCode) VtAccentRed else VtTextPrimary,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        activeSubtitleLabel = sub.languageCode.uppercase()
                                        onSelectSubtitle(sub)
                                        showSubtitleDialog = false
                                    }
                                    .padding(vertical = 10.dp)
                            )
                        }
                    }
                }
            },
            confirmButton = {}
        )
    }

    // Queue dialog
    if (showQueueDialog) {
        AlertDialog(
            onDismissRequest = { showQueueDialog = false },
            containerColor = VtSurface,
            title = { Text("Antrean Putar (${queue.size})", color = VtTextPrimary) },
            text = {
                if (queue.isEmpty()) {
                    Text("Antrean masih kosong. Ketuk '+ Antrean' pada video terkait.", color = VtTextSecondary, fontSize = 13.sp)
                } else {
                    Column(modifier = Modifier.heightIn(max = 320.dp)) {
                        queue.forEach { q ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        onRelatedClick(q)
                                        showQueueDialog = false
                                    }
                                    .padding(vertical = 8.dp),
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

    // Save to Local Playlist dialog
    if (showPlaylistDialog && detail != null) {
        val currentVideo = detail.video
        AlertDialog(
            onDismissRequest = { showPlaylistDialog = false },
            containerColor = VtSurface,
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
                    ) {
                        Text("+ Buat Playlist Baru")
                    }
                    Spacer(Modifier.height(8.dp))
                    playlists.forEach { pl ->
                        val inside = pl.videos.any { it.url == currentVideo.url }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onToggleVideoInPlaylist(pl.id, currentVideo)
                                    Toast.makeText(context, if (inside) "Dihapus dari ${pl.name}" else "Disimpan ke ${pl.name}", Toast.LENGTH_SHORT).show()
                                }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                if (inside) Icons.Rounded.CheckCircle else Icons.Rounded.PlaylistPlay,
                                contentDescription = null,
                                tint = if (inside) VtSponsorGreen else VtTextSecondary
                            )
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

    // Speed dialog
    if (showSpeedDialog) {
        val speeds = listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f)
        AlertDialog(
            onDismissRequest = { showSpeedDialog = false },
            containerColor = VtSurface,
            title = { Text("Kecepatan Putar", color = VtTextPrimary) },
            text = {
                Column {
                    speeds.forEach { sp ->
                        Text(
                            text = "${sp}x",
                            color = if (sp == currentSpeed) VtAccentRed else VtTextPrimary,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    currentSpeed = sp
                                    player?.setPlaybackSpeed(sp)
                                    showSpeedDialog = false
                                }
                                .padding(vertical = 10.dp)
                        )
                    }
                }
            },
            confirmButton = {}
        )
    }
}

@Composable
private fun MusicPlayerHeader(
    player: Player?,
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
    // Isolated progress polling so only this tiny header recomposes!
    var positionMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(1L) }
    LaunchedEffect(player) {
        while (true) {
            if (player != null) {
                positionMs = player.currentPosition.coerceAtLeast(0L)
                val d = player.duration
                if (d > 0) durationMs = d
            }
            delay(500)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0xFF141414))
            .padding(horizontal = 20.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(onClick = onMinimize) {
                Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Minimize", tint = VtTextPrimary)
            }
            Text("Mode Musik • Latar Belakang", color = VtSponsorGreen, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            IconButton(onClick = onOpenQueue) {
                Icon(Icons.Rounded.QueueMusic, contentDescription = "Antrean ($queueCount)", tint = VtTextPrimary)
            }
        }
        Spacer(Modifier.height(10.dp))
        AsyncImage(
            model = detail?.video?.thumbnailUrl ?: "",
            contentDescription = detail?.video?.title ?: "",
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(210.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(VtChip)
        )
        Spacer(Modifier.height(14.dp))
        Text(
            text = detail?.video?.title ?: "Memuat...",
            color = VtTextPrimary,
            fontSize = 17.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(4.dp))
        Text(detail?.video?.uploaderName ?: "", color = VtTextSecondary, fontSize = 13.sp, maxLines = 1)
        Spacer(Modifier.height(10.dp))
        Slider(
            value = (positionMs.toFloat() / durationMs.coerceAtLeast(1L).toFloat()).coerceIn(0f, 1f),
            onValueChange = { frac -> player?.seekTo((frac * durationMs).toLong()) },
            colors = SliderDefaults.colors(
                thumbColor = VtAccentRed,
                activeTrackColor = VtAccentRed,
                inactiveTrackColor = VtChip
            ),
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
                Icon(
                    imageVector = if (isRepeatOne) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                    contentDescription = "Ulangi",
                    tint = if (isRepeatOne) VtAccentRed else VtTextSecondary
                )
            }
            IconButton(onClick = onPrev, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Rounded.SkipPrevious, contentDescription = "Sebelumnya", tint = VtTextPrimary, modifier = Modifier.size(34.dp))
            }
            Box(
                modifier = Modifier
                    .size(62.dp)
                    .clip(CircleShape)
                    .background(Color.White)
                    .clickable { onTogglePlay() },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = "Putar/Jeda",
                    tint = Color.Black,
                    modifier = Modifier.size(34.dp)
                )
            }
            IconButton(onClick = onNext, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Rounded.SkipNext, contentDescription = "Berikutnya", tint = VtTextPrimary, modifier = Modifier.size(34.dp))
            }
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
            .background(if (highlighted) Color(0xFF1E3A24) else VtChip)
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            icon,
            contentDescription = label,
            tint = if (highlighted) VtSponsorGreen else VtTextPrimary,
            modifier = Modifier.size(16.dp)
        )
        Spacer(Modifier.width(6.dp))
        Text(
            label,
            color = if (highlighted) VtSponsorGreen else VtTextPrimary,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium
        )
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

package id.viptube.app.ui.screens

import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import android.os.Environment
import android.widget.Toast
import androidx.compose.foundation.background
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
import id.viptube.app.data.*
import id.viptube.app.ui.components.VideoCard
import id.viptube.app.ui.theme.*
import kotlinx.coroutines.delay

@Composable
fun PlayerScreen(
    player: Player?,
    detail: VideoDetail?,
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
    onSelectStream: (StreamOption) -> Unit,
    onToggleSubscribe: (ChannelSub) -> Unit,
    onToggleWatchLater: (VideoItem) -> Unit,
    onRelatedClick: (VideoItem) -> Unit,
    onMinimize: () -> Unit,
    onEnterPip: () -> Unit,
    onRetry: () -> Unit
) {
    val context = LocalContext.current
    var showQualityDialog by remember { mutableStateOf(false) }
    var showSpeedDialog by remember { mutableStateOf(false) }
    var currentSpeed by remember { mutableFloatStateOf(1f) }
    var expandDesc by remember { mutableStateOf(false) }
    var skippedBadge by remember { mutableStateOf<String?>(null) }

    var positionMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(1L) }

    // Progress updater + SponsorBlock auto-skip loop
    LaunchedEffect(player, detail, sponsorBlockEnabled) {
        while (true) {
            if (player != null) {
                positionMs = player.currentPosition.coerceAtLeast(0L)
                val d = player.duration
                if (d > 0) durationMs = d

                if (sponsorBlockEnabled && detail != null && detail.sponsorSegments.isNotEmpty()) {
                    val posSec = positionMs / 1000.0
                    val hit = detail.sponsorSegments.firstOrNull { posSec >= it.startSec && posSec < it.endSec - 0.5 }
                    if (hit != null) {
                        player.seekTo((hit.endSec * 1000).toLong())
                        skippedBadge = "Melewati ${hit.category}"
                        delay(1800)
                        skippedBadge = null
                    }
                }
            }
            delay(500)
        }
    }

    Column(modifier = Modifier.fillMaxSize().background(VtBackground)) {
        // Top mode switcher when expanded
        if (isMusicMode) {
            MusicPlayerHeader(
                detail = detail,
                positionMs = positionMs,
                durationMs = durationMs,
                isPlaying = isPlaying,
                isRepeatOne = isRepeatOne,
                onSeek = { player?.seekTo(it) },
                onTogglePlay = {
                    player?.let { if (it.isPlaying) it.pause() else it.play() }
                },
                onPrev = onPrevTrack,
                onNext = onNextTrack,
                onToggleRepeat = onToggleRepeat,
                onSwitchToVideo = onToggleMusicMode,
                onMinimize = onMinimize
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .background(Color.Black)
            ) {
                if (player != null) {
                    AndroidView(
                        factory = { ctx ->
                            PlayerView(ctx).apply {
                                this.player = player
                                useController = true
                            }
                        },
                        update = { it.player = player },
                        modifier = Modifier.fillMaxSize()
                    )
                }
                IconButton(
                    onClick = onMinimize,
                    modifier = Modifier.align(Alignment.TopStart).padding(4.dp)
                ) {
                    Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Minimize", tint = Color.White)
                }
                if (skippedBadge != null) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(10.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(VtSponsorGreen)
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(skippedBadge ?: "", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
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
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(Color(0xFF1E3A24))
                                            .padding(horizontal = 8.dp, vertical = 3.dp)
                                    ) {
                                        Text(
                                            "Tanpa Iklan • Latar Belakang Aktif",
                                            color = VtSponsorGreen,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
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

                            // Channel row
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
                        VideoCard(video = rel, onClick = { onRelatedClick(rel) })
                    }
                }
            }
        }
    }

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
    detail: VideoDetail?,
    positionMs: Long,
    durationMs: Long,
    isPlaying: Boolean,
    isRepeatOne: Boolean,
    onSeek: (Long) -> Unit,
    onTogglePlay: () -> Unit,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onToggleRepeat: () -> Unit,
    onSwitchToVideo: () -> Unit,
    onMinimize: () -> Unit
) {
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
            IconButton(onClick = onSwitchToVideo) {
                Icon(Icons.Rounded.Videocam, contentDescription = "Mode Video", tint = VtTextPrimary)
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
        Text(
            text = detail?.video?.uploaderName ?: "",
            color = VtTextSecondary,
            fontSize = 13.sp,
            maxLines = 1
        )
        Spacer(Modifier.height(10.dp))
        Slider(
            value = (positionMs.toFloat() / durationMs.coerceAtLeast(1L).toFloat()).coerceIn(0f, 1f),
            onValueChange = { frac -> onSeek((frac * durationMs).toLong()) },
            colors = SliderDefaults.colors(
                thumbColor = VtAccentRed,
                activeTrackColor = VtAccentRed,
                inactiveTrackColor = VtChip
            ),
            modifier = Modifier.fillMaxWidth()
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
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

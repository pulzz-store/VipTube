package id.viptube.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import id.viptube.app.data.VideoItem
import id.viptube.app.data.fallbackThumbnail
import id.viptube.app.data.formatDuration
import id.viptube.app.data.formatUploadDate
import id.viptube.app.data.formatViews
import id.viptube.app.ui.theme.*

@Composable
fun VipTubeTopBar(
    onSearchClick: () -> Unit,
    onLogoClick: () -> Unit = {}
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .clip(RoundedCornerShape(22.dp))
                .background(VtSurface)
                .border(0.75.dp, VtGlassBorder, RoundedCornerShape(22.dp))
                .clickable { onLogoClick() }
                .padding(horizontal = 12.dp, vertical = 7.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(width = 26.dp, height = 19.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(
                        Brush.linearGradient(listOf(Color(0xFFFF2D55), Color(0xFFFF5E3A)))
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = "VipTube",
                    tint = Color.White,
                    modifier = Modifier.size(14.dp)
                )
            }
            Spacer(Modifier.width(7.dp))
            Text(
                text = "VipTube",
                color = VtTextPrimary,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.4).sp
            )
        }

        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0x2830D158))
                    .border(0.75.dp, Color(0x4030D158), RoundedCornerShape(16.dp))
                    .padding(horizontal = 9.dp, vertical = 5.dp)
            ) {
                Text("NO ADS", color = VtSponsorGreen, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            }
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(VtSurface)
                    .border(0.75.dp, VtGlassBorder, CircleShape)
                    .clickable { onSearchClick() },
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.Search, contentDescription = "Cari", tint = VtTextPrimary, modifier = Modifier.size(20.dp))
            }
        }
    }
}

@Composable
fun FilterChipsRow(
    categories: List<String>,
    selected: String,
    onSelect: (String) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        categories.forEach { cat ->
            val active = cat == selected
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .background(if (active) VtChipActive else VtSurface)
                    .border(
                        width = 0.75.dp,
                        color = if (active) Color.White else VtGlassBorder,
                        shape = RoundedCornerShape(20.dp)
                    )
                    .clickable { onSelect(cat) }
                    .padding(horizontal = 15.dp, vertical = 8.dp)
            ) {
                Text(
                    text = cat,
                    color = if (active) Color.Black else VtTextPrimary,
                    fontSize = 13.sp,
                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium
                )
            }
        }
    }
}

@Composable
fun VideoCard(
    video: VideoItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val thumbUrl = remember(video.id, video.thumbnailUrl) {
        fallbackThumbnail(video.id).ifEmpty { video.thumbnailUrl }
    }
    val thumbReq = remember(thumbUrl) {
        ImageRequest.Builder(context)
            .data(thumbUrl)
            .size(640, 360)
            .crossfade(false)
            .build()
    }
    val avatarReq = remember(video.uploaderAvatar) {
        if (video.uploaderAvatar.isNotBlank()) {
            ImageRequest.Builder(context)
                .data(video.uploaderAvatar)
                .size(96, 96)
                .crossfade(false)
                .build()
        } else null
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(VtSurface)
            .border(0.75.dp, VtGlassBorder, RoundedCornerShape(22.dp))
            .clickable { onClick() }
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .padding(6.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(Color(0xFF1E1E22))
        ) {
            AsyncImage(
                model = thumbReq,
                contentDescription = video.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(8.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xBB000000))
                    .border(0.5.dp, Color(0x33FFFFFF), RoundedCornerShape(10.dp))
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            ) {
                Text(
                    text = formatDuration(video.durationSec),
                    color = if (video.durationSec <= 0) VtAccentRed else Color.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 12.dp),
            verticalAlignment = Alignment.Top
        ) {
            if (avatarReq != null) {
                AsyncImage(
                    model = avatarReq,
                    contentDescription = video.uploaderName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .border(0.75.dp, VtGlassBorder, CircleShape)
                        .background(VtChip)
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(VtChip)
                        .border(0.75.dp, VtGlassBorder, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = video.uploaderName.take(1).uppercase().ifEmpty { "V" },
                        color = VtTextPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = video.title,
                    color = VtTextPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    lineHeight = 19.sp
                )
                Spacer(Modifier.height(3.dp))
                val meta = listOf(
                    video.uploaderName,
                    formatViews(video.viewCount),
                    formatUploadDate(video.uploadDate)
                ).filter { it.isNotBlank() }.joinToString(" • ")
                Text(
                    text = meta,
                    color = VtTextSecondary,
                    fontSize = 12.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun MiniPlayerBar(
    video: VideoItem,
    isPlaying: Boolean,
    isMusicMode: Boolean,
    onTogglePlay: () -> Unit,
    onNext: () -> Unit,
    onExpand: () -> Unit,
    onClose: () -> Unit
) {
    val thumbUrl = remember(video.id, video.thumbnailUrl) {
        fallbackThumbnail(video.id).ifEmpty { video.thumbnailUrl }
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(VtGlassSolid)
            .border(0.8.dp, VtGlassBorder, RoundedCornerShape(22.dp))
            .clickable { onExpand() }
            .padding(start = 6.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .width(if (isMusicMode) 48.dp else 72.dp)
                .height(48.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(Color(0xFF1E1E22))
        ) {
            AsyncImage(
                model = thumbUrl,
                contentDescription = video.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            if (isMusicMode) {
                Icon(
                    Icons.Rounded.MusicNote,
                    contentDescription = "Mode Musik",
                    tint = Color.White,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(3.dp)
                        .size(13.dp)
                        .background(Color(0xBB000000), CircleShape)
                        .padding(2.dp)
                )
            }
        }
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = video.title,
                color = VtTextPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = if (isMusicMode) "${video.uploaderName} • Musik" else video.uploaderName,
                color = if (isMusicMode) VtSponsorGreen else VtTextSecondary,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        IconButton(onClick = onTogglePlay, modifier = Modifier.size(36.dp)) {
            Icon(
                imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                contentDescription = "Putar/Jeda",
                tint = VtTextPrimary
            )
        }
        IconButton(onClick = onNext, modifier = Modifier.size(36.dp)) {
            Icon(Icons.Rounded.SkipNext, contentDescription = "Berikutnya", tint = VtTextPrimary)
        }
        IconButton(onClick = onClose, modifier = Modifier.size(34.dp)) {
            Icon(Icons.Rounded.Close, contentDescription = "Tutup", tint = VtTextSecondary, modifier = Modifier.size(18.dp))
        }
    }
}

enum class BottomTab(val route: String, val label: String) {
    HOME("home", "Beranda"),
    SHORTS("shorts", "Shorts"),
    SUBS("subs", "Langganan"),
    LIBRARY("library", "Koleksi")
}

@Composable
fun VipTubeBottomBar(
    currentRoute: String,
    onSelect: (BottomTab) -> Unit
) {
    // iOS Floating Capsule Glass Bottom Bar
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, bottom = 10.dp, top = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(62.dp)
                .clip(RoundedCornerShape(31.dp))
                .background(VtGlassSolid)
                .border(0.8.dp, VtGlassBorder, RoundedCornerShape(31.dp))
                .padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            BottomTab.entries.forEach { tab ->
                val selected = currentRoute == tab.route
                val icon = when (tab) {
                    BottomTab.HOME -> if (selected) Icons.Rounded.Home else Icons.Outlined.Home
                    BottomTab.SHORTS -> if (selected) Icons.Rounded.Bolt else Icons.Outlined.Bolt
                    BottomTab.SUBS -> if (selected) Icons.Rounded.Subscriptions else Icons.Outlined.Subscriptions
                    BottomTab.LIBRARY -> if (selected) Icons.Rounded.VideoLibrary else Icons.Outlined.VideoLibrary
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(24.dp))
                        .background(if (selected) VtGlassHighlight else Color.Transparent)
                        .clickable { onSelect(tab) }
                        .padding(vertical = 7.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = tab.label,
                        tint = if (selected) Color.White else VtTextSecondary,
                        modifier = Modifier.size(21.dp)
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = tab.label,
                        color = if (selected) Color.White else VtTextSecondary,
                        fontSize = 10.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

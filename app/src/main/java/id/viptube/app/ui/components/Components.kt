package id.viptube.app.ui.components

import androidx.compose.foundation.background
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
            .background(VtBackground)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.clickable { onLogoClick() }
        ) {
            Box(
                modifier = Modifier
                    .size(width = 30.dp, height = 22.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(VtAccentRed),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = "VipTube",
                    tint = Color.White,
                    modifier = Modifier.size(16.dp)
                )
            }
            Spacer(Modifier.width(7.dp))
            Text(
                text = "VipTube",
                color = VtTextPrimary,
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.5).sp
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xFF1E3A24))
                    .padding(horizontal = 7.dp, vertical = 2.dp)
            ) {
                Text("NO ADS", color = VtSponsorGreen, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.width(8.dp))
            IconButton(onClick = onSearchClick, modifier = Modifier.size(38.dp)) {
                Icon(Icons.Rounded.Search, contentDescription = "Cari", tint = VtTextPrimary)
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
            .padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        categories.forEach { cat ->
            val active = cat == selected
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (active) VtChipActive else VtChip)
                    .clickable { onSelect(cat) }
                    .padding(horizontal = 13.dp, vertical = 7.dp)
            ) {
                Text(
                    text = cat,
                    color = if (active) Color.Black else VtTextPrimary,
                    fontSize = 13.sp,
                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal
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
    val thumbUrl = fallbackThumbnail(video.id).ifEmpty { video.thumbnailUrl }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(bottom = 16.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .background(Color(0xFF1F1F1F))
        ) {
            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(thumbUrl)
                    .size(640, 360)
                    .crossfade(false)
                    .build(),
                contentDescription = video.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(8.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(Color(0xCC000000))
                    .padding(horizontal = 6.dp, vertical = 2.dp)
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
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.Top
        ) {
            if (video.uploaderAvatar.isNotBlank()) {
                AsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(video.uploaderAvatar)
                        .size(96, 96)
                        .crossfade(false)
                        .build(),
                    contentDescription = video.uploaderName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(VtChip)
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(VtChip),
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
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = video.title,
                    color = VtTextPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    lineHeight = 19.sp
                )
                Spacer(Modifier.height(3.dp))
                val meta = listOf(
                    video.uploaderName,
                    formatViews(video.viewCount),
                    video.uploadDate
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
    val thumbUrl = fallbackThumbnail(video.id).ifEmpty { video.thumbnailUrl }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0xFF212121))
            .clickable { onExpand() }
            .padding(end = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .width(if (isMusicMode) 60.dp else 96.dp)
                .height(60.dp)
                .background(Color(0xFF1F1F1F))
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
                        .size(14.dp)
                        .background(Color(0xAA000000), CircleShape)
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
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = if (isMusicMode) "${video.uploaderName} • Mode Musik" else video.uploaderName,
                color = if (isMusicMode) VtSponsorGreen else VtTextSecondary,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        IconButton(onClick = onTogglePlay, modifier = Modifier.size(38.dp)) {
            Icon(
                imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                contentDescription = "Putar/Jeda",
                tint = VtTextPrimary
            )
        }
        IconButton(onClick = onNext, modifier = Modifier.size(38.dp)) {
            Icon(Icons.Rounded.SkipNext, contentDescription = "Berikutnya", tint = VtTextPrimary)
        }
        IconButton(onClick = onClose, modifier = Modifier.size(38.dp)) {
            Icon(Icons.Rounded.Close, contentDescription = "Tutup", tint = VtTextPrimary)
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
    NavigationBar(
        containerColor = VtBackground,
        contentColor = VtTextPrimary,
        tonalElevation = 0.dp
    ) {
        BottomTab.entries.forEach { tab ->
            val selected = currentRoute == tab.route
            val icon = when (tab) {
                BottomTab.HOME -> if (selected) Icons.Rounded.Home else Icons.Outlined.Home
                BottomTab.SHORTS -> if (selected) Icons.Rounded.Bolt else Icons.Outlined.Bolt
                BottomTab.SUBS -> if (selected) Icons.Rounded.Subscriptions else Icons.Outlined.Subscriptions
                BottomTab.LIBRARY -> if (selected) Icons.Rounded.VideoLibrary else Icons.Outlined.VideoLibrary
            }
            NavigationBarItem(
                selected = selected,
                onClick = { onSelect(tab) },
                icon = { Icon(icon, contentDescription = tab.label, modifier = Modifier.size(22.dp)) },
                label = { Text(tab.label, fontSize = 11.sp, maxLines = 1) },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = VtTextPrimary,
                    selectedTextColor = VtTextPrimary,
                    unselectedIconColor = VtTextSecondary,
                    unselectedTextColor = VtTextSecondary,
                    indicatorColor = Color.Transparent
                )
            )
        }
    }
}

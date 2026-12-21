package id.viptube.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import id.viptube.app.data.AppSettings
import id.viptube.app.data.LocalDataState
import id.viptube.app.data.VideoItem
import id.viptube.app.ui.components.VipTubeTopBar
import id.viptube.app.ui.theme.*

@Composable
fun LibraryScreen(
    state: LocalDataState,
    onVideoClick: (VideoItem) -> Unit,
    onSearchClick: () -> Unit,
    onUpdateSettings: (AppSettings) -> Unit,
    onClearHistory: () -> Unit
) {
    Column(modifier = Modifier.fillMaxSize().background(VtBackground)) {
        VipTubeTopBar(onSearchClick = onSearchClick)
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 24.dp)
        ) {
            item {
                Text(
                    "Koleksi",
                    color = VtTextPrimary,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                )
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.History, contentDescription = null, tint = VtTextPrimary)
                        Spacer(Modifier.width(10.dp))
                        Text("Riwayat", color = VtTextPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                    }
                    if (state.history.isNotEmpty()) {
                        Text(
                            "Hapus",
                            color = VtAccentRed,
                            fontSize = 13.sp,
                            modifier = Modifier.clickable { onClearHistory() }
                        )
                    }
                }
                if (state.history.isEmpty()) {
                    Text(
                        "Belum ada video yang ditonton.",
                        color = VtTextSecondary,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                    )
                } else {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(state.history, key = { it.url }) { video ->
                            CompactVideoCard(video = video, onClick = { onVideoClick(video) })
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
                HorizontalDivider(color = VtDivider)
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.WatchLater, contentDescription = null, tint = VtTextPrimary)
                    Spacer(Modifier.width(10.dp))
                    Text(
                        "Tonton Nanti (${state.watchLater.size})",
                        color = VtTextPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
            items(state.watchLater, key = { it.url }) { video ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onVideoClick(video) }
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AsyncImage(
                        model = video.thumbnailUrl,
                        contentDescription = video.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.width(120.dp).height(68.dp).clip(RoundedCornerShape(8.dp))
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(video.title, color = VtTextPrimary, fontSize = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Spacer(Modifier.height(2.dp))
                        Text(video.uploaderName, color = VtTextSecondary, fontSize = 12.sp, maxLines = 1)
                    }
                }
            }

            item {
                Spacer(Modifier.height(16.dp))
                HorizontalDivider(color = VtDivider)
                Text(
                    "Pengaturan VipTube",
                    color = VtTextPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                )
                SettingToggleRow(
                    title = "Putar Latar Belakang & Layar Mati",
                    subtitle = "Tetap putar audio di notifikasi & lock screen",
                    checked = state.settings.backgroundPlayEnabled,
                    onCheckedChange = { onUpdateSettings(state.settings.copy(backgroundPlayEnabled = it)) }
                )
                SettingToggleRow(
                    title = "Default Mode Musik (Audio Saja)",
                    subtitle = "Hemat kuota & baterai saat memutar lagu/podcast",
                    checked = state.settings.musicModeDefault,
                    onCheckedChange = { onUpdateSettings(state.settings.copy(musicModeDefault = it)) }
                )
                SettingToggleRow(
                    title = "SponsorBlock (Lewati Sponsor Otomatis)",
                    subtitle = "Melewati segmen sponsor, intro, dan outro video",
                    checked = state.settings.sponsorBlockEnabled,
                    onCheckedChange = { onUpdateSettings(state.settings.copy(sponsorBlockEnabled = it)) }
                )
                SettingToggleRow(
                    title = "ReturnYouTubeDislike",
                    subtitle = "Tampilkan perkiraan jumlah dislike video",
                    checked = state.settings.returnDislikeEnabled,
                    onCheckedChange = { onUpdateSettings(state.settings.copy(returnDislikeEnabled = it)) }
                )
            }
        }
    }
}

@Composable
private fun CompactVideoCard(video: VideoItem, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .width(150.dp)
            .clickable { onClick() }
    ) {
        AsyncImage(
            model = video.thumbnailUrl,
            contentDescription = video.title,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxWidth().height(84.dp).clip(RoundedCornerShape(8.dp))
        )
        Spacer(Modifier.height(4.dp))
        Text(
            video.title,
            color = VtTextPrimary,
            fontSize = 12.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Text(video.uploaderName, color = VtTextSecondary, fontSize = 11.sp, maxLines = 1)
    }
}

@Composable
private fun SettingToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = VtTextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            Text(subtitle, color = VtTextSecondary, fontSize = 12.sp)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(checkedTrackColor = VtAccentRed)
        )
    }
}

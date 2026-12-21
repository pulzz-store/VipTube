package id.viptube.app.ui.screens

import android.content.Intent
import android.net.Uri
import android.webkit.CookieManager
import android.widget.Toast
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
import androidx.compose.runtime.*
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
import id.viptube.app.data.*
import id.viptube.app.ui.components.VipTubeTopBar
import id.viptube.app.ui.theme.*
import kotlinx.coroutines.launch

@Composable
fun LibraryScreen(
    state: LocalDataState,
    onVideoClick: (VideoItem) -> Unit,
    onPlayPlaylist: (LocalPlaylist) -> Unit,
    onDeletePlaylist: (String) -> Unit,
    onSearchClick: () -> Unit,
    onOpenGoogleLogin: () -> Unit,
    onLogoutGoogle: () -> Unit,
    onUpdateSettings: (AppSettings) -> Unit,
    onClearHistory: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var cacheBytes by remember { mutableLongStateOf(CacheHelper.getCacheSizeBytes(context)) }
    var repoInput by remember { mutableStateOf(state.settings.githubRepo) }
    var updateInfo by remember { mutableStateOf<GitHubReleaseInfo?>(null) }
    var updateStatus by remember { mutableStateOf("") }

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

            // Google Account card
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(VtSurface)
                        .clickable { onOpenGoogleLogin() }
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Rounded.AccountCircle,
                        contentDescription = null,
                        tint = if (state.settings.isGoogleLoggedIn) VtSponsorGreen else VtTextPrimary,
                        modifier = Modifier.size(38.dp)
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            if (state.settings.isGoogleLoggedIn) "Akun Google Terhubung" else "Login Akun Google",
                            color = VtTextPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            if (state.settings.isGoogleLoggedIn) "Ketuk untuk membuka sesi YouTube kamu" else "Masuk untuk sinkronisasi tampilan YouTube",
                            color = VtTextSecondary,
                            fontSize = 12.sp
                        )
                    }
                    if (state.settings.isGoogleLoggedIn) {
                        TextButton(onClick = {
                            CookieManager.getInstance().removeAllCookies(null)
                            CookieManager.getInstance().flush()
                            onLogoutGoogle()
                            Toast.makeText(context, "Logout Google berhasil", Toast.LENGTH_SHORT).show()
                        }) {
                            Text("Keluar", color = VtAccentRed, fontSize = 12.sp)
                        }
                    } else {
                        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = VtTextSecondary)
                    }
                }
            }

            // 1-Tap Clean Cache card
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(VtSurface)
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.CleaningServices, contentDescription = null, tint = VtSponsorGreen, modifier = Modifier.size(28.dp))
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Cache Aplikasi", color = VtTextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        Text("Terpakai: ${CacheHelper.formatSize(cacheBytes)}", color = VtTextSecondary, fontSize = 12.sp)
                    }
                    Button(
                        onClick = {
                            val freed = CacheHelper.clearAppCache(context)
                            cacheBytes = CacheHelper.getCacheSizeBytes(context)
                            Toast.makeText(context, "Cache dibersihkan (${CacheHelper.formatSize(freed)} dibebaskan)", Toast.LENGTH_SHORT).show()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1E3A24), contentColor = VtSponsorGreen),
                        shape = RoundedCornerShape(18.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                    ) {
                        Text("Bersihkan", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
                Spacer(Modifier.height(8.dp))
            }

            // Local Playlists
            item {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.PlaylistPlay, contentDescription = null, tint = VtTextPrimary)
                    Spacer(Modifier.width(10.dp))
                    Text("Playlist Lokal (${state.playlists.size})", color = VtTextPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                }
                if (state.playlists.isEmpty()) {
                    Text(
                        "Belum ada playlist. Tekan tombol 'Playlist' di player video untuk membuat playlist baru.",
                        color = VtTextSecondary,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                    )
                }
            }
            items(state.playlists, key = { it.id }) { pl ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onPlayPlaylist(pl) }
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(VtChip),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = VtSponsorGreen)
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(pl.name, color = VtTextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        Text("${pl.videos.size} video • Ketuk untuk putar semua", color = VtTextSecondary, fontSize = 12.sp)
                    }
                    IconButton(onClick = { onDeletePlaylist(pl.id) }) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Hapus", tint = VtTextSecondary)
                    }
                }
            }

            // History
            item {
                Spacer(Modifier.height(8.dp))
                HorizontalDivider(color = VtDivider)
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
                        Text("Hapus", color = VtAccentRed, fontSize = 13.sp, modifier = Modifier.clickable { onClearHistory() })
                    }
                }
                if (state.history.isEmpty()) {
                    Text("Belum ada video yang ditonton.", color = VtTextSecondary, fontSize = 13.sp, modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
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

            // Watch later
            item {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.WatchLater, contentDescription = null, tint = VtTextPrimary)
                    Spacer(Modifier.width(10.dp))
                    Text("Tonton Nanti (${state.watchLater.size})", color = VtTextPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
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
                        model = fallbackThumbnail(video.id).ifEmpty { video.thumbnailUrl },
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

            // Auto-Check Update APK (GitHub Releases)
            item {
                Spacer(Modifier.height(16.dp))
                HorizontalDivider(color = VtDivider)
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                    Text("Auto-Cek Update APK (GitHub)", color = VtTextPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(4.dp))
                    Text("Masukkan repo GitHub (contoh: username/VipTube) untuk cek rilis APK terbaru.", color = VtTextSecondary, fontSize = 12.sp)
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = repoInput,
                        onValueChange = { repoInput = it },
                        placeholder = { Text("username/VipTube") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = {
                            onUpdateSettings(state.settings.copy(githubRepo = repoInput.trim()))
                            updateStatus = "Mengecek rilis..."
                            scope.launch {
                                val res = ExternalApis.checkLatestGitHubRelease(repoInput)
                                updateInfo = res
                                updateStatus = if (res != null) "Rilis terbaru: ${res.name} (${res.tagName})" else "Belum ada rilis ditemukan / cek nama repo."
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = VtChip, contentColor = VtTextPrimary)
                    ) {
                        Icon(Icons.Rounded.SystemUpdate, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Cek Update Sekarang", fontSize = 13.sp)
                    }
                    if (updateStatus.isNotBlank()) {
                        Spacer(Modifier.height(6.dp))
                        Text(updateStatus, color = if (updateInfo != null) VtSponsorGreen else VtTextSecondary, fontSize = 12.sp)
                    }
                    updateInfo?.let { info ->
                        Spacer(Modifier.height(6.dp))
                        Button(
                            onClick = {
                                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(info.downloadUrl))
                                context.startActivity(intent)
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = VtAccentRed)
                        ) {
                            Text("Unduh ${info.tagName}", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // Settings
            item {
                HorizontalDivider(color = VtDivider)
                Text(
                    "Pengaturan VipTube",
                    color = VtTextPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                )
                SettingToggleRow(
                    title = "Auto-Bersihkan Cache (> 100 MB)",
                    subtitle = "Jaga aplikasi tetap ringan tanpa perlu dibersihkan manual",
                    checked = state.settings.autoCleanCache,
                    onCheckedChange = { onUpdateSettings(state.settings.copy(autoCleanCache = it)) }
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
    Column(modifier = Modifier.width(150.dp).clickable { onClick() }) {
        AsyncImage(
            model = fallbackThumbnail(video.id).ifEmpty { video.thumbnailUrl },
            contentDescription = video.title,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxWidth()
                .height(84.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(Color(0xFF1F1F1F))
        )
        Spacer(Modifier.height(4.dp))
        Text(video.title, color = VtTextPrimary, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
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

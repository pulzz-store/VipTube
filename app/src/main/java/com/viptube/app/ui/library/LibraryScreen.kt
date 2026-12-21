package com.viptube.app.ui.library

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.PlaylistPlay
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.WatchLater
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.viptube.app.AppContainer
import com.viptube.app.BuildConfig
import com.viptube.app.core.database.LocalPlaylistEntity
import com.viptube.app.core.extractor.VideoItem
import com.viptube.app.core.theme.TabularNumberStyle
import com.viptube.app.core.theme.VipColors
import com.viptube.app.core.util.Formatters
import kotlinx.coroutines.launch

@Composable
fun LibraryScreen(
    container: AppContainer,
    onPlayVideo: (VideoItem) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val history by container.dao.observeHistory().collectAsState(initial = emptyList())
    val watchLater by container.dao.observeWatchLater().collectAsState(initial = emptyList())
    val playlists by container.dao.observePlaylists().collectAsState(initial = emptyList())
    val downloads by container.dao.observeDownloads().collectAsState(initial = emptyList())

    var cacheSize by remember { mutableLongStateOf(container.cacheManager.getTotalCacheSizeBytes()) }
    var autoSkipSponsor by remember { mutableStateOf(container.prefs.autoSkipSponsor) }
    var pipEnabled by remember { mutableStateOf(container.prefs.pipEnabled) }
    var autoClearCache by remember { mutableStateOf(container.prefs.autoClearCache) }

    var showCreatePlaylist by remember { mutableStateOf(false) }
    var newPlaylistName by remember { mutableStateOf("") }

    var showAiDialog by remember { mutableStateOf(false) }
    var apiKeyInput by remember { mutableStateOf(container.prefs.geminiApiKey) }

    var updateStatus by remember { mutableStateOf<String?>(null) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(VipColors.BgObsidian)
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 152.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Text(
                text = "Koleksi",
                color = VipColors.TextPrimary,
                fontSize = 20.sp,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(6.dp))
        }

        // Ringkasan Lokal
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StatTile(
                    icon = Icons.Filled.History,
                    label = "Riwayat",
                    value = history.size.toString(),
                    modifier = Modifier.weight(1f)
                )
                StatTile(
                    icon = Icons.Filled.WatchLater,
                    label = "Tonton Nanti",
                    value = watchLater.size.toString(),
                    modifier = Modifier.weight(1f)
                )
                StatTile(
                    icon = Icons.Filled.Download,
                    label = "Unduhan",
                    value = downloads.size.toString(),
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Playlist Lokal
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Playlist Lokal", color = VipColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(VipColors.SurfaceElevated)
                        .border(1.dp, VipColors.BorderHairline, CircleShape)
                        .clickable { showCreatePlaylist = true }
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.Add, null, tint = VipColors.TextPrimary, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Baru", color = VipColors.TextPrimary, fontSize = 11.sp)
                }
            }
        }

        if (playlists.isNotEmpty()) {
            items(playlists, key = { it.id }) { pl ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(VipColors.SurfaceElevated)
                        .border(1.dp, VipColors.BorderHairline, RoundedCornerShape(12.dp))
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.PlaylistPlay, null, tint = VipColors.TextSecondary)
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(pl.name, color = VipColors.TextPrimary, fontSize = 13.sp, modifier = Modifier.weight(1f))
                }
            }
        }

        // Riwayat Singkat
        if (history.isNotEmpty()) {
            item {
                Text(
                    "Riwayat Terakhir",
                    color = VipColors.TextPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(top = 6.dp)
                )
            }
            items(history.take(5), key = { it.videoId }) { h ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(VipColors.SurfaceElevated)
                        .border(1.dp, VipColors.BorderHairline, RoundedCornerShape(12.dp))
                        .clickable {
                            onPlayVideo(
                                VideoItem(
                                    videoId = h.videoId,
                                    title = h.title,
                                    channelName = h.channelName,
                                    channelUrl = h.channelUrl,
                                    thumbnailUrl = h.thumbnailUrl,
                                    durationSec = h.durationSec,
                                    viewCount = 0L
                                )
                            )
                        }
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(h.title, color = VipColors.TextPrimary, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            "${h.channelName} • ${Formatters.formatDurationSeconds(h.durationSec)}",
                            style = TabularNumberStyle.copy(color = VipColors.TextSecondary, fontSize = 11.sp)
                        )
                    }
                }
            }
        }

        // Pengaturan & Pemeliharaan
        item {
            Text(
                "Pemeliharaan & Pengaturan",
                color = VipColors.TextPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(top = 8.dp)
            )
        }

        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(VipColors.SurfaceElevated)
                    .border(1.dp, VipColors.BorderHairline, RoundedCornerShape(16.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ToggleRow("Skip Sponsor Otomatis (SponsorBlock)", autoSkipSponsor) {
                    autoSkipSponsor = it
                    container.prefs.autoSkipSponsor = it
                }
                ToggleRow("Picture-in-Picture (PiP)", pipEnabled) {
                    pipEnabled = it
                    container.prefs.pipEnabled = it
                }
                ToggleRow("Bersihkan Cache Otomatis (>150 MB)", autoClearCache) {
                    autoClearCache = it
                    container.prefs.autoClearCache = it
                }

                ActionRow(
                    icon = Icons.Filled.CleaningServices,
                    title = "Bersihkan Cache",
                    subtitle = Formatters.formatBytes(cacheSize)
                ) {
                    cacheSize = container.cacheManager.clearCache()
                    Toast.makeText(context, "Cache berhasil dibersihkan", Toast.LENGTH_SHORT).show()
                }

                ActionRow(
                    icon = Icons.Filled.AutoAwesome,
                    title = "Pengaturan Ringkas AI (Gemini BYOK)",
                    subtitle = if (container.prefs.geminiApiKey.isNotBlank()) "API Key aktif" else "Mode fallback ke web/aplikasi Gemini"
                ) {
                    showAiDialog = true
                }

                ActionRow(
                    icon = Icons.Filled.SystemUpdate,
                    title = "Cek Update Aplikasi",
                    subtitle = updateStatus ?: "Versi terpasang: v${BuildConfig.VERSION_NAME}"
                ) {
                    scope.launch {
                        updateStatus = "Memeriksa GitHub Releases..."
                        runCatching {
                            val rel = container.gitHubReleaseApi.getLatestRelease(
                                BuildConfig.GITHUB_OWNER,
                                BuildConfig.GITHUB_REPO
                            )
                            val latest = rel.tagName.removePrefix("v")
                            if (latest != BuildConfig.VERSION_NAME && rel.tagName.isNotBlank()) {
                                updateStatus = "Tersedia ${rel.tagName}"
                                val apkUrl = rel.assets.firstOrNull { it.name.endsWith(".apk") }?.downloadUrl
                                    ?: rel.htmlUrl
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(apkUrl)))
                            } else {
                                updateStatus = "Sudah versi terbaru (v${BuildConfig.VERSION_NAME})"
                            }
                        }.onFailure {
                            updateStatus = "Gagal cek update (atur GITHUB_OWNER/REPO)"
                        }
                    }
                }
            }
        }

        // Info jujur Login Akun Google
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(VipColors.SurfaceElevated)
                    .border(1.dp, VipColors.BorderHairline, RoundedCornerShape(16.dp))
                    .padding(14.dp)
            ) {
                Text("Akun Google (Mode Lokal)", color = VipColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    "Untuk menjaga keamanan akun dari risiko blokir OAuth/cookie non-resmi, VipTube berjalan penuh tanpa wajib login. Semua data disimpan lokal di HP.",
                    color = VipColors.TextSecondary,
                    fontSize = 12.sp,
                    lineHeight = 17.sp
                )
            }
        }
    }

    if (showCreatePlaylist) {
        AlertDialog(
            onDismissRequest = { showCreatePlaylist = false },
            containerColor = VipColors.SurfaceElevated,
            title = { Text("Playlist Lokal Baru", color = VipColors.TextPrimary) },
            text = {
                OutlinedTextField(
                    value = newPlaylistName,
                    onValueChange = { newPlaylistName = it },
                    label = { Text("Nama playlist") },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val name = newPlaylistName.trim()
                    if (name.isNotEmpty()) {
                        scope.launch { container.dao.insertPlaylist(LocalPlaylistEntity(name = name)) }
                    }
                    newPlaylistName = ""
                    showCreatePlaylist = false
                }) { Text("Simpan", color = VipColors.TextPrimary) }
            },
            dismissButton = {
                TextButton(onClick = { showCreatePlaylist = false }) {
                    Text("Batal", color = VipColors.TextSecondary)
                }
            }
        )
    }

    if (showAiDialog) {
        AlertDialog(
            onDismissRequest = { showAiDialog = false },
            containerColor = VipColors.SurfaceElevated,
            title = { Text("Gemini API Key (Opsional)", color = VipColors.TextPrimary) },
            text = {
                Column {
                    Text(
                        "Masukkan API Key sendiri agar tombol Ringkas AI berjalan di dalam aplikasi. Kosongkan untuk fallback ke aplikasi/web Gemini.",
                        color = VipColors.TextSecondary,
                        fontSize = 12.sp
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = apiKeyInput,
                        onValueChange = { apiKeyInput = it },
                        label = { Text("API Key") },
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    container.prefs.geminiApiKey = apiKeyInput
                    showAiDialog = false
                }) { Text("Simpan", color = VipColors.TextPrimary) }
            },
            dismissButton = {
                TextButton(onClick = { showAiDialog = false }) {
                    Text("Tutup", color = VipColors.TextSecondary)
                }
            }
        )
    }
}

@Composable
private fun StatTile(
    icon: ImageVector,
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(VipColors.SurfaceElevated)
            .border(1.dp, VipColors.BorderHairline, RoundedCornerShape(14.dp))
            .padding(12.dp)
    ) {
        Icon(icon, null, tint = VipColors.TextSecondary, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = value,
            style = TabularNumberStyle.copy(
                color = VipColors.TextPrimary,
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold
            )
        )
        Text(label, color = VipColors.TextTertiary, fontSize = 11.sp, maxLines = 1)
    }
}

@Composable
private fun ToggleRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, color = VipColors.TextPrimary, fontSize = 13.sp, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun ActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable { onClick() }
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(VipColors.AccentMuted),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, null, tint = VipColors.TextPrimary, modifier = Modifier.size(18.dp))
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = VipColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            Text(
                subtitle,
                style = TabularNumberStyle.copy(color = VipColors.TextSecondary, fontSize = 11.sp),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

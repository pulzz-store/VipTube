package id.viptube.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import id.viptube.app.data.VideoItem
import id.viptube.app.data.YouTubeRepository
import id.viptube.app.ui.components.FilterChipsRow
import id.viptube.app.ui.components.VideoCard
import id.viptube.app.ui.components.VipTubeTopBar
import id.viptube.app.ui.theme.*
import kotlinx.coroutines.launch

@Composable
fun HomeScreen(
    onVideoClick: (VideoItem) -> Unit,
    onSearchClick: () -> Unit
) {
    val categories = listOf("Semua", "Musik", "Game", "Berita", "Podcast", "Live")
    var selectedCategory by remember { mutableStateOf("Semua") }
    var videos by remember { mutableStateOf<List<VideoItem>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    fun load(cat: String) {
        isLoading = true
        errorMsg = null
        scope.launch {
            val res = YouTubeRepository.fetchFeed(cat)
            res.onSuccess {
                videos = it
                isLoading = false
            }.onFailure {
                errorMsg = it.localizedMessage ?: "Gagal memuat video"
                isLoading = false
            }
        }
    }

    LaunchedEffect(selectedCategory) { load(selectedCategory) }

    Column(modifier = Modifier.fillMaxSize().background(VtBackground)) {
        VipTubeTopBar(onSearchClick = onSearchClick, onLogoClick = { load(selectedCategory) })
        FilterChipsRow(
            categories = categories,
            selected = selectedCategory,
            onSelect = { selectedCategory = it }
        )
        when {
            isLoading -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = VtAccentRed)
                }
            }
            errorMsg != null -> {
                Column(
                    modifier = Modifier.fillMaxSize().padding(24.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(errorMsg ?: "", color = VtTextSecondary)
                    Spacer(Modifier.height(12.dp))
                    Button(
                        onClick = { load(selectedCategory) },
                        colors = ButtonDefaults.buttonColors(containerColor = VtAccentRed)
                    ) {
                        Text("Coba Lagi")
                    }
                }
            }
            else -> {
                LazyColumn(modifier = Modifier.fillMaxSize()) {
                    items(videos, key = { it.url }) { video ->
                        VideoCard(video = video, onClick = { onVideoClick(video) })
                    }
                }
            }
        }
    }
}

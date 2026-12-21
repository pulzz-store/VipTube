package id.viptube.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.viptube.app.data.VideoItem
import id.viptube.app.data.YouTubeRepository
import id.viptube.app.ui.components.FilterChipsRow
import id.viptube.app.ui.components.VideoCard
import id.viptube.app.ui.theme.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun SearchScreen(
    onBack: () -> Unit,
    onVideoClick: (VideoItem) -> Unit
) {
    val filters = listOf("Semua", "Video", "Channel", "Playlist")
    var selectedFilter by remember { mutableStateOf("Semua") }
    var query by remember { mutableStateOf("") }
    var suggestions by remember { mutableStateOf<List<String>>(emptyList()) }
    var results by remember { mutableStateOf<List<VideoItem>>(emptyList()) }
    var isSearching by remember { mutableStateOf(false) }
    var showSuggestions by remember { mutableStateOf(true) }
    val scope = rememberCoroutineScope()

    fun runSearch(q: String, filter: String = selectedFilter) {
        if (q.isBlank()) return
        query = q
        showSuggestions = false
        isSearching = true
        scope.launch {
            YouTubeRepository.search(q, filter).onSuccess {
                results = it
            }
            isSearching = false
        }
    }

    LaunchedEffect(query) {
        if (query.isBlank() || !showSuggestions) {
            suggestions = emptyList()
            return@LaunchedEffect
        }
        delay(250)
        suggestions = YouTubeRepository.searchSuggestions(query)
    }

    Column(modifier = Modifier.fillMaxSize().background(VtBackground)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Kembali", tint = VtTextPrimary)
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(40.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(VtChip)
                    .padding(horizontal = 14.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                if (query.isEmpty()) {
                    Text("Cari video YouTube...", color = VtTextSecondary, fontSize = 14.sp)
                }
                BasicTextField(
                    value = query,
                    onValueChange = {
                        query = it
                        showSuggestions = true
                    },
                    singleLine = true,
                    textStyle = TextStyle(color = VtTextPrimary, fontSize = 14.sp),
                    cursorBrush = SolidColor(VtAccentRed),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { runSearch(query) }),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            if (query.isNotEmpty()) {
                IconButton(onClick = { query = ""; results = emptyList(); showSuggestions = true }) {
                    Icon(Icons.Rounded.Close, contentDescription = "Hapus", tint = VtTextPrimary)
                }
            }
        }

        if (!showSuggestions && query.isNotBlank()) {
            FilterChipsRow(
                categories = filters,
                selected = selectedFilter,
                onSelect = { f ->
                    selectedFilter = f
                    runSearch(query, f)
                }
            )
        }

        when {
            isSearching -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = VtAccentRed)
            }
            showSuggestions && suggestions.isNotEmpty() -> {
                LazyColumn(modifier = Modifier.fillMaxSize()) {
                    items(suggestions) { item ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { runSearch(item) }
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.Search, contentDescription = null, tint = VtTextSecondary, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(14.dp))
                            Text(item, color = VtTextPrimary, fontSize = 14.sp)
                        }
                    }
                }
            }
            else -> {
                LazyColumn(modifier = Modifier.fillMaxSize()) {
                    items(results, key = { it.url }) { video ->
                        VideoCard(video = video, onClick = { onVideoClick(video) })
                    }
                }
            }
        }
    }
}

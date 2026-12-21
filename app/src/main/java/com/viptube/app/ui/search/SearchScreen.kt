package com.viptube.app.ui.search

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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.viptube.app.AppContainer
import com.viptube.app.core.database.SearchHistoryEntity
import com.viptube.app.core.extractor.SearchFilter
import com.viptube.app.core.extractor.SearchResultItem
import com.viptube.app.core.extractor.VideoItem
import com.viptube.app.core.theme.TabularNumberStyle
import com.viptube.app.core.theme.VipColors
import com.viptube.app.core.util.Formatters
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun SearchScreen(
    container: AppContainer,
    onBack: () -> Unit,
    onPlayVideo: (VideoItem) -> Unit
) {
    val scope = rememberCoroutineScope()
    val history by container.dao.observeSearchHistory().collectAsState(initial = emptyList())

    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(SearchFilter.ALL) }
    var suggestions by remember { mutableStateOf<List<String>>(emptyList()) }
    var results by remember { mutableStateOf<List<SearchResultItem>>(emptyList()) }
    var hasSearched by remember { mutableStateOf(false) }
    var isLoading by remember { mutableStateOf(false) }

    fun performSearch(q: String, f: SearchFilter = filter) {
        val clean = q.trim()
        if (clean.isEmpty()) return
        query = clean
        hasSearched = true
        isLoading = true
        suggestions = emptyList()
        scope.launch {
            container.dao.upsertSearchQuery(SearchHistoryEntity(clean))
            container.extractorRepository.search(clean, f)
                .onSuccess { results = it }
                .onFailure { results = emptyList() }
            isLoading = false
        }
    }

    LaunchedEffect(query, hasSearched) {
        if (hasSearched || query.isBlank()) {
            suggestions = emptyList()
            return@LaunchedEffect
        }
        delay(300L)
        container.extractorRepository.getSearchSuggestions(query)
            .onSuccess { suggestions = it }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(VipColors.BgObsidian)
            .statusBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Kembali",
                    tint = VipColors.TextPrimary
                )
            }
            Row(
                modifier = Modifier
                    .weight(1f)
                    .height(42.dp)
                    .clip(CircleShape)
                    .background(VipColors.SurfaceElevated)
                    .border(1.dp, VipColors.BorderHairline, CircleShape)
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                BasicTextField(
                    value = query,
                    onValueChange = {
                        query = it
                        hasSearched = false
                    },
                    singleLine = true,
                    textStyle = TextStyle(color = VipColors.TextPrimary, fontSize = 14.sp),
                    cursorBrush = SolidColor(VipColors.AccentNeutral),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { performSearch(query) }),
                    modifier = Modifier.weight(1f),
                    decorationBox = { inner ->
                        if (query.isEmpty()) {
                            Text("Cari video, musik, channel...", color = VipColors.TextTertiary, fontSize = 14.sp)
                        }
                        inner()
                    }
                )
                if (query.isNotEmpty()) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Hapus",
                        tint = VipColors.TextSecondary,
                        modifier = Modifier
                            .size(18.dp)
                            .clickable {
                                query = ""
                                hasSearched = false
                                results = emptyList()
                            }
                    )
                }
            }
            IconButton(onClick = { performSearch(query) }) {
                Icon(
                    imageVector = Icons.Filled.Search,
                    contentDescription = "Cari",
                    tint = VipColors.TextPrimary
                )
            }
        }

        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(SearchFilter.entries) { f ->
                val selected = f == filter
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(if (selected) VipColors.TextPrimary else VipColors.SurfaceElevated)
                        .border(1.dp, VipColors.BorderHairline, CircleShape)
                        .clickable {
                            filter = f
                            if (query.isNotBlank() && hasSearched) performSearch(query, f)
                        }
                        .padding(horizontal = 14.dp, vertical = 7.dp)
                ) {
                    Text(
                        text = f.label,
                        color = if (selected) VipColors.BgObsidian else VipColors.TextSecondary,
                        fontSize = 12.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        when {
            isLoading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = VipColors.AccentNeutral, strokeWidth = 2.dp)
                }
            }
            !hasSearched && suggestions.isNotEmpty() -> {
                LazyColumn(modifier = Modifier.fillMaxSize()) {
                    items(suggestions) { s ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { performSearch(s) }
                                .padding(horizontal = 20.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Filled.Search, null, tint = VipColors.TextTertiary, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(14.dp))
                            Text(s, color = VipColors.TextPrimary, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
            !hasSearched -> {
                LazyColumn(modifier = Modifier.fillMaxSize()) {
                    items(history) { item ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { performSearch(item.query) }
                                .padding(horizontal = 20.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Filled.History, null, tint = VipColors.TextTertiary, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(14.dp))
                            Text(item.query, color = VipColors.TextSecondary, fontSize = 14.sp, maxLines = 1)
                        }
                    }
                }
            }
            else -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    items(results, key = { "${it.type}_${it.id}" }) { r ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 5.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(VipColors.SurfaceElevated)
                                .border(1.dp, VipColors.BorderHairline, RoundedCornerShape(14.dp))
                                .clickable {
                                    if (r.type == SearchFilter.VIDEO) {
                                        onPlayVideo(
                                            VideoItem(
                                                videoId = r.id,
                                                title = r.title,
                                                channelName = r.subtitle.substringBefore(" • "),
                                                channelUrl = "",
                                                thumbnailUrl = r.thumbnailUrl,
                                                durationSec = r.durationSec,
                                                viewCount = 0L
                                            )
                                        )
                                    }
                                }
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AsyncImage(
                                model = r.thumbnailUrl,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .width(if (r.type == SearchFilter.CHANNEL) 52.dp else 112.dp)
                                    .height(if (r.type == SearchFilter.CHANNEL) 52.dp else 63.dp)
                                    .clip(if (r.type == SearchFilter.CHANNEL) CircleShape else RoundedCornerShape(10.dp))
                                    .background(VipColors.AccentMuted)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = r.title,
                                    color = VipColors.TextPrimary,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(3.dp))
                                Text(
                                    text = if (r.durationSec > 0) "${r.subtitle} • ${Formatters.formatDurationSeconds(r.durationSec)}" else r.subtitle,
                                    style = TabularNumberStyle.copy(
                                        color = VipColors.TextSecondary,
                                        fontSize = 11.sp
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

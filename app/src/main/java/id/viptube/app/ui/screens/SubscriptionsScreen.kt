package id.viptube.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import id.viptube.app.data.ChannelSub
import id.viptube.app.data.VideoItem
import id.viptube.app.data.YouTubeRepository
import id.viptube.app.ui.components.VideoCard
import id.viptube.app.ui.components.VipTubeTopBar
import id.viptube.app.ui.theme.*

@Composable
fun SubscriptionsScreen(
    subscriptions: List<ChannelSub>,
    onVideoClick: (VideoItem) -> Unit,
    onSearchClick: () -> Unit
) {
    var videos by remember { mutableStateOf<List<VideoItem>>(emptyList()) }
    var isLoading by remember { mutableStateOf(false) }

    LaunchedEffect(subscriptions) {
        if (subscriptions.isEmpty()) {
            videos = emptyList()
            return@LaunchedEffect
        }
        isLoading = true
        YouTubeRepository.fetchSubscriptionFeed(subscriptions).onSuccess { videos = it }
        isLoading = false
    }

    Column(modifier = Modifier.fillMaxSize().background(VtBackground)) {
        VipTubeTopBar(onSearchClick = onSearchClick)
        if (subscriptions.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                Text(
                    "Belum ada langganan. Buka video lalu tekan Subscribe untuk mengikuti channel secara lokal tanpa login Google.",
                    color = VtTextSecondary,
                    fontSize = 14.sp
                )
            }
        } else {
            LazyRow(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(subscriptions, key = { it.url }) { ch ->
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.width(64.dp)
                    ) {
                        AsyncImage(
                            model = ch.avatarUrl,
                            contentDescription = ch.name,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(52.dp).clip(CircleShape).background(VtChip)
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = ch.name,
                            color = VtTextSecondary,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
            HorizontalDivider(color = VtDivider)
            if (isLoading) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = VtAccentRed)
                }
            } else {
                LazyColumn(modifier = Modifier.fillMaxSize()) {
                    items(videos, key = { it.url }) { video ->
                        VideoCard(video = video, onClick = { onVideoClick(video) })
                    }
                }
            }
        }
    }
}

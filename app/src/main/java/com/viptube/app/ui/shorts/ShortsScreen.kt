package com.viptube.app.ui.shorts

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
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
import com.viptube.app.AppContainer
import com.viptube.app.core.database.WatchLaterEntity
import com.viptube.app.core.extractor.VideoItem
import com.viptube.app.core.theme.VipColors
import com.viptube.app.core.util.Formatters
import kotlinx.coroutines.launch

@Composable
fun ShortsScreen(
    container: AppContainer,
    onPlayShort: (VideoItem) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var shorts by remember { mutableStateOf<List<VideoItem>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }

    LaunchedEffect(Unit) {
        container.extractorRepository.getShortsFeed()
            .onSuccess { shorts = it }
        isLoading = false
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(VipColors.BgObsidian)
    ) {
        when {
            isLoading -> {
                CircularProgressIndicator(
                    color = VipColors.AccentNeutral,
                    strokeWidth = 2.dp,
                    modifier = Modifier.align(Alignment.Center)
                )
            }
            shorts.isEmpty() -> {
                Text(
                    text = "Belum ada Shorts yang tersedia.",
                    color = VipColors.TextSecondary,
                    fontSize = 13.sp,
                    modifier = Modifier.align(Alignment.Center)
                )
            }
            else -> {
                val pagerState = rememberPagerState(pageCount = { shorts.size })
                VerticalPager(state = pagerState, modifier = Modifier.fillMaxSize()) { page ->
                    val item = shorts[page]
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clickable { onPlayShort(item) }
                    ) {
                        AsyncImage(
                            model = item.thumbnailUrl,
                            contentDescription = item.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(
                                            Color(0x3309090B),
                                            Color.Transparent,
                                            Color(0xD909090B)
                                        )
                                    )
                                )
                        )
                        Box(
                            modifier = Modifier
                                .align(Alignment.Center)
                                .size(60.dp)
                                .clip(CircleShape)
                                .background(VipColors.SurfaceGlass)
                                .border(1.dp, VipColors.BorderHairline, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.PlayArrow,
                                contentDescription = "Putar Short",
                                tint = VipColors.TextPrimary,
                                modifier = Modifier.size(32.dp)
                            )
                        }

                        Column(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(end = 16.dp, bottom = 112.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(VipColors.SurfaceGlass)
                                    .border(1.dp, VipColors.BorderHairline, CircleShape)
                                    .clickable {
                                        scope.launch {
                                            container.dao.upsertWatchLater(
                                                WatchLaterEntity(
                                                    videoId = item.videoId,
                                                    title = item.title,
                                                    channelName = item.channelName,
                                                    channelUrl = item.channelUrl,
                                                    thumbnailUrl = item.thumbnailUrl,
                                                    durationSec = item.durationSec
                                                )
                                            )
                                        }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Filled.BookmarkAdd, null, tint = VipColors.TextPrimary, modifier = Modifier.size(20.dp))
                            }
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(VipColors.SurfaceGlass)
                                    .border(1.dp, VipColors.BorderHairline, CircleShape)
                                    .clickable {
                                        val share = Intent(Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(Intent.EXTRA_TEXT, Formatters.canonicalWatchUrl(item.videoId))
                                        }
                                        context.startActivity(Intent.createChooser(share, "Bagikan Short"))
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Filled.Share, null, tint = VipColors.TextPrimary, modifier = Modifier.size(19.dp))
                            }
                        }

                        Column(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .fillMaxWidth(0.78f)
                                .padding(start = 16.dp, bottom = 108.dp)
                        ) {
                            Text(
                                text = item.channelName,
                                color = VipColors.TextPrimary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = item.title,
                                color = VipColors.TextPrimary,
                                fontSize = 13.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

package com.viptube.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.viptube.app.AppContainer
import com.viptube.app.core.theme.VipColors
import com.viptube.app.ui.components.FloatingBottomNav
import com.viptube.app.ui.components.MiniPlayerBar
import com.viptube.app.ui.components.VipTab
import com.viptube.app.ui.home.HomeScreen
import com.viptube.app.ui.library.LibraryScreen
import com.viptube.app.ui.player.VideoPlayerOverlay
import com.viptube.app.ui.search.SearchScreen
import com.viptube.app.ui.shorts.ShortsScreen
import com.viptube.app.ui.subscriptions.SubscriptionsScreen

@Composable
fun VipTubeRoot(container: AppContainer) {
    var selectedTab by remember { mutableStateOf(VipTab.HOME) }
    var showSearch by remember { mutableStateOf(false) }

    val playerState by container.playerController.state.collectAsState()

    BackHandler(enabled = playerState.isExpanded || showSearch) {
        when {
            playerState.isFullscreen -> container.playerController.setFullscreen(false)
            playerState.isExpanded -> container.playerController.setExpanded(false)
            showSearch -> showSearch = false
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(VipColors.BgObsidian)
    ) {
        when {
            showSearch -> SearchScreen(
                container = container,
                onBack = { showSearch = false },
                onPlayVideo = { item ->
                    showSearch = false
                    container.playerController.playVideo(item, expand = true)
                }
            )
            else -> when (selectedTab) {
                VipTab.HOME -> HomeScreen(
                    container = container,
                    onOpenSearch = { showSearch = true },
                    onPlayVideo = { item, queue ->
                        container.playerController.playVideo(item, expand = true, replaceQueue = queue)
                    }
                )
                VipTab.SHORTS -> ShortsScreen(
                    container = container,
                    onPlayShort = { item ->
                        container.playerController.playVideo(item, expand = true)
                    }
                )
                VipTab.SUBSCRIPTIONS -> SubscriptionsScreen(container = container)
                VipTab.LIBRARY -> LibraryScreen(
                    container = container,
                    onPlayVideo = { item ->
                        container.playerController.playVideo(item, expand = true)
                    }
                )
            }
        }

        // Mini-player + Floating Bottom Navigation
        if (!playerState.isExpanded) {
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 12.dp)
            ) {
                if (playerState.isVisible && playerState.details != null) {
                    val d = playerState.details!!
                    val progress = if (playerState.durationMs > 0) {
                        playerState.currentPositionMs.toFloat() / playerState.durationMs
                    } else 0f
                    MiniPlayerBar(
                        title = d.title,
                        channelName = d.channelName,
                        thumbnailUrl = d.thumbnailUrl,
                        isPlaying = playerState.isPlaying,
                        progress = progress,
                        onExpand = { container.playerController.setExpanded(true) },
                        onTogglePlay = { container.playerController.togglePlayPause() },
                        onClose = { container.playerController.closePlayer() }
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                }
                if (!showSearch) {
                    FloatingBottomNav(
                        selectedTab = selectedTab,
                        onSelectTab = { selectedTab = it }
                    )
                }
            }
        }

        // Fullscreen / Expanded Player Overlay
        if (playerState.isVisible && playerState.isExpanded) {
            VideoPlayerOverlay(
                container = container,
                playerState = playerState
            )
        }
    }
}

package com.tuanbao.news.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Article
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tuanbao.news.data.PlaybackRequest
import kotlinx.coroutines.delay

private enum class MainTab(
    val label: String,
    val icon: ImageVector,
) {
    VIDEO("新闻联播", Icons.Rounded.LiveTv),
    NEWS("时事新闻", Icons.Rounded.Article),
    RADIO("广播", Icons.Rounded.Headphones),
}

@Composable
fun TuanbaoApp(viewModel: HomeViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var selectedTab by remember { mutableStateOf(MainTab.VIDEO) }
    var request by remember { mutableStateOf<PlaybackRequest?>(null) }

    val now by produceState(initialValue = System.currentTimeMillis()) {
        while (true) {
            value = System.currentTimeMillis()
            delay(15_000)
        }
    }

    val isTablet = LocalConfiguration.current.screenWidthDp >= 840

    val activeRequest = request
    if (activeRequest != null) {
        PlayerScreen(
            request = activeRequest,
            repository = viewModel.repository,
            isTablet = isTablet,
            onBack = { request = null },
        )
        return
    }

    BackHandler(enabled = selectedTab != MainTab.VIDEO) {
        selectedTab = MainTab.VIDEO
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Box(modifier = Modifier.weight(1f)) {
            when (selectedTab) {
                MainTab.VIDEO -> {
                    HomeScreen(
                        state = state,
                        nowMs = now,
                        isTablet = isTablet,
                        onSelectDate = viewModel::selectDate,
                        onPlay = { episode, live ->
                            request = if (live) {
                                PlaybackRequest.Live(episode)
                            } else {
                                PlaybackRequest.Replay(episode)
                            }
                        },
                        onRefresh = viewModel::refresh,
                    )
                }

                MainTab.NEWS -> {
                    NewsScreen(
                        items = state.news,
                        loading = state.newsLoading,
                        error = state.newsError,
                        updatedAtMs = state.newsUpdatedAt,
                        isTablet = isTablet,
                        repository = viewModel.newsRepository,
                        onRefresh = viewModel::refreshNews,
                        embedded = true,
                    )
                }

                MainTab.RADIO -> {
                    RadioScreen(
                        isTablet = isTablet,
                        repository = viewModel.radioRepository,
                        embedded = true,
                    )
                }
            }
        }

        MainBottomBar(
            selected = selectedTab,
            onSelect = { selectedTab = it },
        )
    }
}

@Composable
private fun MainBottomBar(
    selected: MainTab,
    onSelect: (MainTab) -> Unit,
) {
    val dark = selected == MainTab.RADIO
    NavigationBar(
        containerColor = if (dark) Color(0xFF0D0C0D) else MaterialTheme.colorScheme.surface,
        contentColor = if (dark) Color.White else MaterialTheme.colorScheme.onSurface,
        tonalElevation = 0.dp,
    ) {
        MainTab.entries.forEach { tab ->
            NavigationBarItem(
                selected = selected == tab,
                onClick = { onSelect(tab) },
                icon = {
                    Icon(
                        imageVector = tab.icon,
                        contentDescription = tab.label,
                    )
                },
                label = { Text(tab.label) },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = if (dark) Color.White else MaterialTheme.colorScheme.primary,
                    selectedTextColor = if (dark) Color.White else MaterialTheme.colorScheme.primary,
                    indicatorColor = if (dark) Color(0xFF3A1218) else MaterialTheme.colorScheme.primaryContainer,
                    unselectedIconColor = if (dark) {
                        Color.White.copy(alpha = 0.55f)
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    unselectedTextColor = if (dark) {
                        Color.White.copy(alpha = 0.55f)
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                ),
            )
        }
    }
}

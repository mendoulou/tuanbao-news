package com.tuanbao.news.ui

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalConfiguration
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tuanbao.news.data.PlaybackRequest
import kotlinx.coroutines.delay

@Composable
fun TuanbaoApp(viewModel: HomeViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var request by remember { mutableStateOf<PlaybackRequest?>(null) }

    val now by produceState(initialValue = System.currentTimeMillis()) {
        while (true) {
            value = System.currentTimeMillis()
            delay(15_000)
        }
    }

    val isTablet = LocalConfiguration.current.screenWidthDp >= 840

    BackHandler(enabled = request != null) {
        request = null
    }

    val activeRequest = request
    if (activeRequest != null) {
        PlayerScreen(
            request = activeRequest,
            repository = viewModel.repository,
            onBack = { request = null },
        )
    } else {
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
}

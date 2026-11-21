package com.tuanbao.news.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.tuanbao.news.data.Episode
import com.tuanbao.news.data.EpisodeMapper
import com.tuanbao.news.data.EpisodeState
import com.tuanbao.news.util.countdownText
import com.tuanbao.news.util.dateOf
import com.tuanbao.news.util.formatDateZh
import com.tuanbao.news.util.formatDuration
import com.tuanbao.news.util.relativeDayLabel
import com.tuanbao.news.util.weekdayZh
import kotlinx.coroutines.launch
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    state: HomeUiState,
    nowMs: Long,
    isTablet: Boolean,
    onSelectDate: (LocalDate) -> Unit,
    onPlay: (Episode, Boolean) -> Unit,
    onRefresh: () -> Unit,
) {
    var showAbout by remember { mutableStateOf(false) }
    val today = dateOf(nowMs)
    val selected = state.episodes.firstOrNull { it.date == state.selectedDate }
        ?: state.episodes.firstOrNull()
    val selectedState = selected?.let { EpisodeMapper.stateOf(it, nowMs, today) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "新闻联播",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "每天 19:00 · CCTV-1",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                actions = {
                    if (state.refreshing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            strokeWidth = 2.dp,
                        )
                        Spacer(Modifier.width(8.dp))
                    } else {
                        IconButton(onClick = onRefresh) {
                            Icon(Icons.Rounded.Refresh, contentDescription = "刷新")
                        }
                    }
                    IconButton(onClick = { showAbout = true }) {
                        Icon(Icons.Outlined.Info, contentDescription = "关于")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                ),
            )
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        when {
            state.loading && state.episodes.isEmpty() -> {
                LoadingContent(Modifier.padding(padding))
            }

            state.episodes.isEmpty() -> {
                EmptyContent(state.error, onRefresh, Modifier.padding(padding))
            }

            isTablet -> {
                TabletContent(
                    state = state,
                    selected = selected,
                    selectedState = selectedState,
                    nowMs = nowMs,
                    today = today,
                    onSelectDate = onSelectDate,
                    onPlay = onPlay,
                    onRefresh = onRefresh,
                    modifier = Modifier.padding(padding),
                )
            }

            else -> {
                PhoneContent(
                    state = state,
                    selected = selected,
                    selectedState = selectedState,
                    nowMs = nowMs,
                    today = today,
                    onSelectDate = onSelectDate,
                    onPlay = onPlay,
                    onRefresh = onRefresh,
                    modifier = Modifier.padding(padding),
                )
            }
        }
    }

    if (showAbout) {
        AboutDialog(onDismiss = { showAbout = false })
    }
}

@Composable
private fun PhoneContent(
    state: HomeUiState,
    selected: Episode?,
    selectedState: EpisodeState?,
    nowMs: Long,
    today: LocalDate,
    onSelectDate: (LocalDate) -> Unit,
    onPlay: (Episode, Boolean) -> Unit,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()

    LazyColumn(
        state = listState,
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (state.error != null) {
            item {
                ErrorBanner(state.error, onRefresh)
            }
        }

        if (selected != null) {
            item {
                HeroCard(
                    episode = selected,
                    state = selectedState ?: EpisodeState.REPLAY,
                    nowMs = nowMs,
                    onPlay = onPlay,
                )
            }
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("最近 30 天", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.weight(1f))
                Text(
                    text = "${state.episodes.size} 期",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        items(state.episodes, key = { it.date.toString() }) { episode ->
            EpisodeRow(
                episode = episode,
                isSelected = episode.date == selected?.date,
                state = EpisodeMapper.stateOf(episode, nowMs, today),
                today = today,
                onClick = {
                    onSelectDate(episode.date)
                    scope.launch { listState.animateScrollToItem(0) }
                },
            )
        }

        item { FooterNote() }
    }
}

@Composable
private fun TabletContent(
    state: HomeUiState,
    selected: Episode?,
    selectedState: EpisodeState?,
    nowMs: Long,
    today: LocalDate,
    onSelectDate: (LocalDate) -> Unit,
    onPlay: (Episode, Boolean) -> Unit,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        Column(
            modifier = Modifier
                .weight(0.42f)
                .fillMaxHeight(),
        ) {
            if (state.error != null) {
                ErrorBanner(state.error, onRefresh)
                Spacer(Modifier.height(12.dp))
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("最近 30 天", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.weight(1f))
                Text(
                    text = "${state.episodes.size} 期",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height(10.dp))
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(state.episodes, key = { it.date.toString() }) { episode ->
                    EpisodeRow(
                        episode = episode,
                        isSelected = episode.date == selected?.date,
                        state = EpisodeMapper.stateOf(episode, nowMs, today),
                        today = today,
                        onClick = { onSelectDate(episode.date) },
                    )
                }
                item { FooterNote() }
            }
        }

        Column(
            modifier = Modifier
                .weight(0.58f)
                .fillMaxHeight()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            if (selected != null) {
                HeroCard(
                    episode = selected,
                    state = selectedState ?: EpisodeState.REPLAY,
                    nowMs = nowMs,
                    onPlay = onPlay,
                    large = true,
                )
                TabletInfoCard(selected, selectedState ?: EpisodeState.REPLAY)
            } else {
                Text("暂时没有节目数据", style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}

@Composable
private fun HeroCard(
    episode: Episode,
    state: EpisodeState,
    nowMs: Long,
    onPlay: (Episode, Boolean) -> Unit,
    large: Boolean = false,
) {
    val live = state == EpisodeState.LIVE
    val upcoming = state == EpisodeState.UPCOMING
    val primary = Color(0xFFC8102E)
    val dateText = "${formatDateZh(episode.date)} ${weekdayZh(episode.date)}"
    val durationText = if (episode.durationSec > 0) formatDuration(episode.durationSec) else "约 30 分钟"
    val subtitle = when {
        live -> "正在直播 · CCTV-1"
        upcoming -> episode.epgStartMs?.let { countdownText(it, nowMs) } ?: "今晚 19:00 播出"
        episode.date.isBefore(dateOf(nowMs).minusDays(7)) -> "CCTV-1 · $durationText · 标清回看"
        else -> "CCTV-1 · $durationText"
    }
    val buttonText = when {
        live -> "观看直播"
        upcoming -> "今晚 19:00"
        else -> "播放回看"
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .height(if (large) 320.dp else 244.dp),
        shape = RoundedCornerShape(28.dp),
        color = primary,
        contentColor = Color.White,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.linearGradient(listOf(primary, primary.copy(alpha = 0.82f)))),
        ) {
            Icon(
                imageVector = Icons.Rounded.PlayArrow,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.12f),
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .size(if (large) 220.dp else 170.dp)
                    .padding(end = 8.dp),
            )
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Column {
                    Text(
                        text = "新闻联播",
                        style = MaterialTheme.typography.headlineMedium,
                        color = Color.White,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = dateText,
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White.copy(alpha = 0.92f),
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (live) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .background(Color.White, CircleShape),
                            )
                            Spacer(Modifier.width(7.dp))
                        }
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.92f),
                        )
                    }
                }

                Button(
                    onClick = { onPlay(episode, live) },
                    enabled = !upcoming,
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color.White,
                        contentColor = primary,
                        disabledContainerColor = Color.White.copy(alpha = 0.35f),
                        disabledContentColor = Color.White.copy(alpha = 0.75f),
                    ),
                    contentPadding = PaddingValues(horizontal = 22.dp, vertical = 14.dp),
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(buttonText, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@Composable
private fun EpisodeRow(
    episode: Episode,
    isSelected: Boolean,
    state: EpisodeState,
    today: LocalDate,
    onClick: () -> Unit,
) {
    val container = if (isSelected) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        color = container,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = relativeDayLabel(episode.date, today),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = weekdayZh(episode.date),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    text = buildString {
                        append("新闻联播")
                        if (episode.durationSec > 0) {
                            append(" · ")
                            append(formatDuration(episode.durationSec))
                        }
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            when (state) {
                EpisodeState.LIVE -> StatusChip("直播中", Color(0xFFD32F2F))
                EpisodeState.UPCOMING -> StatusChip("今晚", Color(0xFFB26A00))
                EpisodeState.REPLAY -> Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = "播放",
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

@Composable
private fun StatusChip(text: String, color: Color) {
    Row(
        modifier = Modifier
            .background(color.copy(alpha = 0.14f), RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .background(color, CircleShape),
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = text,
            color = color,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Medium,
        )
    }
}

@Composable
private fun LoadingContent(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            CircularProgressIndicator()
            Spacer(Modifier.height(14.dp))
            Text(
                text = "正在加载节目单…",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun EmptyContent(
    error: String?,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(32.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = Icons.Rounded.PlayArrow,
                contentDescription = null,
                modifier = Modifier.size(56.dp),
                tint = MaterialTheme.colorScheme.primary,
            )
            Spacer(Modifier.height(12.dp))
            Text(
                text = if (error != null) "节目单加载失败" else "暂时没有节目数据",
                style = MaterialTheme.typography.titleLarge,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = error ?: "请检查网络后重试",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(20.dp))
            Button(onClick = onRefresh) {
                Icon(Icons.Rounded.Refresh, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("重新加载")
            }
        }
    }
}

@Composable
private fun ErrorBanner(message: String, onRefresh: () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.errorContainer,
        contentColor = MaterialTheme.colorScheme.onErrorContainer,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = message,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.bodyMedium,
            )
            TextButton(
                onClick = onRefresh,
                colors = ButtonDefaults.textButtonColors(
                    contentColor = MaterialTheme.colorScheme.onErrorContainer,
                ),
            ) {
                Text("重试")
            }
        }
    }
}

@Composable
private fun TabletInfoCard(episode: Episode, state: EpisodeState) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
    ) {
        Column(modifier = Modifier.padding(24.dp)) {
            Text("关于这个节目", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(10.dp))
            Text(
                text = "《新闻联播》每天 19:00 在 CCTV-1 播出。这里可以看直播，也可以回看最近 30 天的节目。",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = when (state) {
                    EpisodeState.LIVE -> "正在直播；播出结束后可以立即回看。"
                    EpisodeState.UPCOMING -> "今晚 19:00 开始直播；播出结束后可以立即回看。"
                    EpisodeState.REPLAY -> if (episode.date == dateOf(System.currentTimeMillis())) {
                        "今天的节目已经可以回看。"
                    } else {
                        "这一期可以随时回看。"
                    }
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun FooterNote() {
    Text(
        text = "只播放《新闻联播》 · 内容来自央视网",
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp),
    )
}

@Composable
private fun AboutDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("关于团宝看新闻") },
        text = {
            Text(
                text = "这个应用只播放央视《新闻联播》。\n\n" +
                    "· 每天 19:00 可以看直播\n" +
                    "· 最近 30 天可以回看\n" +
                    "· 没有广告、没有账号、没有其他节目\n" +
                    "· 内容来自央视网\n\n" +
                    "为家人了解时事而做。",
                style = MaterialTheme.typography.bodyMedium,
            )
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("知道了")
            }
        },
    )
}

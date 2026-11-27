package com.tuanbao.news.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tuanbao.news.data.BriefEntry
import com.tuanbao.news.data.BriefParser
import com.tuanbao.news.data.Episode
import com.tuanbao.news.data.EpisodeMapper
import com.tuanbao.news.data.EpisodeState
import com.tuanbao.news.util.countdownText
import com.tuanbao.news.util.dateOf
import com.tuanbao.news.util.formatDateZh
import com.tuanbao.news.util.formatDuration
import com.tuanbao.news.util.formatTimeZh
import com.tuanbao.news.util.relativeDayLabel
import com.tuanbao.news.util.weekdayZh
import kotlinx.coroutines.launch
import java.time.LocalDate

private val CctvRed = Color(0xFFC8102E)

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
                            text = "${today.year}年${today.monthValue}月${today.dayOfMonth}日 " +
                                "${weekdayZh(today)} ${formatTimeZh(nowMs)}",
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Bold,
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
            state.loading && state.episodes.isEmpty() && state.news.isEmpty() -> {
                LoadingContent(Modifier.padding(padding))
            }

            isTablet -> {
                TabletHub(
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
                PhoneHub(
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
private fun PhoneHub(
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
            item { ErrorBanner(state.error, onRefresh) }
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

        item { SectionHeader("最近 30 天", "${state.episodes.size} 期") }
        if (state.episodes.isEmpty()) {
            item {
                Text(
                    text = "节目单暂时不可用，下面的广播和要闻仍然可以看。",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            }
        } else {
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
        }

        item { FooterNote() }
    }
}

@Composable
private fun TabletHub(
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
            .padding(horizontal = 18.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        LazyColumn(
            modifier = Modifier
                .weight(0.46f)
                .fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item { ColumnHeader("新闻联播", "视频") }
            if (state.error != null) {
                item { ErrorBanner(state.error, onRefresh) }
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
                item { SectionHeader("本期看点", "官方文字 · ${briefEntries(selected).size} 条") }
                item {
                    BriefPreview(
                        entries = briefEntries(selected).take(5),
                        onOpen = { onPlay(selected, false) },
                    )
                }
                item {
                    Text(
                        text = "查看全部 ${briefEntries(selected).size} 条 →",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onPlay(selected, false) }
                            .padding(vertical = 2.dp),
                        textAlign = TextAlign.End,
                    )
                }
                item {
                    TonightCard(
                        episode = state.episodes.firstOrNull { it.date == today },
                        state = state.episodes.firstOrNull { it.date == today }
                            ?.let { EpisodeMapper.stateOf(it, nowMs, today) },
                        nowMs = nowMs,
                    )
                }
            }
        }

        LazyColumn(
            modifier = Modifier
                .weight(0.54f)
                .fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item { SectionHeader("最近 30 天", "${state.episodes.size} 期") }
            if (state.episodes.isEmpty()) {
                item {
                    Text(
                        text = "节目单暂时不可用",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                items(state.episodes, key = { it.date.toString() }) { episode ->
                    EpisodeRow(
                        episode = episode,
                        isSelected = episode.date == selected?.date,
                        state = EpisodeMapper.stateOf(episode, nowMs, today),
                        today = today,
                        onClick = { onSelectDate(episode.date) },
                    )
                }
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
) {
    val live = state == EpisodeState.LIVE
    val upcoming = state == EpisodeState.UPCOMING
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
    val tagText = when {
        live -> "视频 · 直播"
        upcoming -> "视频 · 今晚"
        else -> "视频 · 回看"
    }
    val briefCount = briefEntries(episode).size

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .height(244.dp),
        shape = RoundedCornerShape(26.dp),
        color = CctvRed,
        contentColor = Color.White,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.linearGradient(listOf(CctvRed, CctvRed.copy(alpha = 0.82f)))),
        ) {
            Icon(
                imageVector = Icons.Rounded.PlayArrow,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.12f),
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .size(180.dp)
                    .padding(end = 8.dp),
            )

            Surface(
                shape = RoundedCornerShape(50),
                color = Color.White.copy(alpha = 0.16f),
                contentColor = Color.White,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(14.dp),
            ) {
                Text(
                    text = tagText,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(22.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Column {
                    Text(
                        text = "新闻联播",
                        style = MaterialTheme.typography.headlineMedium,
                        color = Color.White,
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = dateText,
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White.copy(alpha = 0.92f),
                    )
                    Spacer(Modifier.height(6.dp))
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
                            color = Color.White.copy(alpha = 0.9f),
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Button(
                        onClick = { onPlay(episode, live) },
                        enabled = !upcoming,
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color.White,
                            contentColor = CctvRed,
                            disabledContainerColor = Color.White.copy(alpha = 0.35f),
                            disabledContentColor = Color.White.copy(alpha = 0.75f),
                        ),
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text(buttonText, style = MaterialTheme.typography.labelLarge)
                    }
                    Spacer(Modifier.weight(1f))
                    if (briefCount > 0) {
                        Surface(
                            onClick = { if (!upcoming) onPlay(episode, live) },
                            shape = RoundedCornerShape(50),
                            color = Color.White.copy(alpha = 0.16f),
                            contentColor = Color.White,
                        ) {
                            Text(
                                text = "本期看点 $briefCount 条",
                                style = MaterialTheme.typography.labelMedium,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BriefPreview(entries: List<BriefEntry>, onOpen: () -> Unit) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpen),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) {
            if (entries.isEmpty()) {
                Text(
                    text = "本期官方文字将在节目播出后提供。",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 8.dp),
                )
            } else {
                entries.forEach { entry ->
                    Row(
                        modifier = Modifier.padding(vertical = 7.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Text(
                            text = entry.item.number.toString().padStart(2, '0'),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = CctvRed,
                            modifier = Modifier.width(26.dp),
                        )
                        Text(
                            text = entry.item.title,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TonightCard(
    episode: Episode?,
    state: EpisodeState?,
    nowMs: Long,
) {
    val title = when (state) {
        EpisodeState.LIVE -> "正在直播"
        EpisodeState.UPCOMING -> "今晚 19:00"
        EpisodeState.REPLAY -> "今天已播出"
        null -> "每天 19:00"
    }
    val subtitle = when (state) {
        EpisodeState.LIVE -> "《新闻联播》直播 · CCTV-1"
        EpisodeState.UPCOMING -> episode?.epgStartMs?.let { countdownText(it, nowMs) } ?: "《新闻联播》直播 · CCTV-1"
        EpisodeState.REPLAY -> "可以回看今天的节目"
        null -> "《新闻联播》· CCTV-1"
    }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.primaryContainer,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .background(CctvRed, CircleShape),
            )
            Spacer(Modifier.width(8.dp))
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun ColumnHeader(title: String, trailing: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .width(4.dp)
                .height(15.dp)
                .background(CctvRed, RoundedCornerShape(2.dp)),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
        )
        Spacer(Modifier.weight(1f))
        Text(
            text = trailing,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun SectionHeader(title: String, trailing: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
        )
        Spacer(Modifier.weight(1f))
        Text(
            text = trailing,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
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
        MaterialTheme.colorScheme.surface
    }
    val shape = RoundedCornerShape(16.dp)

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.10f),
                shape = shape,
            )
            .clickable(onClick = onClick),
        shape = shape,
        color = container,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 15.dp, vertical = 12.dp),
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
                EpisodeState.LIVE -> StatusChip("直播中", CctvRed)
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
                text = "正在加载今天的新闻…",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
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
private fun FooterNote() {
    Text(
        text = "《新闻联播》 · 内容来自央视网",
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
        title = { Text("关于 TBStudy") },
        text = {
            Text(
                text = "这个应用把三件事放在一起：\n\n" +
                    "· 看：《新闻联播》直播与最近 30 天回看\n" +
                    "· 听：中国之声 / FM105.5 陕西青少广播\n" +
                    "· 读：中国新闻网时政，正文在应用内阅读\n\n" +
                    "视频来自央视网，广播来自央广网 / 云听，文字来自中国新闻网。文字不做 AI 改写，并保留来源署名。\n\n" +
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

private fun briefEntries(episode: Episode): List<BriefEntry> =
    BriefParser.parse(episode.brief).mapIndexed { index, item ->
        BriefEntry(item = item, segment = null)
    }

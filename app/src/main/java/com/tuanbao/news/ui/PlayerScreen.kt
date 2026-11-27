package com.tuanbao.news.ui

import android.app.Activity
import android.graphics.Color as AndroidColor
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.tuanbao.news.data.BriefEntry
import com.tuanbao.news.data.BriefParser
import com.tuanbao.news.data.CctvRepository
import com.tuanbao.news.data.PlaybackRequest
import com.tuanbao.news.player.NewsPlayerSession
import com.tuanbao.news.util.dateOf
import com.tuanbao.news.util.formatClock
import com.tuanbao.news.util.formatDateZh
import com.tuanbao.news.util.weekdayZh
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.util.Locale

@Composable
fun PlayerScreen(
    request: PlaybackRequest,
    repository: CctvRepository,
    isTablet: Boolean,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val view = LocalView.current

    val session = remember(request) {
        NewsPlayerSession(context.applicationContext, repository, scope)
    }

    val loading by session.loading.collectAsStateWithLifecycle()
    val error by session.error.collectAsStateWithLifecycle()
    val ended by session.ended.collectAsStateWithLifecycle()
    val livePlaying by session.isLive.collectAsStateWithLifecycle()
    val timeshift by session.isTimeshift.collectAsStateWithLifecycle()
    val speed by session.speed.collectAsStateWithLifecycle()
    val segments by session.segments.collectAsStateWithLifecycle()

    var position by remember { mutableLongStateOf(0L) }
    var duration by remember { mutableLongStateOf(0L) }
    var playing by remember { mutableStateOf(false) }
    var scrubPosition by remember { mutableLongStateOf(-1L) }
    var speedMenuExpanded by remember { mutableStateOf(false) }

    val liveRequested = request is PlaybackRequest.Live
    val showingLive = livePlaying || liveRequested
    val todayDate: LocalDate = dateOf(System.currentTimeMillis())
    val isOlderThanSevenDays = request.episode.date.isBefore(todayDate.minusDays(7))
    val modeLabel = when {
        showingLive -> "直播中"
        timeshift -> "高清回看"
        isOlderThanSevenDays -> "标清回看"
        else -> "回看"
    }

    val briefItems = remember(request.episode.brief) {
        BriefParser.parse(request.episode.brief)
    }
    val entries = remember(briefItems, segments) {
        BriefParser.pair(briefItems, segments)
    }
    val canJump = !showingLive && !timeshift && segments.isNotEmpty()

    LaunchedEffect(session) {
        session.start(request.episode, liveRequested)
    }

    DisposableEffect(session) {
        onDispose { session.release() }
    }

    DisposableEffect(view) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }

    PlayerDarkStatusBar()

    LaunchedEffect(session) {
        while (true) {
            position = session.player.currentPosition.coerceAtLeast(0L)
            duration = session.player.duration.coerceAtLeast(0L)
            playing = session.player.isPlaying
            delay(400)
        }
    }

    BackHandler(onBack = onBack)

    val activeIndex = entries.indexOfLast { entry ->
        val segment = entry.segment ?: return@indexOfLast false
        position >= segment.startMs && (segment.endMs <= segment.startMs || position < segment.endMs)
    }

    if (isTablet) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black),
        ) {
            TabletPlayerTopBar(
                request = request,
                modeLabel = modeLabel,
                showingLive = showingLive,
                onBack = onBack,
            )
            Row(modifier = Modifier.weight(1f)) {
                Box(
                    modifier = Modifier
                        .weight(0.64f)
                        .fillMaxHeight(),
                ) {
                    VideoPane(
                        session = session,
                        request = request,
                        modeLabel = modeLabel,
                        loading = loading,
                        error = error,
                        ended = ended,
                        playing = playing,
                        showingLive = showingLive,
                        timeshift = timeshift,
                        speed = speed,
                        position = position,
                        duration = duration,
                        scrubPosition = scrubPosition,
                        onScrub = { scrubPosition = it },
                        onScrubFinish = {
                            if (scrubPosition >= 0) session.seekTo(scrubPosition)
                            scrubPosition = -1L
                        },
                        speedMenuExpanded = speedMenuExpanded,
                        onSpeedMenu = { speedMenuExpanded = it },
                        onSpeed = session::setPlaybackSpeed,
                        onToggle = session::togglePlayPause,
                        onRetry = session::retry,
                        onBack = onBack,
                        bottomPadding = true,
                        showTopBar = false,
                    )
                }

                Surface(
                    modifier = Modifier
                        .width(380.dp)
                        .fillMaxHeight(),
                    color = MaterialTheme.colorScheme.background,
                ) {
                    BriefPanel(
                        entries = entries,
                        activeIndex = activeIndex,
                        canJump = canJump,
                        isTablet = true,
                        onSeek = { session.seekTo(it) },
                    )
                }
            }
        }
    } else {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(0.42f),
            ) {
                VideoPane(
                    session = session,
                    request = request,
                    modeLabel = modeLabel,
                    loading = loading,
                    error = error,
                    ended = ended,
                    playing = playing,
                    showingLive = showingLive,
                    timeshift = timeshift,
                    speed = speed,
                    position = position,
                    duration = duration,
                    scrubPosition = scrubPosition,
                    onScrub = { scrubPosition = it },
                    onScrubFinish = {
                        if (scrubPosition >= 0) session.seekTo(scrubPosition)
                        scrubPosition = -1L
                    },
                    speedMenuExpanded = speedMenuExpanded,
                    onSpeedMenu = { speedMenuExpanded = it },
                    onSpeed = session::setPlaybackSpeed,
                    onToggle = session::togglePlayPause,
                    onRetry = session::retry,
                    onBack = onBack,
                    bottomPadding = false,
                    showTopBar = true,
                )
            }

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(0.58f),
                shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                color = MaterialTheme.colorScheme.background,
            ) {
                BriefPanel(
                    entries = entries,
                    activeIndex = activeIndex,
                    canJump = canJump,
                    isTablet = false,
                    onSeek = { session.seekTo(it) },
                )
            }
        }
    }
}

@Composable
private fun TabletPlayerTopBar(
    request: PlaybackRequest,
    modeLabel: String,
    showingLive: Boolean,
    onBack: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color.Black)
            .statusBarsPadding()
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBack) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = "返回",
                tint = Color.White,
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "新闻联播",
                color = Color.White,
                style = MaterialTheme.typography.titleLarge,
            )
            Text(
                text = "${formatDateZh(request.episode.date)} ${weekdayZh(request.episode.date)} · $modeLabel",
                color = Color.White.copy(alpha = 0.8f),
                style = MaterialTheme.typography.labelMedium,
            )
        }
        if (showingLive) {
            LiveBadge()
        }
    }
}

@Composable
private fun VideoPane(
    session: NewsPlayerSession,
    request: PlaybackRequest,
    modeLabel: String,
    loading: Boolean,
    error: String?,
    ended: Boolean,
    playing: Boolean,
    showingLive: Boolean,
    timeshift: Boolean,
    speed: Float,
    position: Long,
    duration: Long,
    scrubPosition: Long,
    onScrub: (Long) -> Unit,
    onScrubFinish: () -> Unit,
    speedMenuExpanded: Boolean,
    onSpeedMenu: (Boolean) -> Unit,
    onSpeed: (Float) -> Unit,
    onToggle: () -> Unit,
    onRetry: () -> Unit,
    onBack: () -> Unit,
    bottomPadding: Boolean,
    showTopBar: Boolean = true,
) {
    Box(modifier = Modifier.fillMaxSize()) {
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    player = session.player
                    useController = false
                    setShowBuffering(PlayerView.SHOW_BUFFERING_NEVER)
                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                    setShutterBackgroundColor(AndroidColor.BLACK)
                }
            },
            update = { it.player = session.player },
            modifier = Modifier.fillMaxSize(),
        )

        if (showTopBar) {
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Black.copy(alpha = 0.82f), Color.Transparent),
                        ),
                    )
                    .statusBarsPadding()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "返回",
                        tint = Color.White,
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "新闻联播",
                        color = Color.White,
                        style = MaterialTheme.typography.titleLarge,
                    )
                    Text(
                        text = "${formatDateZh(request.episode.date)} ${weekdayZh(request.episode.date)} · $modeLabel",
                        color = Color.White.copy(alpha = 0.8f),
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
                if (showingLive) {
                    LiveBadge()
                }
            }
        }

        if (loading) {
            CircularProgressIndicator(
                modifier = Modifier.align(Alignment.Center),
                color = MaterialTheme.colorScheme.primary,
            )
        }

        if (error != null) {
            Surface(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(24.dp),
                shape = RoundedCornerShape(22.dp),
                color = Color(0xF2201A19),
            ) {
                Column(
                    modifier = Modifier.padding(22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = "暂时无法播放",
                        color = Color.White,
                        style = MaterialTheme.typography.titleLarge,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = error,
                        color = Color.White.copy(alpha = 0.75f),
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(16.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(onClick = onRetry) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("重试")
                        }
                        OutlinedButton(
                            onClick = onBack,
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                        ) {
                            Text("返回")
                        }
                    }
                }
            }
        }

        if (ended && error == null) {
            Surface(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(24.dp),
                shape = RoundedCornerShape(22.dp),
                color = Color(0xF2201A19),
            ) {
                Column(
                    modifier = Modifier.padding(22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = "本期节目播放完了",
                        color = Color.White,
                        style = MaterialTheme.typography.titleLarge,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "新闻联播 · ${formatDateZh(request.episode.date)}",
                        color = Color.White.copy(alpha = 0.75f),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Spacer(Modifier.height(16.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (!showingLive) {
                            Button(onClick = onRetry) { Text("重新播放") }
                        }
                        OutlinedButton(
                            onClick = onBack,
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                        ) {
                            Text("返回首页")
                        }
                    }
                }
            }
        }

        if (!loading && error == null && !ended) {
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, Color.Black.copy(alpha = 0.9f)),
                        ),
                    )
                    .then(if (bottomPadding) Modifier.navigationBarsPadding() else Modifier)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            ) {
                if (duration > 0 && !showingLive && !timeshift) {
                    val shownPosition = if (scrubPosition >= 0) scrubPosition else position
                    Slider(
                        value = shownPosition.toFloat().coerceIn(0f, duration.toFloat()),
                        onValueChange = { onScrub(it.toLong()) },
                        onValueChangeFinished = onScrubFinish,
                        valueRange = 0f..duration.toFloat().coerceAtLeast(1f),
                        colors = SliderDefaults.colors(
                            thumbColor = Color.White,
                            activeTrackColor = MaterialTheme.colorScheme.primary,
                            inactiveTrackColor = Color.White.copy(alpha = 0.3f),
                        ),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = formatClock(shownPosition),
                            color = Color.White,
                            style = MaterialTheme.typography.labelMedium,
                        )
                        Text(
                            text = formatClock(duration),
                            color = Color.White.copy(alpha = 0.7f),
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(
                        onClick = onToggle,
                        modifier = Modifier.size(52.dp),
                    ) {
                        Icon(
                            imageVector = if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (playing) "暂停" else "播放",
                            tint = Color.White,
                            modifier = Modifier.size(36.dp),
                        )
                    }
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = when {
                            showingLive -> "直播 · CCTV-1"
                            timeshift -> "高清回看 · 从 19:00 开始"
                            else -> "《新闻联播》"
                        },
                        color = Color.White.copy(alpha = 0.85f),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f),
                    )
                    if (!showingLive && !timeshift) {
                        Box {
                            TextButton(
                                onClick = { onSpeedMenu(true) },
                                colors = ButtonDefaults.textButtonColors(contentColor = Color.White),
                            ) {
                                Text(speedLabel(speed), style = MaterialTheme.typography.labelLarge)
                                Icon(
                                    imageVector = Icons.Rounded.ArrowDropDown,
                                    contentDescription = "倍速",
                                    tint = Color.White,
                                )
                            }
                            DropdownMenu(
                                expanded = speedMenuExpanded,
                                onDismissRequest = { onSpeedMenu(false) },
                            ) {
                                SPEED_OPTIONS.forEach { option ->
                                    DropdownMenuItem(
                                        text = { Text(speedLabel(option)) },
                                        onClick = {
                                            onSpeed(option)
                                            onSpeedMenu(false)
                                        },
                                        trailingIcon = {
                                            if (option == speed) {
                                                Icon(Icons.Rounded.Check, contentDescription = null)
                                            }
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BriefPanel(
    entries: List<BriefEntry>,
    activeIndex: Int,
    canJump: Boolean,
    isTablet: Boolean,
    onSeek: (Long) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = if (isTablet) 18.dp else 18.dp),
    ) {
        if (!isTablet) {
            Box(
                modifier = Modifier
                    .padding(top = 9.dp)
                    .width(38.dp)
                    .height(4.dp)
                    .background(Color(0xFFE2D2CE), RoundedCornerShape(3.dp))
                    .align(Alignment.CenterHorizontally),
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = if (isTablet) 20.dp else 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "本期看点",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.width(8.dp))
            Surface(
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.primaryContainer,
            ) {
                Text(
                    text = "文字版",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }
        }
        Text(
            text = buildString {
                append("央视官方节目简介 · 共 ")
                append(entries.size)
                append(" 条")
                if (canJump) append(" · 点击标题跳到对应片段")
            },
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp),
        )

        if (entries.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "这一期暂无官方文字简介。\n节目播出后，央视网会补充本期节目主要内容。",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(24.dp),
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = PaddingValues(top = 8.dp, bottom = 8.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                itemsIndexed(entries) { index, entry ->
                    BriefRow(
                        entry = entry,
                        active = index == activeIndex,
                        canJump = canJump,
                        onClick = {
                            entry.segment?.let { onSeek(it.startMs) }
                        },
                    )
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = if (canJump) "点击条目跳转" else "官方文字 · 不做改写",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = "官方文字 · 共 ${entries.size} 条",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun BriefRow(
    entry: BriefEntry,
    active: Boolean,
    canJump: Boolean,
    onClick: () -> Unit,
) {
    val segment = entry.segment
    val clickable = canJump && segment != null
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                if (active) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                RoundedCornerShape(12.dp),
            )
            .clickable(enabled = clickable, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 8.dp),
    ) {
        Row(verticalAlignment = Alignment.Top) {
            Text(
                text = if (segment != null) formatSegmentClock(segment.startMs) else entry.item.number.toString().padStart(2, '0'),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = if (segment != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.width(42.dp),
            )
            Text(
                text = entry.item.title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
        entry.item.subItems.forEach { sub ->
            Text(
                text = sub,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 42.dp, top = 2.dp),
            )
        }
        if (active) {
            Text(
                text = "正在播放",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(start = 42.dp, top = 2.dp),
            )
        }
    }
}

private val SPEED_OPTIONS = listOf(1.0f, 1.5f, 2.0f)

private fun formatSegmentClock(ms: Long): String = formatClock((ms + 500L).coerceAtLeast(0L))

private fun speedLabel(speed: Float): String = String.format(Locale.US, "%.1fx", speed)

@Composable
private fun LiveBadge() {
    Row(
        modifier = Modifier
            .background(Color(0xFFD32F2F), RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .background(Color.White, CircleShape),
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = "直播",
            color = Color.White,
            style = MaterialTheme.typography.labelMedium,
        )
    }
}

@Composable
private fun PlayerDarkStatusBar() {
    val view = LocalView.current
    val activity = LocalContext.current as? Activity
    val darkTheme = isSystemInDarkTheme()
    DisposableEffect(view) {
        val controller = activity?.window?.let { WindowCompat.getInsetsController(it, view) }
        controller?.isAppearanceLightStatusBars = false
        onDispose { controller?.isAppearanceLightStatusBars = !darkTheme }
    }
}

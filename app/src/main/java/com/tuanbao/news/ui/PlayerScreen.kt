package com.tuanbao.news.ui

import android.graphics.Color as AndroidColor
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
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

    LaunchedEffect(session) {
        while (true) {
            position = session.player.currentPosition.coerceAtLeast(0L)
            duration = session.player.duration.coerceAtLeast(0L)
            playing = session.player.isPlaying
            delay(400)
        }
    }

    BackHandler(onBack = onBack)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black),
    ) {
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

        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Black.copy(alpha = 0.8f), Color.Transparent),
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

        if (loading) {
            CircularProgressIndicator(
                modifier = Modifier.align(Alignment.Center),
                color = MaterialTheme.colorScheme.primary,
            )
        }

        val errorText = error
        if (errorText != null) {
            Surface(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(32.dp),
                shape = RoundedCornerShape(24.dp),
                color = Color(0xF2201A19),
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = "暂时无法播放",
                        color = Color.White,
                        style = MaterialTheme.typography.titleLarge,
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = errorText,
                        color = Color.White.copy(alpha = 0.75f),
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(20.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Button(onClick = { session.retry() }) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("重试")
                        }
                        OutlinedButton(
                            onClick = onBack,
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = Color.White,
                            ),
                        ) {
                            Text("返回")
                        }
                    }
                }
            }
        }

        if (ended && errorText == null) {
            Surface(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(32.dp),
                shape = RoundedCornerShape(24.dp),
                color = Color(0xF2201A19),
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = "本期节目播放完了",
                        color = Color.White,
                        style = MaterialTheme.typography.titleLarge,
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "新闻联播 · ${formatDateZh(request.episode.date)}",
                        color = Color.White.copy(alpha = 0.75f),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Spacer(Modifier.height(20.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        if (!showingLive) {
                            Button(onClick = { session.retry() }) {
                                Text("重新播放")
                            }
                        }
                        OutlinedButton(
                            onClick = onBack,
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = Color.White,
                            ),
                        ) {
                            Text("返回列表")
                        }
                    }
                }
            }
        }

        if (!loading && errorText == null && !ended) {
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, Color.Black.copy(alpha = 0.88f)),
                        ),
                    )
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 16.dp),
            ) {
                if (duration > 0 && !showingLive && !timeshift) {
                    val shownPosition = if (scrubPosition >= 0) scrubPosition else position
                    Slider(
                        value = shownPosition.toFloat().coerceIn(0f, duration.toFloat()),
                        onValueChange = { scrubPosition = it.toLong() },
                        onValueChangeFinished = {
                            if (scrubPosition >= 0) {
                                session.player.seekTo(scrubPosition)
                            }
                            scrubPosition = -1L
                        },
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
                        onClick = { session.togglePlayPause() },
                        modifier = Modifier.size(56.dp),
                    ) {
                        Icon(
                            imageVector = if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (playing) "暂停" else "播放",
                            tint = Color.White,
                            modifier = Modifier.size(40.dp),
                        )
                    }
                    Spacer(Modifier.width(8.dp))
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
                                onClick = { speedMenuExpanded = true },
                                colors = ButtonDefaults.textButtonColors(
                                    contentColor = Color.White,
                                ),
                            ) {
                                Text(
                                    text = speedLabel(speed),
                                    style = MaterialTheme.typography.labelLarge,
                                )
                                Icon(
                                    imageVector = Icons.Rounded.ArrowDropDown,
                                    contentDescription = "倍速",
                                    tint = Color.White,
                                )
                            }
                            DropdownMenu(
                                expanded = speedMenuExpanded,
                                onDismissRequest = { speedMenuExpanded = false },
                            ) {
                                SPEED_OPTIONS.forEach { option ->
                                    DropdownMenuItem(
                                        text = { Text(speedLabel(option)) },
                                        onClick = {
                                            session.setPlaybackSpeed(option)
                                            speedMenuExpanded = false
                                        },
                                        trailingIcon = {
                                            if (option == speed) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Check,
                                                    contentDescription = null,
                                                )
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

private val SPEED_OPTIONS = listOf(1.0f, 1.5f, 2.0f)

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

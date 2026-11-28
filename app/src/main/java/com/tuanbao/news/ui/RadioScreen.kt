package com.tuanbao.news.ui

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tuanbao.news.data.RadioCatalog
import com.tuanbao.news.data.RadioRepository
import com.tuanbao.news.data.RadioStation
import com.tuanbao.news.player.RadioController

private val RadioBackground = Color(0xFF0D0C0D)
private val RadioRed = Color(0xFFC8102E)

/**
 * The 广播 tab shows both stations at once:
 * - phone: 中国之声 on the top half, FM105.5 on the bottom half;
 * - tablet: 中国之声 on the left, FM105.5 on the right.
 *
 * There are no station tabs. Only one station plays at a time; tapping the
 * other half switches playback.
 */
@Composable
fun RadioScreen(
    isTablet: Boolean,
    repository: RadioRepository,
    embedded: Boolean = false,
    onBack: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val controller = remember { RadioController(context.applicationContext) }
    var activeStation by remember { mutableStateOf<RadioStation?>(null) }
    var requestStation by remember { mutableStateOf<RadioStation?>(null) }
    var initialized by remember { mutableStateOf(false) }
    var resolving by remember { mutableStateOf(false) }
    var resolveError by remember { mutableStateOf<String?>(null) }
    var attempt by remember { mutableIntStateOf(0) }

    val connected by controller.connected.collectAsStateWithLifecycle()
    val playing by controller.playing.collectAsStateWithLifecycle()
    val controllerLoading by controller.loading.collectAsStateWithLifecycle()
    val controllerError by controller.error.collectAsStateWithLifecycle()
    val mediaId by controller.mediaId.collectAsStateWithLifecycle()

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) {}

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        controller.connect()
    }

    DisposableEffect(controller) {
        onDispose { controller.release() }
    }

    LaunchedEffect(connected, mediaId) {
        if (!connected || initialized) return@LaunchedEffect
        val existing = RadioCatalog.all.firstOrNull { it.id == mediaId }
        if (existing != null) {
            activeStation = existing
        } else {
            val first = RadioCatalog.chinaVoice
            activeStation = first
            requestStation = first
            attempt++
        }
        initialized = true
    }

    LaunchedEffect(requestStation, attempt) {
        val station = requestStation ?: return@LaunchedEffect
        if (!connected) return@LaunchedEffect
        resolving = true
        resolveError = null
        try {
            val url = repository.resolveStream(station)
            controller.play(url, station)
        } catch (_: Throwable) {
            resolveError = "暂时无法收听，请检查网络后重试"
        } finally {
            resolving = false
        }
    }

    DarkStatusBar()

    if (!embedded && onBack != null) {
        BackHandler(onBack = onBack)
    }

    val currentError = resolveError ?: controllerError
    val currentLoading = resolving || controllerLoading

    fun onStationAction(station: RadioStation) {
        if (!connected) return
        val isActive = activeStation?.id == station.id
        when {
            !isActive -> {
                activeStation = station
                requestStation = station
                attempt++
            }
            currentError != null -> {
                requestStation = station
                attempt++
            }
            currentLoading -> Unit
            else -> controller.togglePlayPause()
        }
    }

    if (isTablet) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .background(RadioBackground)
                .statusBarsPadding()
                .then(if (embedded) Modifier else Modifier.navigationBarsPadding())
                .padding(horizontal = 18.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            RadioCatalog.all.forEach { station ->
                val active = activeStation?.id == station.id
                StationPanel(
                    station = station,
                    active = active,
                    playing = active && playing,
                    loading = active && currentLoading,
                    error = if (active) currentError else null,
                    isTablet = true,
                    onPlay = { onStationAction(station) },
                    onRetry = {
                        activeStation = station
                        requestStation = station
                        attempt++
                    },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                )
            }
        }
    } else {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(RadioBackground)
                .statusBarsPadding()
                .then(if (embedded) Modifier else Modifier.navigationBarsPadding())
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            RadioCatalog.all.forEach { station ->
                val active = activeStation?.id == station.id
                StationPanel(
                    station = station,
                    active = active,
                    playing = active && playing,
                    loading = active && currentLoading,
                    error = if (active) currentError else null,
                    isTablet = false,
                    onPlay = { onStationAction(station) },
                    onRetry = {
                        activeStation = station
                        requestStation = station
                        attempt++
                    },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
private fun StationPanel(
    station: RadioStation,
    active: Boolean,
    playing: Boolean,
    loading: Boolean,
    error: String?,
    isTablet: Boolean,
    onPlay: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(if (isTablet) 28.dp else 22.dp)
    Box(
        modifier = modifier
            .clip(shape)
            .background(
                Brush.linearGradient(
                    listOf(
                        Color(0xFF1A1517),
                        Color(0xFF0D0C0D),
                        Color(0xFF14090C),
                    ),
                ),
            )
            .border(
                width = if (active) 1.5.dp else 1.dp,
                color = if (active) RadioRed else Color.White.copy(alpha = 0.07f),
                shape = shape,
            )
            .padding(if (isTablet) 24.dp else 14.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = station.broadcaster,
                        color = RadioRed,
                        style = if (isTablet) {
                            MaterialTheme.typography.labelLarge
                        } else {
                            MaterialTheme.typography.labelMedium
                        },
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = station.name,
                        color = Color.White,
                        style = if (isTablet) {
                            MaterialTheme.typography.headlineMedium
                        } else {
                            MaterialTheme.typography.titleMedium
                        },
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 3.dp),
                    )
                    Text(
                        text = station.subtitle,
                        color = Color.White.copy(alpha = 0.48f),
                        style = if (isTablet) {
                            MaterialTheme.typography.labelLarge
                        } else {
                            MaterialTheme.typography.labelMedium
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
                Spacer(Modifier.width(8.dp))
                LiveBadge()
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                StationDisc(
                    station = station,
                    size = if (isTablet) 158.dp else 80.dp,
                )
                Text(
                    text = station.description,
                    color = Color.White.copy(alpha = 0.58f),
                    style = if (isTablet) {
                        MaterialTheme.typography.bodyMedium
                    } else {
                        MaterialTheme.typography.labelMedium
                    },
                    textAlign = TextAlign.Center,
                    maxLines = if (isTablet) 2 else 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = if (isTablet) 12.dp else 7.dp),
                )
                Text(
                    text = "直播信号来自${station.streamSource}",
                    color = Color.White.copy(alpha = 0.38f),
                    style = MaterialTheme.typography.labelMedium,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 3.dp),
                )
                if (active && error != null) {
                    Text(
                        text = error,
                        color = Color.White.copy(alpha = 0.7f),
                        style = MaterialTheme.typography.labelMedium,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 5.dp),
                    )
                    Text(
                        text = "重试",
                        color = RadioRed,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .clickable(onClick = onRetry)
                            .padding(horizontal = 10.dp, vertical = 3.dp),
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PlayButton(
                    playing = active && playing,
                    size = if (isTablet) 58.dp else 44.dp,
                    onClick = onPlay,
                )
                Spacer(Modifier.width(11.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = when {
                            !active -> "点击收听"
                            loading -> "正在连接…"
                            error != null -> "暂时无法收听"
                            playing -> "正在收听"
                            else -> "已暂停"
                        },
                        color = Color.White,
                        style = if (isTablet) {
                            MaterialTheme.typography.titleMedium
                        } else {
                            MaterialTheme.typography.bodyMedium
                        },
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = if (active) "直播 · 无回听" else station.shortName,
                        color = Color.White.copy(alpha = 0.4f),
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
                if (active && playing) {
                    Equalizer(
                        modifier = Modifier
                            .height(if (isTablet) 30.dp else 24.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun StationDisc(station: RadioStation, size: Dp) {
    val compact = size <= 90.dp
    val titleSize = when {
        compact && station.name.length > 4 -> 10.sp
        compact -> 12.sp
        station.name.length > 4 -> 21.sp
        else -> 25.sp
    }
    val lineSize = if (compact) 4.5.sp else 7.sp
    val lineSpacing = if (compact) 0.5.sp else 1.4.sp

    Box(
        modifier = Modifier
            .size(size)
            .background(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFFE83552), Color(0xFFB60D28), Color(0xFF7F0818)),
                ),
                shape = CircleShape,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = station.name,
                color = Color.White,
                fontSize = titleSize,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = station.discLine,
                color = Color.White.copy(alpha = 0.65f),
                fontSize = lineSize,
                letterSpacing = lineSpacing,
                modifier = Modifier.padding(top = if (compact) 2.dp else 5.dp),
            )
        }
    }
}

@Composable
private fun Equalizer(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "radio-eq")
    val heights = listOf(8, 17, 26, 13, 21, 10)
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        heights.forEachIndexed { index, base ->
            val animated by transition.animateFloat(
                initialValue = base * 0.45f,
                targetValue = base.toFloat(),
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 460 + index * 90, easing = LinearEasing),
                    repeatMode = RepeatMode.Reverse,
                ),
                label = "bar-$index",
            )
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(animated.dp)
                    .background(RadioRed.copy(alpha = 0.85f), RoundedCornerShape(2.dp)),
            )
        }
    }
}

@Composable
private fun LiveBadge() {
    Row(
        modifier = Modifier
            .background(RadioRed, RoundedCornerShape(50))
            .padding(horizontal = 9.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .background(Color.White, CircleShape),
        )
        Spacer(Modifier.width(5.dp))
        Text(
            text = "直播",
            color = Color.White,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
private fun PlayButton(playing: Boolean, size: Dp, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = Color.White,
        modifier = Modifier.size(size),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                contentDescription = if (playing) "暂停" else "播放",
                tint = RadioBackground,
                modifier = Modifier.size(size * 0.52f),
            )
        }
    }
}

@Composable
private fun DarkStatusBar() {
    val view = LocalView.current
    val activity = LocalContext.current as? Activity
    val darkTheme = isSystemInDarkTheme()
    DisposableEffect(view) {
        val controller = activity?.window?.let { WindowCompat.getInsetsController(it, view) }
        controller?.isAppearanceLightStatusBars = false
        onDispose { controller?.isAppearanceLightStatusBars = !darkTheme }
    }
}

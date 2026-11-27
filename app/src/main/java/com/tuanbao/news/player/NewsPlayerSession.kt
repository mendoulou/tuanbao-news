package com.tuanbao.news.player

import android.content.Context
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.ConcatenatingMediaSource
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import com.tuanbao.news.data.CctvRepository
import com.tuanbao.news.data.Episode
import com.tuanbao.news.data.MediaSegment
import com.tuanbao.news.data.PlaybackSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Owns the ExoPlayer instance and the live / timeshift / VOD fallback chain.
 */
class NewsPlayerSession(
    context: Context,
    private val repository: CctvRepository,
    private val scope: CoroutineScope,
) {

    private val dataSourceFactory = DefaultHttpDataSource.Factory()
        .setUserAgent(USER_AGENT)
        .setDefaultRequestProperties(mapOf("Referer" to "https://tv.cctv.com/"))
        .setAllowCrossProtocolRedirects(true)
        .setConnectTimeoutMs(15_000)
        .setReadTimeoutMs(30_000)

    val player: ExoPlayer = ExoPlayer.Builder(context)
        .setMediaSourceFactory(DefaultMediaSourceFactory(dataSourceFactory))
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                .setUsage(C.USAGE_MEDIA)
                .build(),
            true,
        )
        .setHandleAudioBecomingNoisy(true)
        .build()

    val loading = MutableStateFlow(false)
    val error = MutableStateFlow<String?>(null)
    val ended = MutableStateFlow(false)
    val isLive = MutableStateFlow(false)
    val isTimeshift = MutableStateFlow(false)
    val segments = MutableStateFlow<List<MediaSegment>>(emptyList())

    private val preferences = context.getSharedPreferences("player", Context.MODE_PRIVATE)
    val speed = MutableStateFlow(preferences.getFloat(KEY_SPEED, 1f))

    private var urls: List<String> = emptyList()
    private var urlIndex = 0
    private var episode: Episode? = null
    private var timeshift = false
    private var usedVodFallback = false
    private var endWatcher: Job? = null

    init {
        // Keep the stream friendly to low-end devices and the emulator's
        // software decoder: prefer 576p over the 720p variant.
        player.trackSelectionParameters = player.trackSelectionParameters
            .buildUpon()
            .setMaxVideoSize(1024, 576)
            .setMaxVideoBitrate(1_400_000)
            .build()
        player.setPlaybackSpeed(speed.value)

        player.addListener(object : Player.Listener {
            override fun onPlayerError(error: PlaybackException) {
                fallback()
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_ENDED) {
                    ended.value = true
                }
            }
        })
    }

    fun start(episode: Episode, live: Boolean) {
        this.episode = episode
        ended.value = false
        error.value = null
        usedVodFallback = false
        endWatcher?.cancel()

        scope.launch {
            loading.value = true
            try {
                val source = repository.resolvePlayback(episode, live)
                play(source)
            } catch (_: Throwable) {
                error.value = "暂时无法播放，请稍后重试"
            } finally {
                loading.value = false
            }
        }
    }

    private fun play(source: PlaybackSource) {
        error.value = null
        when (source) {
            is PlaybackSource.Failed -> {
                error.value = source.message
                return
            }

            is PlaybackSource.Live -> {
                timeshift = false
                isLive.value = true
                isTimeshift.value = false
                segments.value = emptyList()
                setUrls(source.urls)
                prepareSingle(0)
                player.setPlaybackSpeed(1f)
                val endMs = episode?.epgEndMs
                if (endMs != null) {
                    watchWallClockEnd(endMs - System.currentTimeMillis())
                }
            }

            is PlaybackSource.Timeshift -> {
                timeshift = true
                isLive.value = false
                isTimeshift.value = true
                segments.value = emptyList()
                setUrls(source.urls)
                prepareSingle(0)
                player.setPlaybackSpeed(1f)
                watchEnd((source.endMs - source.startMs).coerceAtLeast(0L))
            }

            is PlaybackSource.Vod -> {
                timeshift = false
                isLive.value = false
                isTimeshift.value = false
                segments.value = source.segments
                setUrls(source.urls)
                prepareSingle(0)
                player.setPlaybackSpeed(speed.value)
            }

            is PlaybackSource.Chapters -> {
                timeshift = false
                isLive.value = false
                isTimeshift.value = false
                segments.value = source.segments
                setUrls(source.urls)
                prepareChapters(source.urls)
                player.setPlaybackSpeed(speed.value)
            }
        }
    }

    private fun setUrls(list: List<String>) {
        urls = list.filter { it.isNotBlank() }
        urlIndex = 0
    }

    private fun prepareSingle(index: Int) {
        if (urls.isEmpty()) {
            error.value = "暂时无法播放"
            return
        }
        val safeIndex = index.coerceIn(urls.indices)
        urlIndex = safeIndex
        player.setMediaItem(MediaItem.fromUri(urls[safeIndex]))
        player.prepare()
        player.playWhenReady = true
    }

    private fun prepareChapters(chapters: List<String>) {
        if (chapters.isEmpty()) {
            error.value = "暂时无法播放"
            return
        }
        val sources = chapters.map {
            ProgressiveMediaSource.Factory(dataSourceFactory)
                .createMediaSource(MediaItem.fromUri(it))
        }
        player.setMediaSource(ConcatenatingMediaSource(*sources.toTypedArray()))
        player.prepare()
        player.playWhenReady = true
    }

    private fun watchEnd(durationMs: Long) {
        endWatcher?.cancel()
        if (durationMs <= 0L) return
        endWatcher = scope.launch {
            while (isActive) {
                delay(1_000)
                if (player.currentPosition >= durationMs - 2_000) {
                    player.pause()
                    ended.value = true
                    break
                }
            }
        }
    }

    private fun watchWallClockEnd(remainingMs: Long) {
        endWatcher?.cancel()
        if (remainingMs <= 0L) {
            ended.value = true
            return
        }
        endWatcher = scope.launch {
            delay(remainingMs)
            player.pause()
            ended.value = true
        }
    }

    private fun fallback() {
        if (urlIndex + 1 < urls.size) {
            prepareSingle(urlIndex + 1)
            return
        }

        val guid = episode?.guid
        if (timeshift && !usedVodFallback && guid != null && guid.isNotBlank()) {
            usedVodFallback = true
            scope.launch {
                loading.value = true
                val source = repository.resolveVod(guid)
                loading.value = false
                if (source is PlaybackSource.Vod || source is PlaybackSource.Chapters) {
                    play(source)
                } else {
                    error.value = "这一段暂时无法回看"
                }
            }
            return
        }

        error.value = "播放失败，请检查网络后重试"
    }

    fun togglePlayPause() {
        if (player.isPlaying) player.pause() else player.play()
    }

    fun seekTo(positionMs: Long) {
        player.seekTo(positionMs.coerceAtLeast(0L))
    }

    fun setPlaybackSpeed(value: Float) {
        val safe = value.coerceIn(1f, 2f)
        speed.value = safe
        preferences.edit().putFloat(KEY_SPEED, safe).apply()
        if (!isLive.value && !isTimeshift.value) {
            player.setPlaybackSpeed(safe)
        }
    }

    fun retry() {
        val current = episode ?: return
        if (isLive.value) {
            val end = current.epgEndMs
            if (end != null && System.currentTimeMillis() >= end) {
                ended.value = true
                return
            }
        }
        start(current, isLive.value)
    }

    fun release() {
        endWatcher?.cancel()
        player.release()
    }

    companion object {
        private const val KEY_SPEED = "playback_speed"

        private const val USER_AGENT =
            "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 " +
                "(KHTML, like Gecko) Chrome/155.0.0.0 Safari/537.36"
    }
}

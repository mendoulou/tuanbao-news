package com.tuanbao.news.player

import android.content.Context
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * A small, screen-scoped audio player for a live radio stream.
 * It intentionally has no seek bar and no speed control.
 */
class RadioPlayerSession(context: Context) {

    private val dataSourceFactory = DefaultHttpDataSource.Factory()
        .setUserAgent(USER_AGENT)
        .setAllowCrossProtocolRedirects(true)
        .setConnectTimeoutMs(15_000)
        .setReadTimeoutMs(30_000)

    val player: ExoPlayer = ExoPlayer.Builder(context)
        .setMediaSourceFactory(DefaultMediaSourceFactory(dataSourceFactory))
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setContentType(C.AUDIO_CONTENT_TYPE_SPEECH)
                .setUsage(C.USAGE_MEDIA)
                .build(),
            true,
        )
        .setHandleAudioBecomingNoisy(true)
        .build()

    val playing = MutableStateFlow(false)
    val loading = MutableStateFlow(true)
    val error = MutableStateFlow<String?>(null)

    private var currentUrl: String? = null

    init {
        player.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                playing.value = isPlaying
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                loading.value = playbackState == Player.STATE_BUFFERING
                if (playbackState == Player.STATE_READY) error.value = null
            }

            override fun onPlayerError(error: PlaybackException) {
                loading.value = false
                this@RadioPlayerSession.error.value = "暂时无法收听，请检查网络后重试"
            }
        })
    }

    fun play(url: String) {
        currentUrl = url
        error.value = null
        player.stop()
        player.clearMediaItems()
        player.setMediaItem(MediaItem.fromUri(url))
        player.prepare()
        player.playWhenReady = true
    }

    fun stop() {
        player.stop()
        player.clearMediaItems()
        playing.value = false
        loading.value = false
        error.value = null
    }

    fun togglePlayPause() {
        if (player.isPlaying) {
            player.pause()
        } else {
            if (player.mediaItemCount == 0) {
                currentUrl?.let { play(it) }
            } else {
                player.play()
            }
        }
    }

    fun retry() {
        currentUrl?.let { play(it) }
    }

    fun release() {
        player.release()
    }

    companion object {
        private const val USER_AGENT =
            "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 " +
                "(KHTML, like Gecko) Chrome/155.0.0.0 Safari/537.36"
    }
}

package com.tuanbao.news.player

import android.content.ComponentName
import android.content.Context
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import com.tuanbao.news.data.RadioStation
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * UI-side connection to the background RadioPlaybackService.
 *
 * Releasing this controller does not stop playback; the service keeps the
 * player alive for screen-off listening.
 */
class RadioController(context: Context) {

    private val appContext = context.applicationContext
    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var controller: MediaController? = null

    val connected = MutableStateFlow(false)
    val playing = MutableStateFlow(false)
    val loading = MutableStateFlow(true)
    val error = MutableStateFlow<String?>(null)
    val mediaId = MutableStateFlow<String?>(null)

    private val listener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            playing.value = isPlaying
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            loading.value = playbackState == Player.STATE_BUFFERING
            if (playbackState == Player.STATE_READY) error.value = null
        }

        override fun onPlayerError(playerError: PlaybackException) {
            loading.value = false
            error.value = "暂时无法收听，请检查网络后重试"
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            mediaId.value = mediaItem?.mediaId
        }
    }

    fun connect() {
        if (controllerFuture != null) return

        val token = SessionToken(
            appContext,
            ComponentName(appContext, RadioPlaybackService::class.java),
        )
        val future = MediaController.Builder(appContext, token).buildAsync()
        controllerFuture = future

        future.addListener(
            {
                runCatching { future.get() }.onSuccess { mediaController ->
                    controller = mediaController
                    mediaController.addListener(listener)
                    mediaId.value = mediaController.currentMediaItem?.mediaId
                    playing.value = mediaController.isPlaying
                    loading.value = mediaController.playbackState == Player.STATE_BUFFERING
                    connected.value = true
                }.onFailure {
                    error.value = "无法连接广播服务"
                }
            },
            ContextCompat.getMainExecutor(appContext),
        )
    }

    fun play(url: String, station: RadioStation) {
        val mediaController = controller ?: return
        runCatching {
            error.value = null
            val item = MediaItem.Builder()
                .setUri(url)
                .setMediaId(station.id)
                .setMediaMetadata(
                    MediaMetadata.Builder()
                        .setTitle(station.name)
                        .setArtist(station.subtitle)
                        .build(),
                )
                .build()
            mediaController.setMediaItem(item)
            mediaController.prepare()
            mediaController.play()
        }.onFailure {
            error.value = "暂时无法收听，请检查网络后重试"
        }
    }

    fun togglePlayPause() {
        val mediaController = controller ?: return
        if (mediaController.isPlaying) mediaController.pause() else mediaController.play()
    }

    fun release() {
        controller?.removeListener(listener)
        controllerFuture?.let { MediaController.releaseFuture(it) }
        controller = null
        controllerFuture = null
        connected.value = false
    }
}

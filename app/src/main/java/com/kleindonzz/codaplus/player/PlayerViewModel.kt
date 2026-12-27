package com.kleindonzz.codaplus.player

import android.app.Application
import android.content.ComponentName
import android.net.Uri
import android.os.Bundle
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import com.kleindonzz.codaplus.data.LibraryStore
import com.kleindonzz.codaplus.data.Track
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class PlayerUiState(
    val connected: Boolean = false,
    val queue: List<Track> = emptyList(),
    val currentIndex: Int = -1,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val shuffle: Boolean = false,
    val repeatMode: Int = Player.REPEAT_MODE_OFF,
    val likedIds: List<String> = emptyList(),
    val recentIds: List<String> = emptyList(),
) {
    val current: Track? get() = queue.getOrNull(currentIndex)
}

/**
 * UI 侧播放控制：通过 MediaController 连接 [PlaybackService]。
 * 队列即播放器时间线，待播清单三段（历史/正在播放/即将播放）由此划分。
 */
class PlayerViewModel(app: Application) : AndroidViewModel(app) {
    private val library = LibraryStore(app)
    private val _state = MutableStateFlow(
        PlayerUiState(likedIds = library.likedIds(), recentIds = library.recentIds())
    )
    val state: StateFlow<PlayerUiState> = _state.asStateFlow()

    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var controller: MediaController? = null
    private var ticker: Job? = null

    private val listener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) = syncFromPlayer()
    }

    init {
        val token = SessionToken(
            app,
            ComponentName(app, PlaybackService::class.java),
        )
        controllerFuture = MediaController.Builder(app, token).buildAsync().also { future ->
            future.addListener(
                {
                    runCatching { future.get() }.getOrNull()?.let { c ->
                        controller = c
                        c.addListener(listener)
                        syncFromPlayer()
                        startTicker()
                    }
                },
                ContextCompat.getMainExecutor(app),
            )
        }
    }

    /** 以 [tracks] 为新队列从 [startIndex] 开始播放（点歌单/搜索结果时）。 */
    fun playTracks(tracks: List<Track>, startIndex: Int) {
        val c = controller ?: return
        if (tracks.isEmpty()) return
        c.setMediaItems(
            tracks.map { it.toMediaItem() },
            startIndex.coerceIn(tracks.indices),
            /* startPositionMs = */ 0L,
        )
        c.prepare()
        c.play()
    }

    fun playQueueIndex(index: Int) {
        val c = controller ?: return
        if (index !in 0 until c.mediaItemCount) return
        c.seekTo(index, 0L)
        c.play()
    }

    /** 加入待播清单末尾；队列为空时直接播放。 */
    fun addToQueue(track: Track) {
        val c = controller ?: return
        if (c.mediaItemCount == 0) {
            playTracks(listOf(track), 0)
        } else {
            c.addMediaItem(track.toMediaItem())
        }
    }

    fun removeQueueIndex(index: Int) {
        val c = controller ?: return
        if (index in 0 until c.mediaItemCount) c.removeMediaItem(index)
    }

    fun togglePlayPause() {
        val c = controller ?: return
        if (c.isPlaying) c.pause() else c.play()
    }

    fun next() = controller?.seekToNextMediaItem()
    fun previous() = controller?.seekToPreviousMediaItem()

    fun seekTo(positionMs: Long) {
        controller?.seekTo(positionMs.coerceAtLeast(0L))
        syncFromPlayer()
    }

    fun toggleShuffle() {
        val c = controller ?: return
        c.shuffleModeEnabled = !c.shuffleModeEnabled
    }

    fun cycleRepeat() {
        val c = controller ?: return
        c.repeatMode = when (c.repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
    }

    fun toggleLiked(trackId: String) {
        _state.value = _state.value.copy(likedIds = library.toggleLiked(trackId))
    }

    private var lastRecentId: String? = null

    private fun startTicker() {
        ticker?.cancel()
        ticker = viewModelScope.launch {
            while (true) {
                // 暂停时不轮询，省电；播放时 500ms 更新一次进度
                if (controller?.isPlaying == true) syncPosition()
                delay(500)
            }
        }
    }

    private fun syncPosition() {
        val c = controller ?: return
        _state.value = _state.value.copy(
            isPlaying = c.isPlaying,
            positionMs = c.currentPosition.coerceAtLeast(0L),
            durationMs = c.duration.takeIf { it > 0 } ?: _state.value.durationMs,
        )
    }

    private fun syncFromPlayer() {
        val c = controller ?: return
        val queue = List(c.mediaItemCount) { c.getMediaItemAt(it).toTrack() }
        val current = queue.getOrNull(c.currentMediaItemIndex)
        // 只在切歌时写最近播放，避免每次播放事件都写 SharedPreferences
        val recent = if (current != null && current.id != lastRecentId) {
            lastRecentId = current.id
            library.recordRecent(current.id)
        } else {
            _state.value.recentIds
        }
        _state.value = _state.value.copy(
            connected = true,
            queue = queue,
            currentIndex = c.currentMediaItemIndex,
            isPlaying = c.isPlaying,
            positionMs = c.currentPosition.coerceAtLeast(0L),
            durationMs = c.duration.takeIf { it > 0 } ?: (current?.durationMs ?: 0L),
            shuffle = c.shuffleModeEnabled,
            repeatMode = c.repeatMode,
            recentIds = recent,
        )
    }

    override fun onCleared() {
        ticker?.cancel()
        controller?.removeListener(listener)
        controllerFuture?.let { MediaController.releaseFuture(it) }
        controller = null
    }

    private fun Track.toMediaItem(): MediaItem {
        val extras = Bundle().apply {
            putString(EXTRA_PROVIDER, provider)
            putString(EXTRA_COVER, coverUrl)
            putLong(EXTRA_DURATION, durationMs)
        }
        val metadata = MediaMetadata.Builder()
            .setTitle(title)
            .setArtist(artist)
            .setAlbumTitle(album)
            .setExtras(extras)
            .apply { coverUrl?.let { setArtworkUri(Uri.parse(it)) } }
            .build()
        return MediaItem.Builder()
            .setMediaId(id)
            .setUri(streamUrl)
            .setMediaMetadata(metadata)
            .build()
    }

    private fun MediaItem.toTrack(): Track {
        val md = mediaMetadata
        val extras = md.extras
        return Track(
            id = mediaId,
            title = md.title?.toString().orEmpty(),
            artist = md.artist?.toString().orEmpty(),
            album = md.albumTitle?.toString().orEmpty(),
            coverUrl = extras?.getString(EXTRA_COVER) ?: md.artworkUri?.toString(),
            durationMs = extras?.getLong(EXTRA_DURATION) ?: 0L,
            provider = extras?.getString(EXTRA_PROVIDER).orEmpty(),
            streamUrl = localConfiguration?.uri?.toString().orEmpty(),
        )
    }

    private companion object {
        const val EXTRA_PROVIDER = "provider"
        const val EXTRA_COVER = "coverUrl"
        const val EXTRA_DURATION = "durationMs"
    }
}

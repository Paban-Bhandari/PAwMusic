package com.pawmusic.player.player

import android.content.ComponentName
import android.content.Context
import androidx.core.content.ContextCompat
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import com.pawmusic.player.data.model.Song
import com.pawmusic.player.data.model.PlaybackState
import com.pawmusic.player.service.PAwMusicMediaSessionService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.concurrent.CancellationException
import java.util.concurrent.ExecutionException

class PAwMusicController(private val context: Context) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val _uiState = MutableStateFlow(PlaybackUiState())
    val uiState: StateFlow<PlaybackUiState> = _uiState.asStateFlow()

    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var controller: MediaController? = null
    private var pendingMediaItems: List<MediaItem>? = null
    private var pendingPlaybackState: PlaybackState? = null
    private var positionJob: Job? = null

    private val listener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            updateState()
            if (isPlaying) {
                startPositionTicker()
            } else {
                stopPositionTicker()
            }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            updateState()
            val mediaController = controller ?: return
            if (
                playbackState == Player.STATE_ENDED &&
                mediaController.playWhenReady &&
                mediaController.repeatMode != Player.REPEAT_MODE_ONE &&
                mediaController.hasNextMediaItem()
            ) {
                mediaController.seekToNextMediaItem()
                mediaController.play()
            }
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            _uiState.value = _uiState.value.copy(hasError = false)
            updateState()
        }

        override fun onPositionDiscontinuity(
            oldPosition: Player.PositionInfo,
            newPosition: Player.PositionInfo,
            reason: Int,
        ) {
            updateState()
        }

        override fun onPlayerError(error: PlaybackException) {
            _uiState.value = _uiState.value.copy(hasError = true)
            controller?.seekToNextMediaItem()
        }

        override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
            updateState()
        }

        override fun onRepeatModeChanged(repeatMode: Int) {
            updateState()
        }

        override fun onEvents(player: Player, events: Player.Events) {
            updateState()
        }
    }

    fun connect() {
        if (controllerFuture != null) {
            return
        }

        val sessionToken = SessionToken(
            context,
            ComponentName(context, PAwMusicMediaSessionService::class.java),
        )
        val future = MediaController.Builder(context, sessionToken).buildAsync()
        controllerFuture = future
        future.addListener(
            {
                try {
                    onControllerReady(future.get())
                } catch (_: CancellationException) {
                    setConnectionError()
                } catch (_: InterruptedException) {
                    setConnectionError()
                } catch (_: ExecutionException) {
                    setConnectionError()
                }
            },
            ContextCompat.getMainExecutor(context),
        )
    }

    fun syncMediaItems(songs: List<Song>, playbackState: PlaybackState) {
        val mediaItems = songs.map { song ->
            val metadata = MediaMetadata.Builder()
                .setTitle(song.title)
                .setArtist(song.artist)
                .setArtworkUri(song.albumArtUri)
                .build()
            MediaItem.Builder()
                .setMediaId(song.id)
                .setUri(song.uri)
                .setMediaMetadata(metadata)
                .build()
        }
        pendingMediaItems = mediaItems
        pendingPlaybackState = playbackState
        controller?.let { syncQueue(it, mediaItems, playbackState) }
    }

    fun togglePlayPause() {
        val controller = controller ?: return
        if (controller.isPlaying) {
            controller.pause()
        } else {
            controller.play()
        }
    }

    fun seekTo(positionMs: Long) {
        controller?.seekTo(positionMs.coerceAtLeast(0L))
    }

    fun previous() {
        controller?.seekToPreviousMediaItem()
    }

    fun next() {
        controller?.seekToNextMediaItem()
    }

    fun toggleShuffle() {
        val mediaController = controller ?: return
        mediaController.shuffleModeEnabled = !mediaController.shuffleModeEnabled
    }

    fun toggleRepeatCurrent() {
        val mediaController = controller ?: return
        mediaController.repeatMode = if (
            mediaController.repeatMode == Player.REPEAT_MODE_ONE
        ) {
            Player.REPEAT_MODE_OFF
        } else {
            Player.REPEAT_MODE_ONE
        }
    }

    fun playSong(songId: String) {
        val mediaController = controller ?: return
        val index = (0 until mediaController.mediaItemCount).firstOrNull { index ->
            mediaController.getMediaItemAt(index).mediaId == songId
        } ?: return
        mediaController.seekToDefaultPosition(index)
        mediaController.play()
    }

    fun clearForFolderChange() {
        val mediaController = controller ?: return
        pendingMediaItems = null
        pendingPlaybackState = null
        mediaController.stop()
        mediaController.clearMediaItems()
        updateState()
    }

    fun release() {
        stopPositionTicker()
        controller?.removeListener(listener)
        controller?.release()
        controllerFuture?.cancel(true)
        controller = null
        controllerFuture = null
        pendingMediaItems = null
        pendingPlaybackState = null
        scope.cancel()
    }

    private fun onControllerReady(mediaController: MediaController) {
        controller = mediaController
        mediaController.addListener(listener)
        pendingMediaItems?.let { mediaItems ->
            syncQueue(
                mediaController,
                mediaItems,
                pendingPlaybackState ?: PlaybackState(null, 0L),
            )
        }
        updateState()
    }

    private fun syncQueue(
        mediaController: MediaController,
        mediaItems: List<MediaItem>,
        playbackState: PlaybackState,
    ) {
        if (shouldRestoreSavedState(mediaController.mediaItemCount)) {
            restoreSavedState(mediaController, mediaItems, playbackState)
            return
        }

        val existingItems = (0 until mediaController.mediaItemCount).map { index ->
            mediaController.getMediaItemAt(index).toSnapshot()
        }
        val desiredItems = mediaItems.map { it.toSnapshot() }
        val currentId = mediaController.currentMediaItem?.mediaId
        val plan = buildQueueSyncPlan(existingItems, desiredItems, currentId)

        if (!plan.hasChanges) {
            return
        }

        reconcileQueue(mediaController, mediaItems, plan)
    }

    private fun restoreSavedState(
        mediaController: MediaController,
        mediaItems: List<MediaItem>,
        playbackState: PlaybackState,
    ) {
        val restoredIndex = playbackState.songId
            ?.let { songId -> mediaItems.indexOfFirst { it.mediaId == songId } }
            ?.takeIf { it >= 0 }
        val startIndex = restoredIndex ?: 0
        val startPositionMs = restoredIndex?.let {
            playbackState.positionMs
        } ?: 0L
        mediaController.setMediaItems(
            mediaItems,
            startIndex,
            startPositionMs.coerceAtLeast(0L),
        )
        mediaController.prepare()
        mediaController.playWhenReady = false
    }

    private fun reconcileQueue(
        mediaController: MediaController,
        mediaItems: List<MediaItem>,
        plan: QueueSyncPlan,
    ) {
        val mediaItemsById = mediaItems.associateBy(MediaItem::mediaId)

        for (index in mediaController.mediaItemCount - 1 downTo 0) {
            val mediaItem = mediaController.getMediaItemAt(index)
            if (mediaItem.mediaId in plan.removeIds) {
                mediaController.removeMediaItem(index)
            }
        }

        plan.replaceIds.forEach { id ->
            val index = findMediaItemIndex(mediaController, id)
            val replacement = mediaItemsById[id]
            if (index >= 0 && replacement != null) {
                mediaController.replaceMediaItem(index, replacement)
            }
        }

        plan.addIds.forEach { id ->
            val desiredIndex = plan.desiredIds.indexOf(id)
            val mediaItem = mediaItemsById[id]
            if (desiredIndex >= 0 && mediaItem != null) {
                mediaController.addMediaItem(desiredIndex, mediaItem)
            }
        }

        plan.desiredIds.forEachIndexed { desiredIndex, id ->
            val currentIndex = findMediaItemIndex(mediaController, id)
            if (currentIndex >= 0 && currentIndex != desiredIndex) {
                mediaController.moveMediaItem(currentIndex, desiredIndex)
            }
        }
    }

    private fun findMediaItemIndex(
        mediaController: MediaController,
        mediaId: String,
    ): Int {
        for (index in 0 until mediaController.mediaItemCount) {
            if (mediaController.getMediaItemAt(index).mediaId == mediaId) {
                return index
            }
        }
        return -1
    }

    private fun MediaItem.toSnapshot(): QueueItemSnapshot {
        return QueueItemSnapshot(
            id = mediaId,
            uri = localConfiguration?.uri?.toString().orEmpty(),
            title = mediaMetadata.title?.toString(),
            artist = mediaMetadata.artist?.toString(),
            artworkUri = mediaMetadata.artworkUri?.toString(),
        )
    }

    private fun updateState() {
        val mediaController = controller ?: return
        val mediaItem = mediaController.currentMediaItem
        val metadata = mediaItem?.mediaMetadata
        val durationMs = mediaController.duration
            .takeIf { it != C.TIME_UNSET && it >= 0L } ?: 0L

        _uiState.value = _uiState.value.copy(
            isReady = mediaItem != null,
            isPlaying = mediaController.isPlaying,
            title = metadata?.title?.toString(),
            artist = metadata?.artist?.toString(),
            artworkUri = metadata?.artworkUri,
            positionMs = mediaController.currentPosition.coerceAtLeast(0L),
            durationMs = durationMs,
            currentSongId = mediaItem?.mediaId,
            shuffleEnabled = mediaController.shuffleModeEnabled,
            repeatCurrentEnabled = mediaController.repeatMode == Player.REPEAT_MODE_ONE,
        )
    }

    private fun startPositionTicker() {
        if (positionJob?.isActive == true) {
            return
        }
        positionJob = scope.launch {
            while (isActive) {
                updateState()
                delay(POSITION_UPDATE_INTERVAL_MS)
            }
        }
    }

    private fun stopPositionTicker() {
        positionJob?.cancel()
        positionJob = null
    }

    private fun setConnectionError() {
        _uiState.value = _uiState.value.copy(hasError = true)
    }

    private companion object {
        const val POSITION_UPDATE_INTERVAL_MS = 250L
    }
}

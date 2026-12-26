package com.pawmusic.player.player

import android.content.ComponentName
import android.content.Context
import android.util.Log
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
import java.util.concurrent.TimeoutException

class PAwMusicController(private val context: Context) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val _uiState = MutableStateFlow(PlaybackUiState())
    val uiState: StateFlow<PlaybackUiState> = _uiState.asStateFlow()

    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var controller: MediaController? = null
    private var pendingMediaItems: List<MediaItem>? = null
    private var pendingPlaybackState: PlaybackState? = null
    private var pendingPlaySongId: String? = null
    private var pendingShuffleEnabled: Boolean? = null
    private val pendingPlayerActions = mutableListOf<(MediaController) -> Unit>()
    private var positionJob: Job? = null
    private var connectionTimeoutJob: Job? = null
    private var connectionRetryJob: Job? = null
    private var nextConnectionRetryDelayMs = INITIAL_CONNECTION_RETRY_DELAY_MS
    private var isReleased = false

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
        if (isReleased || controller != null || controllerFuture != null) {
            return
        }
        connectionRetryJob?.cancel()
        connectionRetryJob = null

        val sessionToken = SessionToken(
            context,
            ComponentName(context, PAwMusicMediaSessionService::class.java),
        )
        val future = MediaController.Builder(context, sessionToken).buildAsync()
        controllerFuture = future
        future.addListener(
            {
                if (controllerFuture === future && !isReleased) {
                    try {
                        onControllerReady(future.get())
                        connectionTimeoutJob?.cancel()
                        connectionTimeoutJob = null
                        nextConnectionRetryDelayMs = INITIAL_CONNECTION_RETRY_DELAY_MS
                    } catch (error: CancellationException) {
                        onControllerConnectionFailed(future, error)
                    } catch (error: InterruptedException) {
                        onControllerConnectionFailed(future, error)
                    } catch (error: ExecutionException) {
                        onControllerConnectionFailed(
                            future,
                            error.cause ?: error,
                        )
                    }
                }
            },
            ContextCompat.getMainExecutor(context),
        )
        connectionTimeoutJob = scope.launch {
            delay(CONNECTION_TIMEOUT_MS)
            if (controllerFuture === future && !future.isDone) {
                onControllerConnectionFailed(
                    future,
                    TimeoutException("Timed out connecting to the playback service."),
                )
            }
        }
    }

    fun syncMediaItems(songs: List<Song>, playbackState: PlaybackState) {
        val mediaItems = songs.toMediaItems()
        pendingMediaItems = mediaItems
        pendingPlaybackState = playbackState
        controller?.let { syncQueue(it, mediaItems, playbackState) } ?: connect()
    }

    fun playQueue(
        songs: List<Song>,
        startSongId: String,
        shuffleEnabled: Boolean? = null,
    ) {
        val mediaItems = songs.toMediaItems()
        val startIndex = mediaItems.indexOfFirst { it.mediaId == startSongId }
        require(startIndex >= 0) { "Song is not in the playback queue: $startSongId" }
        pendingMediaItems = mediaItems
        pendingPlaybackState = PlaybackState(startSongId, 0L)
        pendingPlaySongId = startSongId
        pendingShuffleEnabled = shuffleEnabled
        controller?.let { mediaController ->
            mediaController.setMediaItems(mediaItems, startIndex, 0L)
            shuffleEnabled?.let { mediaController.shuffleModeEnabled = it }
            mediaController.prepare()
            mediaController.play()
            pendingPlaySongId = null
            pendingShuffleEnabled = null
        } ?: connect()
    }

    private fun List<Song>.toMediaItems(): List<MediaItem> {
        return map { song ->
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
    }

    fun togglePlayPause() {
        executeWhenConnected { mediaController ->
            if (mediaController.isPlaying) {
                mediaController.pause()
            } else {
                mediaController.play()
            }
        }
    }

    fun seekTo(positionMs: Long) {
        executeWhenConnected { mediaController ->
            mediaController.seekTo(positionMs.coerceAtLeast(0L))
        }
    }

    fun previous() {
        executeWhenConnected { mediaController ->
            val wrappedIndex = wrappedQueueIndex(
                currentIndex = mediaController.currentMediaItemIndex,
                mediaItemCount = mediaController.mediaItemCount,
                isNext = false,
            )
            if (wrappedIndex != null) {
                mediaController.seekToDefaultPosition(wrappedIndex)
            } else {
                mediaController.seekToPreviousMediaItem()
            }
        }
    }

    fun next() {
        executeWhenConnected { mediaController ->
            val wrappedIndex = wrappedQueueIndex(
                currentIndex = mediaController.currentMediaItemIndex,
                mediaItemCount = mediaController.mediaItemCount,
                isNext = true,
            )
            if (wrappedIndex != null) {
                mediaController.seekToDefaultPosition(wrappedIndex)
            } else {
                mediaController.seekToNextMediaItem()
            }
        }
    }

    fun toggleShuffle() {
        executeWhenConnected { mediaController ->
            mediaController.shuffleModeEnabled = !mediaController.shuffleModeEnabled
        }
    }

    fun toggleRepeatCurrent() {
        executeWhenConnected { mediaController ->
            mediaController.repeatMode = if (
                mediaController.repeatMode == Player.REPEAT_MODE_ONE
            ) {
                Player.REPEAT_MODE_ALL
            } else {
                Player.REPEAT_MODE_ONE
            }
        }
    }

    fun playSong(songId: String) {
        executeWhenConnected { mediaController ->
            val index = (0 until mediaController.mediaItemCount).firstOrNull { index ->
                mediaController.getMediaItemAt(index).mediaId == songId
            } ?: return@executeWhenConnected
            mediaController.seekToDefaultPosition(index)
            mediaController.play()
        }
    }

    fun clearForFolderChange() {
        pendingMediaItems = null
        pendingPlaybackState = null
        pendingPlaySongId = null
        pendingShuffleEnabled = null
        pendingPlayerActions.clear()
        val mediaController = controller ?: return
        mediaController.stop()
        mediaController.clearMediaItems()
        updateState()
    }

    fun release() {
        isReleased = true
        connectionTimeoutJob?.cancel()
        connectionRetryJob?.cancel()
        connectionTimeoutJob = null
        connectionRetryJob = null
        stopPositionTicker()
        controller?.removeListener(listener)
        controller?.release()
        controllerFuture?.cancel(true)
        controller = null
        controllerFuture = null
        pendingMediaItems = null
        pendingPlaybackState = null
        pendingPlaySongId = null
        pendingShuffleEnabled = null
        pendingPlayerActions.clear()
        scope.cancel()
    }

    private fun onControllerReady(mediaController: MediaController) {
        controller = mediaController
        _uiState.value = _uiState.value.copy(hasError = false)
        mediaController.addListener(listener)
        pendingMediaItems?.let { mediaItems ->
            syncQueue(
                mediaController,
                mediaItems,
                pendingPlaybackState ?: PlaybackState(null, 0L),
            )
        }
        pendingShuffleEnabled?.let { shuffleEnabled ->
            mediaController.shuffleModeEnabled = shuffleEnabled
            pendingShuffleEnabled = null
        }
        pendingPlaySongId?.let { songId ->
            val index = findMediaItemIndex(mediaController, songId)
            if (index >= 0) {
                mediaController.seekToDefaultPosition(index)
                mediaController.play()
            }
            pendingPlaySongId = null
        }
        pendingPlayerActions.toList().forEach { action ->
            action(mediaController)
        }
        pendingPlayerActions.clear()
        updateState()
    }

    private fun executeWhenConnected(action: (MediaController) -> Unit) {
        val mediaController = controller
        if (mediaController != null) {
            action(mediaController)
        } else {
            pendingPlayerActions += action
            connect()
        }
    }

    private fun onControllerConnectionFailed(
        future: ListenableFuture<MediaController>,
        error: Throwable,
    ) {
        if (controllerFuture !== future || isReleased) {
            return
        }

        controllerFuture = null
        connectionTimeoutJob?.cancel()
        connectionTimeoutJob = null
        if (!future.isDone) {
            future.cancel(true)
        }
        Log.e(LOG_TAG, "Playback service connection failed; retrying.", error)
        setConnectionError()
        scheduleConnectionRetry()
    }

    private fun scheduleConnectionRetry() {
        if (
            isReleased ||
            controller != null ||
            connectionRetryJob?.isActive == true
        ) {
            return
        }

        val retryDelayMs = nextConnectionRetryDelayMs
        nextConnectionRetryDelayMs = (retryDelayMs * 2L)
            .coerceAtMost(MAX_CONNECTION_RETRY_DELAY_MS)
        connectionRetryJob = scope.launch {
            delay(retryDelayMs)
            connectionRetryJob = null
            connect()
        }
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
            hasStartedPlayback = _uiState.value.hasStartedPlayback || mediaController.isPlaying,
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
        const val LOG_TAG = "PAwMusicController"
        const val CONNECTION_TIMEOUT_MS = 10_000L
        const val INITIAL_CONNECTION_RETRY_DELAY_MS = 500L
        const val MAX_CONNECTION_RETRY_DELAY_MS = 8_000L
        const val POSITION_UPDATE_INTERVAL_MS = 250L
    }
}

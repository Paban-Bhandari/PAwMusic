package com.pawmusic.player.player

import android.net.Uri

data class PlaybackUiState(
    val isReady: Boolean = false,
    val isPlaying: Boolean = false,
    val title: String? = null,
    val artist: String? = null,
    val artworkUri: Uri? = null,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val hasError: Boolean = false,
    val currentSongId: String? = null,
    val hasStartedPlayback: Boolean = false,
    val shuffleEnabled: Boolean = false,
    val repeatCurrentEnabled: Boolean = false,
)

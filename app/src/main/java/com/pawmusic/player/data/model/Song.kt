package com.pawmusic.player.data.model

import android.net.Uri

data class Song(
    val id: String,
    val uri: Uri,
    val title: String,
    val artist: String?,
    val durationMs: Long,
    val dateModifiedMs: Long,
    val albumArtUri: Uri?,
)

package com.pawmusic.player.data.model

data class Playlist(
    val id: String,
    val name: String,
    val songUris: List<String>,
)

internal fun List<Playlist>.addSong(
    playlistId: String,
    songUri: String,
): List<Playlist> {
    return map { playlist ->
        if (playlist.id == playlistId && songUri !in playlist.songUris) {
            playlist.copy(songUris = playlist.songUris + songUri)
        } else {
            playlist
        }
    }
}

internal fun List<Playlist>.removeSong(
    playlistId: String,
    songUri: String,
): List<Playlist> {
    return map { playlist ->
        if (playlist.id == playlistId) {
            playlist.copy(songUris = playlist.songUris.filterNot { it == songUri })
        } else {
            playlist
        }
    }
}

internal fun List<Playlist>.removePlaylist(playlistId: String): List<Playlist> {
    return filterNot { it.id == playlistId }
}

internal fun List<Playlist>.renamePlaylist(
    playlistId: String,
    name: String,
): List<Playlist> {
    return map { playlist ->
        if (playlist.id == playlistId) {
            playlist.copy(name = name)
        } else {
            playlist
        }
    }
}

internal fun List<Playlist>.replacePlaylistSongs(
    playlistId: String,
    songUris: List<String>,
): List<Playlist> {
    return map { playlist ->
        if (playlist.id == playlistId) {
            playlist.copy(songUris = songUris)
        } else {
            playlist
        }
    }
}

internal fun List<String>.shuffledPlaylistOrder(): List<String> {
    if (size < 2) {
        return this
    }
    val shuffled = shuffled()
    return if (shuffled == this) {
        drop(1) + first()
    } else {
        shuffled
    }
}

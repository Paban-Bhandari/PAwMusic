package com.pawmusic.player.ui.library

import com.pawmusic.player.data.model.Song

data class SongSortKey(
    val id: String,
    val title: String,
    val artist: String?,
)

fun sortSongs(songs: List<Song>): List<Song> {
    val songsById = songs.associateBy(Song::id)
    return sortSongKeysByTitle(songs.map(Song::toSortKey))
        .mapNotNull { songKey -> songsById[songKey.id] }
}

fun orderSongs(
    songs: List<Song>,
    savedOrder: List<String>,
): List<Song> {
    val songsById = songs.associateBy(Song::id)
    return orderSongKeys(songs.map(Song::toSortKey), savedOrder)
        .mapNotNull { songKey -> songsById[songKey.id] }
}

fun orderSongKeys(
    songs: List<SongSortKey>,
    savedOrder: List<String>,
): List<SongSortKey> {
    val songsById = songs.associateBy(SongSortKey::id)
    val savedIds = savedOrder.distinct().filter(songsById::containsKey)
    val orderedIds = savedIds.toSet()
    return savedIds.mapNotNull(songsById::get) +
        songs.filterNot { it.id in orderedIds }
}

fun sortSongKeysByTitle(songs: List<SongSortKey>): List<SongSortKey> =
    songs.sortedBy { it.title.lowercase() }

fun filterSongs(
    songs: List<Song>,
    query: String,
): List<Song> {
    val songsById = songs.associateBy(Song::id)
    return filterSongKeys(
        songs.map(Song::toSortKey),
        query,
    ).mapNotNull { songKey -> songsById[songKey.id] }
}

fun filterSongKeys(
    songs: List<SongSortKey>,
    query: String,
): List<SongSortKey> {
    val normalizedQuery = query.trim()
    if (normalizedQuery.isEmpty()) {
        return songs
    }
    return songs.filter { song ->
        song.title.contains(normalizedQuery, ignoreCase = true) ||
            song.artist?.contains(normalizedQuery, ignoreCase = true) == true
    }
}

private fun Song.toSortKey(): SongSortKey {
    return SongSortKey(
        id = id,
        title = title,
        artist = artist,
    )
}

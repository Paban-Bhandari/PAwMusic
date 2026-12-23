package com.pawmusic.player.ui.library

import com.pawmusic.player.data.model.SortDirection
import com.pawmusic.player.data.model.SortField
import com.pawmusic.player.data.model.SortPreference
import com.pawmusic.player.data.model.Song

data class SongSortKey(
    val id: String,
    val title: String,
    val artist: String?,
    val durationMs: Long,
    val dateModifiedMs: Long,
)

fun sortSongs(
    songs: List<Song>,
    preference: SortPreference,
): List<Song> {
    val songsById = songs.associateBy(Song::id)
    return sortSongKeys(
        songs.map(Song::toSortKey),
        preference,
    ).mapNotNull { songKey -> songsById[songKey.id] }
}

fun sortSongKeys(
    songs: List<SongSortKey>,
    preference: SortPreference,
): List<SongSortKey> {
    val comparator = when (preference.field) {
        SortField.TITLE -> compareBy<SongSortKey> {
            it.title.lowercase()
        }
        SortField.ARTIST -> compareBy<SongSortKey> {
            it.artist.orEmpty().lowercase()
        }
        SortField.DURATION -> compareBy<SongSortKey> {
            it.durationMs
        }
        SortField.DATE_MODIFIED -> compareBy<SongSortKey> {
            it.dateModifiedMs
        }
    }

    val sorted = songs.sortedWith(comparator)
    return if (preference.direction == SortDirection.ASCENDING) {
        sorted
    } else {
        sorted.reversed()
    }
}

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
        durationMs = durationMs,
        dateModifiedMs = dateModifiedMs,
    )
}

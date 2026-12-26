package com.pawmusic.player.ui.library

import org.junit.Assert.assertEquals
import org.junit.Test

class LibrarySortingTest {
    @Test
    fun defaultOrderUsesCaseInsensitiveTitleOrder() {
        val songs = listOf(song("b", title = "beta"), song("a", title = "Alpha"))

        val sorted = sortSongKeysByTitle(songs)

        assertEquals(listOf("a", "b"), sorted.map(SongSortKey::id))
    }

    @Test
    fun savedOrderDropsMissingSongsAndAppendsNewSongsInCurrentOrder() {
        val songs = listOf(song("a"), song("b"), song("c"))

        val ordered = orderSongKeys(songs, listOf("c", "missing", "c"))

        assertEquals(listOf("c", "a", "b"), ordered.map(SongSortKey::id))
    }

    @Test
    fun searchMatchesTitleOrArtistIgnoringCase() {
        val songs = listOf(
            song("a", title = "First", artist = "Artist"),
            song("b", title = "Second", artist = "NEON"),
            song("c", title = "Third", artist = "Other"),
        )

        val filtered = filterSongKeys(songs, "neon")

        assertEquals(listOf("b"), filtered.map(SongSortKey::id))
    }

    private fun song(
        id: String,
        title: String = "Title $id",
        artist: String? = "Artist",
    ): SongSortKey {
        return SongSortKey(
            id = id,
            title = title,
            artist = artist,
        )
    }
}

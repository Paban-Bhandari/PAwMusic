package com.pawmusic.player.ui.library

import com.pawmusic.player.data.model.SortDirection
import com.pawmusic.player.data.model.SortField
import com.pawmusic.player.data.model.SortPreference
import org.junit.Assert.assertEquals
import org.junit.Test

class LibrarySortingTest {
    @Test
    fun titleAscendingUsesCaseInsensitiveOrder() {
        val songs = listOf(song("b", title = "beta"), song("a", title = "Alpha"))

        val sorted = sortSongKeys(
            songs,
            SortPreference(SortField.TITLE, SortDirection.ASCENDING),
        )

        assertEquals(listOf("a", "b"), sorted.map(SongSortKey::id))
    }

    @Test
    fun titleDescendingReversesOrder() {
        val songs = listOf(song("a", title = "Alpha"), song("b", title = "beta"))

        val sorted = sortSongKeys(
            songs,
            SortPreference(SortField.TITLE, SortDirection.DESCENDING),
        )

        assertEquals(listOf("b", "a"), sorted.map(SongSortKey::id))
    }

    @Test
    fun artistSortUsesUnknownArtistAsEmpty() {
        val songs = listOf(
            song("b", artist = "Zulu"),
            song("a", artist = null),
            song("c", artist = "Alpha"),
        )

        val sorted = sortSongKeys(
            songs,
            SortPreference(SortField.ARTIST, SortDirection.ASCENDING),
        )

        assertEquals(listOf("a", "c", "b"), sorted.map(SongSortKey::id))
    }

    @Test
    fun durationSortUsesNumericValue() {
        val songs = listOf(
            song("a", durationMs = 300L),
            song("b", durationMs = 100L),
            song("c", durationMs = 200L),
        )

        val sorted = sortSongKeys(
            songs,
            SortPreference(SortField.DURATION, SortDirection.ASCENDING),
        )

        assertEquals(listOf("b", "c", "a"), sorted.map(SongSortKey::id))
    }

    @Test
    fun dateModifiedSortUsesTimestamp() {
        val songs = listOf(
            song("a", dateModifiedMs = 300L),
            song("b", dateModifiedMs = 100L),
            song("c", dateModifiedMs = 200L),
        )

        val sorted = sortSongKeys(
            songs,
            SortPreference(SortField.DATE_MODIFIED, SortDirection.DESCENDING),
        )

        assertEquals(listOf("a", "c", "b"), sorted.map(SongSortKey::id))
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
        durationMs: Long = 100L,
        dateModifiedMs: Long = 100L,
    ): SongSortKey {
        return SongSortKey(
            id = id,
            title = title,
            artist = artist,
            durationMs = durationMs,
            dateModifiedMs = dateModifiedMs,
        )
    }
}

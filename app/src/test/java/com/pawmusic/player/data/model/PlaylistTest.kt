package com.pawmusic.player.data.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class PlaylistTest {
    @Test
    fun addingSongIsIdempotentAndKeepsPlaylistOrder() {
        val playlist = Playlist(
            id = "favorites",
            name = "Favorites",
            songUris = listOf("song://one"),
        )
        val playlists = listOf(playlist)

        val updated = playlists
            .addSong("favorites", "song://two")
            .addSong("favorites", "song://two")

        assertEquals(
            listOf("song://one", "song://two"),
            updated.single().songUris,
        )
    }

    @Test
    fun removingSongOnlyChangesTheTargetPlaylist() {
        val first = Playlist(
            id = "first",
            name = "First",
            songUris = listOf("song://one", "song://two"),
        )
        val second = Playlist(
            id = "second",
            name = "Second",
            songUris = listOf("song://two"),
        )

        val updated = listOf(first, second).removeSong("first", "song://two")

        assertEquals(listOf("song://one"), updated[0].songUris)
        assertEquals(listOf("song://two"), updated[1].songUris)
    }

    @Test
    fun renamingPlaylistPreservesItsSongs() {
        val playlist = Playlist(
            id = "first",
            name = "Old name",
            songUris = listOf("song://one"),
        )

        val updated = listOf(playlist).renamePlaylist("first", "New name")

        assertEquals("New name", updated.single().name)
        assertEquals(listOf("song://one"), updated.single().songUris)
    }

    @Test
    fun shuffledPlaylistOrderMovesSongsWithoutDroppingAny() {
        val original = listOf("song://one", "song://two", "song://three")

        val shuffled = original.shuffledPlaylistOrder()

        assertNotEquals(original, shuffled)
        assertEquals(original.sorted(), shuffled.sorted())
    }
}

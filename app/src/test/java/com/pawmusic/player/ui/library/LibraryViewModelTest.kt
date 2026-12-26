package com.pawmusic.player.ui.library

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LibraryViewModelTest {
    @Test
    fun identicalScanResultsDoNotCountAsChanges() {
        val songs = listOf("track-1")

        assertFalse(hasScanChanged(songs, 0, songs, 0))
    }

    @Test
    fun changedSongsOrSkippedCountCountAsChanges() {
        val original = listOf("track-1")

        assertTrue(hasScanChanged(original, 0, listOf("track-2"), 0))
        assertTrue(hasScanChanged(original, 0, original, 1))
    }
}

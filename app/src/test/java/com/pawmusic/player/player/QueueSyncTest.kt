package com.pawmusic.player.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class QueueSyncTest {
    @Test
    fun existingQueueDoesNotRestoreSavedState() {
        assertFalse(shouldRestoreSavedState(mediaItemCount = 1))
    }

    @Test
    fun emptyQueueRestoresSavedState() {
        assertTrue(shouldRestoreSavedState(mediaItemCount = 0))
    }

    @Test
    fun previousAtFirstQueueItemWrapsToLast() {
        assertEquals(2, wrappedQueueIndex(currentIndex = 0, mediaItemCount = 3, isNext = false))
    }

    @Test
    fun nextAtLastQueueItemWrapsToFirst() {
        assertEquals(0, wrappedQueueIndex(currentIndex = 2, mediaItemCount = 3, isNext = true))
    }

    @Test
    fun navigationWithinQueueDoesNotWrap() {
        assertEquals(null, wrappedQueueIndex(currentIndex = 1, mediaItemCount = 3, isNext = false))
        assertEquals(null, wrappedQueueIndex(currentIndex = 1, mediaItemCount = 3, isNext = true))
    }

    @Test
    fun emptyOrInvalidQueueDoesNotWrap() {
        assertEquals(null, wrappedQueueIndex(currentIndex = 0, mediaItemCount = 0, isNext = true))
        assertEquals(null, wrappedQueueIndex(currentIndex = 3, mediaItemCount = 3, isNext = false))
    }

    @Test
    fun unchangedQueueHasNoChanges() {
        val existing = listOf(item("a"), item("b"))
        val desired = listOf(item("a"), item("b"))

        val plan = buildQueueSyncPlan(existing, desired, currentId = "a")

        assertFalse(plan.hasChanges)
    }

    @Test
    fun changedQueuePreservesCurrentItem() {
        val existing = listOf(item("a"), item("b"), item("c"))
        val desired = listOf(
            item("b", title = "Updated title"),
            item("d"),
            item("a"),
        )

        val plan = buildQueueSyncPlan(existing, desired, currentId = "a")

        assertTrue(plan.hasChanges)
        assertEquals(listOf("c"), plan.removeIds)
        assertEquals(listOf("b"), plan.replaceIds)
        assertEquals(listOf("d"), plan.addIds)
        assertEquals(listOf("b", "d", "a"), plan.desiredIds)
        assertEquals("a", plan.currentId)
    }

    @Test
    fun playlistQueueDropsSongsOutsidePlaylistWhenCurrentSongBelongsToIt() {
        val existing = listOf(item("a"), item("b"), item("c"), item("d"))
        val playlist = listOf(item("b"), item("d"))

        val plan = buildQueueSyncPlan(existing, playlist, currentId = "b")

        assertEquals(listOf("a", "c"), plan.removeIds)
        assertEquals(listOf("b", "d"), plan.desiredIds)
    }

    @Test
    fun currentSongMetadataChangeDoesNotTriggerQueueMutation() {
        val existing = listOf(item("a"), item("b"))
        val desired = listOf(
            item("a", title = "Updated current title"),
            item("b"),
        )

        val plan = buildQueueSyncPlan(existing, desired, currentId = "a")

        assertFalse(plan.hasChanges)
    }

    @Test
    fun deletedCurrentItemIsKeptAtEnd() {
        val existing = listOf(item("a"), item("b"))
        val desired = listOf(item("b"), item("c"))

        val plan = buildQueueSyncPlan(existing, desired, currentId = "a")

        assertTrue(plan.hasChanges)
        assertEquals(listOf("b", "c", "a"), plan.desiredIds)
        assertEquals("a", plan.currentId)
        assertEquals(listOf("c"), plan.addIds)
        assertEquals(emptyList<String>(), plan.removeIds)
    }

    private fun item(
        id: String,
        title: String = "Title $id",
    ): QueueItemSnapshot {
        return QueueItemSnapshot(
            id = id,
            uri = "content://$id",
            title = title,
            artist = "Artist",
            artworkUri = null,
        )
    }
}

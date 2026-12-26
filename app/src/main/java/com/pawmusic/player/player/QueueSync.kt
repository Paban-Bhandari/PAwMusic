package com.pawmusic.player.player

data class QueueItemSnapshot(
    val id: String,
    val uri: String,
    val title: String?,
    val artist: String?,
    val artworkUri: String?,
)

data class QueueSyncPlan(
    val existingIds: List<String>,
    val desiredIds: List<String>,
    val removeIds: List<String>,
    val replaceIds: List<String>,
    val addIds: List<String>,
    val currentId: String?,
) {
    val hasChanges: Boolean
        get() = existingIds != desiredIds ||
            removeIds.isNotEmpty() ||
            replaceIds.isNotEmpty() ||
            addIds.isNotEmpty()
}

fun shouldRestoreSavedState(mediaItemCount: Int): Boolean {
    return mediaItemCount == 0
}

fun wrappedQueueIndex(
    currentIndex: Int,
    mediaItemCount: Int,
    isNext: Boolean,
): Int? {
    if (mediaItemCount <= 0 || currentIndex !in 0 until mediaItemCount) {
        return null
    }
    return when {
        isNext && currentIndex == mediaItemCount - 1 -> 0
        !isNext && currentIndex == 0 -> mediaItemCount - 1
        else -> null
    }
}

fun buildQueueSyncPlan(
    existingItems: List<QueueItemSnapshot>,
    desiredItems: List<QueueItemSnapshot>,
    currentId: String?,
): QueueSyncPlan {
    val existingIds = existingItems.map(QueueItemSnapshot::id)
    val desiredIds = desiredItems.map(QueueItemSnapshot::id)
    val desiredIdsWithCurrent = if (
        currentId != null &&
        currentId !in desiredIds
    ) {
        desiredIds + currentId
    } else {
        desiredIds
    }
    val desiredById = desiredItems.associateBy(QueueItemSnapshot::id)
    val existingById = existingItems.associateBy(QueueItemSnapshot::id)

    val removeIds = existingIds.filter { id ->
        id !in desiredIds && id != currentId
    }
    val replaceIds = existingIds.filter { id ->
        id != currentId &&
            existingById[id] != desiredById[id] &&
            desiredById[id] != null
    }
    val addIds = desiredIds.filter { id ->
        id !in existingIds
    }

    return QueueSyncPlan(
        existingIds = existingIds,
        desiredIds = desiredIdsWithCurrent,
        removeIds = removeIds,
        replaceIds = replaceIds,
        addIds = addIds,
        currentId = currentId,
    )
}

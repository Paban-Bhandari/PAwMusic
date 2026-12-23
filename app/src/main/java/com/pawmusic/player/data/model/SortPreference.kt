package com.pawmusic.player.data.model

enum class SortField {
    TITLE,
    ARTIST,
    DURATION,
    DATE_MODIFIED,
}

enum class SortDirection {
    ASCENDING,
    DESCENDING,
}

data class SortPreference(
    val field: SortField,
    val direction: SortDirection,
) {
    companion object {
        val DEFAULT = SortPreference(
            field = SortField.TITLE,
            direction = SortDirection.ASCENDING,
        )
    }
}

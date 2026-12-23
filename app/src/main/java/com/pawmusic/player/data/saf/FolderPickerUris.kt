package com.pawmusic.player.data.saf

import android.net.Uri
import android.provider.DocumentsContract

object FolderPickerUris {
    private const val EXTERNAL_STORAGE_AUTHORITY =
        "com.android.externalstorage.documents"

    fun initialMusicUri(): Uri {
        return DocumentsContract.buildTreeDocumentUri(
            EXTERNAL_STORAGE_AUTHORITY,
            "primary:Music",
        )
    }
}

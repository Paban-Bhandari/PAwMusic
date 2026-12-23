package com.pawmusic.player.data.saf

import android.content.ContentResolver
import android.net.Uri
import android.provider.DocumentsContract

class SafFolderRepository(private val contentResolver: ContentResolver) {
    fun getFolderName(uri: Uri): String {
        val treeDocumentId = DocumentsContract.getTreeDocumentId(uri)
        val documentUri = DocumentsContract.buildDocumentUriUsingTree(uri, treeDocumentId)

        val displayName = contentResolver.query(
            documentUri,
            arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME),
            null,
            null,
            null,
        )?.use { cursor ->
            if (cursor.moveToFirst()) {
                cursor.getString(0)
            } else {
                null
            }
        }

        return displayName?.takeIf { it.isNotBlank() }
            ?: uri.lastPathSegment?.substringAfterLast(':')
            ?: "Selected folder"
    }
}

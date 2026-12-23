package com.pawmusic.player.data.saf

import android.content.ContentResolver
import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.DocumentsContract
import com.pawmusic.player.data.model.Song
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.FileNotFoundException
import java.util.Locale

sealed interface ScanResult {
    data class Success(val songs: List<Song>, val skippedCount: Int) : ScanResult
    data class Empty(val skippedCount: Int) : ScanResult
    data object PermissionLost : ScanResult
    data object Error : ScanResult
}

class SafSongScanner(
    private val context: Context,
    private val contentResolver: ContentResolver,
    cacheDir: java.io.File,
) {
    private val artworkCache = ArtworkCache(cacheDir)

    suspend fun scan(treeUri: Uri): ScanResult = withContext(Dispatchers.IO) {
        try {
            val treeDocumentId = DocumentsContract.getTreeDocumentId(treeUri)
            val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(
                treeUri,
                treeDocumentId,
            )
            val entries = queryAudioEntries(childrenUri) ?: return@withContext ScanResult.Error
            val songs = mutableListOf<Song>()
            var skippedCount = 0

            entries.forEach { entry ->
                val song = readMetadata(treeUri, entry)
                if (song == null) {
                    skippedCount++
                } else {
                    songs.add(song)
                }
            }

            if (songs.isEmpty()) {
                ScanResult.Empty(skippedCount)
            } else {
                ScanResult.Success(songs, skippedCount)
            }
        } catch (_: SecurityException) {
            ScanResult.PermissionLost
        } catch (_: FileNotFoundException) {
            ScanResult.PermissionLost
        } catch (_: IllegalArgumentException) {
            ScanResult.Error
        } catch (_: UnsupportedOperationException) {
            ScanResult.Error
        }
    }

    private fun queryAudioEntries(childrenUri: Uri): List<AudioEntry>? {
        val entries = mutableListOf<AudioEntry>()
        contentResolver.query(
            childrenUri,
            AUDIO_PROJECTION,
            null,
            null,
            null,
        )?.use { cursor ->
            val documentIdIndex = cursor.getColumnIndexOrThrow(
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            )
            val displayNameIndex = cursor.getColumnIndexOrThrow(
                DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            )
            val mimeTypeIndex = cursor.getColumnIndexOrThrow(
                DocumentsContract.Document.COLUMN_MIME_TYPE,
            )
            val lastModifiedIndex = cursor.getColumnIndex(
                DocumentsContract.Document.COLUMN_LAST_MODIFIED,
            )

            while (cursor.moveToNext()) {
                val documentId = cursor.getString(documentIdIndex)
                val displayName = cursor.getString(displayNameIndex)
                val mimeType = cursor.getString(mimeTypeIndex)
                val lastModifiedMs = if (lastModifiedIndex >= 0) {
                    cursor.getLong(lastModifiedIndex)
                } else {
                    0L
                }
                if (
                    documentId != null &&
                    documentId.isNotBlank() &&
                    displayName != null &&
                    displayName.isNotBlank() &&
                    isAudioFile(displayName, mimeType)
                ) {
                    entries.add(
                        AudioEntry(
                            documentId = documentId,
                            displayName = displayName,
                            mimeType = mimeType,
                            dateModifiedMs = lastModifiedMs,
                        ),
                    )
                }
            }
        } ?: return null

        return entries
    }

    private fun readMetadata(treeUri: Uri, entry: AudioEntry): Song? {
        val documentUri = DocumentsContract.buildDocumentUriUsingTree(
            treeUri,
            entry.documentId,
        )
        val retriever = MediaMetadataRetriever()

        return try {
            retriever.setDataSource(context, documentUri)
            val durationMs = retriever.extractMetadata(
                MediaMetadataRetriever.METADATA_KEY_DURATION,
            )?.toLongOrNull() ?: 0L
            if (durationMs <= 0L) {
                null
            } else {
                Song(
                    id = entry.documentId,
                    uri = documentUri,
                    title = retriever.extractMetadata(
                        MediaMetadataRetriever.METADATA_KEY_TITLE,
                    )?.takeIf { it.isNotBlank() }
                        ?: entry.displayName.substringBeforeLast('.')
                            .takeIf { it.isNotBlank() }
                        ?: entry.displayName,
                    artist = retriever.extractMetadata(
                        MediaMetadataRetriever.METADATA_KEY_ARTIST,
                    )?.takeIf { it.isNotBlank() },
                    durationMs = durationMs,
                    dateModifiedMs = entry.dateModifiedMs,
                    albumArtUri = artworkCache.cache(
                        documentUri,
                        retriever.embeddedPicture ?: byteArrayOf(),
                    ),
                )
            }
        } catch (error: SecurityException) {
            throw error
        } catch (_: RuntimeException) {
            null
        } finally {
            retriever.release()
        }
    }

    private fun isAudioFile(displayName: String, mimeType: String?): Boolean {
        if (mimeType == DocumentsContract.Document.MIME_TYPE_DIR) {
            return false
        }

        if (mimeType?.startsWith("audio/", ignoreCase = true) == true) {
            return true
        }

        val extension = displayName.substringAfterLast('.', missingDelimiterValue = "")
            .lowercase(Locale.ROOT)
        return extension in AUDIO_EXTENSIONS
    }

    private data class AudioEntry(
        val documentId: String,
        val displayName: String,
        val mimeType: String?,
        val dateModifiedMs: Long,
    )

    private companion object {
        val AUDIO_PROJECTION = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
            DocumentsContract.Document.COLUMN_LAST_MODIFIED,
        )
        val AUDIO_EXTENSIONS = setOf(
            "aac",
            "amr",
            "aiff",
            "ape",
            "dff",
            "dsf",
            "flac",
            "m4a",
            "mka",
            "mp4",
            "mp3",
            "oga",
            "ogg",
            "opus",
            "wav",
            "webm",
            "wma",
        )
    }
}

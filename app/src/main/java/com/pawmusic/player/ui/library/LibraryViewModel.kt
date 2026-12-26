package com.pawmusic.player.ui.library

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.pawmusic.player.data.datastore.AppPreferences
import com.pawmusic.player.data.model.Playlist
import com.pawmusic.player.data.model.Song
import com.pawmusic.player.data.model.shuffledPlaylistOrder
import com.pawmusic.player.data.saf.SafSongScanner
import com.pawmusic.player.data.saf.ScanResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.Job
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.launch
import java.io.File

sealed interface LibraryUiState {
    data object Initializing : LibraryUiState
    data object Loading : LibraryUiState
    data class Ready(
        val songs: List<Song>,
        val playbackSongs: List<Song>,
        val skippedCount: Int,
    ) : LibraryUiState
    data class Empty(
        val skippedCount: Int,
    ) : LibraryUiState
    data object PermissionLost : LibraryUiState
    data object Error : LibraryUiState
    data object NeedsFolder : LibraryUiState
    data object NeedsAutoSync : LibraryUiState
}

internal fun <T> hasScanChanged(
    previousSongs: List<T>,
    previousSkippedCount: Int,
    songs: List<T>,
    skippedCount: Int,
): Boolean {
    return previousSongs != songs || previousSkippedCount != skippedCount
}

class LibraryViewModel(
    private val appPreferences: AppPreferences,
    private val scanner: SafSongScanner,
) : ViewModel() {
    private val _uiState = MutableStateFlow<LibraryUiState>(LibraryUiState.Initializing)
    val uiState: StateFlow<LibraryUiState> = _uiState.asStateFlow()
    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()
    private val _autoSyncEnabled = MutableStateFlow(true)
    val autoSyncEnabled: StateFlow<Boolean> = _autoSyncEnabled.asStateFlow()
    private val _playlists = MutableStateFlow<List<Playlist>>(emptyList())
    val playlists: StateFlow<List<Playlist>> = _playlists.asStateFlow()
    private val _librarySongs = MutableStateFlow<List<Song>>(emptyList())
    val librarySongs: StateFlow<List<Song>> = _librarySongs.asStateFlow()
    private val _activePlaylistId = MutableStateFlow<String?>(null)
    val activePlaylistId: StateFlow<String?> = _activePlaylistId.asStateFlow()
    private val _libraryShuffleOrder = MutableStateFlow<List<String>?>(null)
    private val initialization = CompletableDeferred<Unit>()
    private var scanJob: Job? = null
    private var autoSyncJob: Job? = null
    private var isInitialResume = true
    private var scannedSongs: List<Song> = emptyList()
    private var skippedCount = 0
    private var hasScanResult = false
    private var folderSelectionScanStarted = false

    init {
        viewModelScope.launch {
            appPreferences.libraryShuffleOrder.collectLatest { order ->
                _libraryShuffleOrder.value = order
                applySongs()
            }
        }
        viewModelScope.launch {
            appPreferences.autoSync.collectLatest { enabled ->
                _autoSyncEnabled.value = enabled
            }
        }
        viewModelScope.launch {
            appPreferences.playlists.collectLatest { playlists ->
                _playlists.value = playlists
                if (
                    _activePlaylistId.value != null &&
                    playlists.none { it.id == _activePlaylistId.value }
                ) {
                    _activePlaylistId.value = null
                }
                applySongs()
            }
        }
        viewModelScope.launch {
            try {
                val cachedSongs = appPreferences.cachedSongs.first()
                val folderUri = appPreferences.folderUri.first()
                if (!folderSelectionScanStarted) {
                    if (cachedSongs == null) {
                        _uiState.value = if (folderUri == null) {
                            LibraryUiState.NeedsFolder
                        } else {
                            LibraryUiState.NeedsAutoSync
                        }
                    } else {
                        scannedSongs = cachedSongs
                        hasScanResult = true
                        applySongs()
                    }
                }
                if (
                    !folderSelectionScanStarted &&
                    folderUri != null &&
                    appPreferences.autoSync.first()
                ) {
                    val job = viewModelScope.launch {
                        scan(Uri.parse(folderUri))
                    }
                    scanJob = job
                    autoSyncJob = job
                }
            } finally {
                initialization.complete(Unit)
            }
        }
    }

    fun syncOnResume() {
        if (isInitialResume) {
            isInitialResume = false
            return
        }
        if (scanJob?.isActive == true) {
            return
        }
        val job = viewModelScope.launch {
            initialization.await()
            if (!appPreferences.autoSync.first()) {
                return@launch
            }
            val uriString = appPreferences.folderUri.first()
            if (uriString != null) {
                scan(Uri.parse(uriString))
            }
        }
        scanJob = job
        autoSyncJob = job
    }

    fun retryScan() {
        if (scanJob?.isActive == true) {
            return
        }
        scanJob = viewModelScope.launch {
            initialization.await()
            val uriString = appPreferences.folderUri.first()
            if (uriString != null) {
                scan(Uri.parse(uriString))
            }
        }
    }

    fun clearFolder() {
        scanJob?.cancel()
        autoSyncJob = null
        _activePlaylistId.value = null
        _libraryShuffleOrder.value = null
        viewModelScope.launch {
            appPreferences.clearFolderUri()
            _uiState.value = LibraryUiState.NeedsFolder
        }
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
        applySongs()
    }

    fun setAutoSyncEnabled(enabled: Boolean) {
        if (!enabled) {
            autoSyncJob?.cancel()
            autoSyncJob = null
        }
        viewModelScope.launch {
            appPreferences.saveAutoSyncEnabled(enabled)
            _autoSyncEnabled.value = enabled
        }
    }

    fun createPlaylist(name: String) {
        viewModelScope.launch {
            appPreferences.createPlaylist(name)
        }
    }

    fun deletePlaylist(playlistId: String) {
        viewModelScope.launch {
            appPreferences.deletePlaylist(playlistId)
        }
    }

    fun renamePlaylist(playlistId: String, name: String) {
        viewModelScope.launch {
            appPreferences.renamePlaylist(playlistId, name)
        }
    }

    fun addSongToPlaylist(playlistId: String, songUri: String) {
        viewModelScope.launch {
            appPreferences.addSongToPlaylist(playlistId, songUri)
        }
    }

    fun removeSongFromPlaylist(playlistId: String, songUri: String) {
        viewModelScope.launch {
            appPreferences.removeSongFromPlaylist(playlistId, songUri)
        }
    }

    fun selectLibraryQueue(): List<Song> {
        _activePlaylistId.value = null
        applySongs()
        return _librarySongs.value
    }

    fun selectPlaylistForPlayback(playlistId: String): List<Song> {
        val playlist = _playlists.value.firstOrNull { it.id == playlistId }
            ?: throw IllegalArgumentException("Unknown playlist: $playlistId")
        _activePlaylistId.value = playlistId
        applySongs()
        return songsInPlaylist(playlist)
    }

    fun activePlaylistSongsForPlayback(): List<Song>? {
        val playlistId = _activePlaylistId.value ?: return null
        val playlist = _playlists.value.firstOrNull { it.id == playlistId } ?: return null
        return songsInPlaylist(playlist)
    }

    suspend fun shufflePlaylistForPlayback(playlistId: String): List<Song> {
        _activePlaylistId.value = playlistId
        val shuffledSongUris = appPreferences.shufflePlaylist(playlistId)
        applySongs()
        val songsByUri = scannedSongs.associateBy { it.uri.toString() }
        return shuffledSongUris.mapNotNull(songsByUri::get)
    }

    suspend fun shuffleLibraryForPlayback(): List<Song> {
        _activePlaylistId.value = null
        val songIds = sortSongs(scannedSongs)
            .map(Song::id)
            .shuffledPlaylistOrder()
        appPreferences.saveLibraryShuffleOrder(songIds)
        _libraryShuffleOrder.value = songIds
        applySongs()
        return _librarySongs.value
    }

    private suspend fun scan(treeUri: Uri, showLoading: Boolean = false) {
        val result = scanner.scan(treeUri)
        when (result) {
            is ScanResult.Success -> updateScannedSongs(result.songs, result.skippedCount)
            is ScanResult.Empty -> updateScannedSongs(emptyList(), result.skippedCount)
            ScanResult.PermissionLost -> {
                if (showLoading || !hasScanResult) {
                    _uiState.value = LibraryUiState.PermissionLost
                }
            }
            ScanResult.Error -> {
                if (showLoading || !hasScanResult) {
                    _uiState.value = LibraryUiState.Error
                }
            }
        }
    }

    private suspend fun updateScannedSongs(songs: List<Song>, newSkippedCount: Int) {
        val changed = !hasScanResult ||
            hasScanChanged(scannedSongs, skippedCount, songs, newSkippedCount)
        if (!changed) {
            return
        }

        scannedSongs = songs
        skippedCount = newSkippedCount
        hasScanResult = true
        appPreferences.saveSongCache(songs)
        applySongs()
    }

    private fun applySongs() {
        if (!hasScanResult) {
            return
        }
        if (scannedSongs.isEmpty()) {
            _librarySongs.value = emptyList()
            _uiState.value = LibraryUiState.Empty(skippedCount)
            return
        }

        val sortedSongs = sortSongs(scannedSongs)
        val librarySongs = _libraryShuffleOrder.value
            ?.let { orderSongs(sortedSongs, it) }
            ?: sortedSongs
        _librarySongs.value = librarySongs
        val playbackSongs = _activePlaylistId.value
            ?.let { id -> _playlists.value.firstOrNull { it.id == id } }
            ?.let(::songsInPlaylist)
            ?: librarySongs
        val visibleSongs = filterSongs(librarySongs, _searchQuery.value)
        _uiState.value = LibraryUiState.Ready(
            songs = visibleSongs,
            playbackSongs = playbackSongs,
            skippedCount = skippedCount,
        )
    }

    private fun songsInPlaylist(playlist: Playlist): List<Song> {
        val songsByUri = scannedSongs.associateBy { it.uri.toString() }
        return playlist.songUris.mapNotNull(songsByUri::get)
    }

    fun onFolderChanged() {
        scanJob?.cancel()
        autoSyncJob = null
        scannedSongs = emptyList()
        _librarySongs.value = emptyList()
        skippedCount = 0
        hasScanResult = false
        _activePlaylistId.value = null
        _libraryShuffleOrder.value = null
        _uiState.value = LibraryUiState.NeedsAutoSync
    }

    fun scanSelectedFolder(uri: Uri) {
        folderSelectionScanStarted = true
        scanJob?.cancel()
        autoSyncJob = null
        scannedSongs = emptyList()
        _librarySongs.value = emptyList()
        _activePlaylistId.value = null
        _libraryShuffleOrder.value = null
        skippedCount = 0
        hasScanResult = false
        _uiState.value = LibraryUiState.Loading
        scanJob = viewModelScope.launch {
            scan(uri, showLoading = true)
        }
    }
}

class LibraryViewModelFactory(
    private val appPreferences: AppPreferences,
    private val contentResolver: ContentResolver,
    private val cacheDir: File,
    private val context: Context,
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(LibraryViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return LibraryViewModel(
                appPreferences = appPreferences,
                scanner = SafSongScanner(
                    context = context,
                    contentResolver = contentResolver,
                    cacheDir = cacheDir,
                ),
            ) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}

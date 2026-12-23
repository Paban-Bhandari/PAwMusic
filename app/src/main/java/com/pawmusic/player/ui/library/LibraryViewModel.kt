package com.pawmusic.player.ui.library

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.pawmusic.player.data.datastore.AppPreferences
import com.pawmusic.player.data.model.Song
import com.pawmusic.player.data.model.SortPreference
import com.pawmusic.player.data.saf.SafSongScanner
import com.pawmusic.player.data.saf.ScanResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.io.File

sealed interface LibraryUiState {
    data object Loading : LibraryUiState
    data class Ready(
        val songs: List<Song>,
        val playbackSongs: List<Song>,
        val skippedCount: Int,
        val isRefreshing: Boolean = false,
    ) : LibraryUiState
    data class Empty(
        val skippedCount: Int,
        val isRefreshing: Boolean = false,
    ) : LibraryUiState
    data object PermissionLost : LibraryUiState
    data object Error : LibraryUiState
    data object NeedsFolder : LibraryUiState
    data object NeedsRefresh : LibraryUiState
}

class LibraryViewModel(
    private val appPreferences: AppPreferences,
    private val scanner: SafSongScanner,
) : ViewModel() {
    private val _uiState = MutableStateFlow<LibraryUiState>(LibraryUiState.NeedsRefresh)
    val uiState: StateFlow<LibraryUiState> = _uiState.asStateFlow()
    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()
    private val _sortPreference = MutableStateFlow(SortPreference.DEFAULT)
    val sortPreference: StateFlow<SortPreference> = _sortPreference.asStateFlow()
    private var refreshJob: Job? = null
    private var scannedSongs: List<Song> = emptyList()
    private var skippedCount = 0

    init {
        viewModelScope.launch {
            appPreferences.sortPreference.collectLatest { preference ->
                _sortPreference.value = preference
                applySongs()
            }
        }
        viewModelScope.launch {
            val cachedSongs = appPreferences.cachedSongs.first()
            if (cachedSongs == null) {
                val folderUri = appPreferences.folderUri.first()
                if (folderUri == null) {
                    _uiState.value = LibraryUiState.NeedsRefresh
                } else {
                    _uiState.value = LibraryUiState.Loading
                    scan(Uri.parse(folderUri))
                }
            } else {
                scannedSongs = cachedSongs
                skippedCount = 0
                if (cachedSongs.isEmpty()) {
                    _uiState.value = LibraryUiState.Empty(0)
                } else {
                    applySongs()
                }
            }
        }
    }

    fun refresh() {
        if (refreshJob?.isActive == true) {
            return
        }
        refreshJob = viewModelScope.launch {
            val currentState = _uiState.value
            _uiState.value = when (currentState) {
                is LibraryUiState.Ready -> currentState.copy(isRefreshing = true)
                is LibraryUiState.Empty -> currentState.copy(isRefreshing = true)
                else -> LibraryUiState.Loading
            }
            val uriString = appPreferences.folderUri.first()
            if (uriString == null) {
                _uiState.value = LibraryUiState.NeedsFolder
            } else {
                scan(Uri.parse(uriString))
            }
        }
    }

    fun clearFolder() {
        viewModelScope.launch {
            appPreferences.clearFolderUri()
            _uiState.value = LibraryUiState.NeedsFolder
        }
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
        applySongs()
    }

    fun setSortPreference(preference: SortPreference) {
        viewModelScope.launch {
            appPreferences.saveSortPreference(preference)
            _sortPreference.value = preference
            applySongs()
        }
    }

    private suspend fun scan(treeUri: Uri) {
        val wasRefreshing = _uiState.value is LibraryUiState.Ready &&
            (_uiState.value as LibraryUiState.Ready).isRefreshing
        val result = scanner.scan(treeUri)
        _uiState.value = when (result) {
            is ScanResult.Success -> LibraryUiState.Ready(
                songs = emptyList(),
                playbackSongs = result.songs,
                skippedCount = result.skippedCount,
                isRefreshing = wasRefreshing,
            )
            is ScanResult.Empty -> LibraryUiState.Empty(
                skippedCount = result.skippedCount,
                isRefreshing = wasRefreshing,
            )
            ScanResult.PermissionLost -> LibraryUiState.PermissionLost
            ScanResult.Error -> LibraryUiState.Error
        }
        if (result is ScanResult.Success) {
            scannedSongs = result.songs
            skippedCount = result.skippedCount
            appPreferences.saveSongCache(result.songs)
            applySongs()
        } else if (result is ScanResult.Empty) {
            scannedSongs = emptyList()
            skippedCount = result.skippedCount
            appPreferences.saveSongCache(emptyList())
        }
    }

    private fun applySongs() {
        if (scannedSongs.isEmpty()) {
            _uiState.value = LibraryUiState.Empty(skippedCount)
            return
        }

        val playbackSongs = sortSongs(scannedSongs, _sortPreference.value)
        val visibleSongs = filterSongs(playbackSongs, _searchQuery.value)
        val currentState = _uiState.value
        _uiState.value = LibraryUiState.Ready(
            songs = visibleSongs,
            playbackSongs = playbackSongs,
            skippedCount = skippedCount,
            isRefreshing = currentState is LibraryUiState.Ready &&
                currentState.isRefreshing,
        )
    }

    fun onFolderChanged() {
        scannedSongs = emptyList()
        skippedCount = 0
        _uiState.value = LibraryUiState.NeedsRefresh
    }

    fun scanSelectedFolder(uri: Uri) {
        if (refreshJob?.isActive == true) {
            return
        }
        refreshJob = viewModelScope.launch {
            scannedSongs = emptyList()
            skippedCount = 0
            _uiState.value = LibraryUiState.Loading
            scan(uri)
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

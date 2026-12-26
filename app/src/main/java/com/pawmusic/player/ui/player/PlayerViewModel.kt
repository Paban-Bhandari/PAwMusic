package com.pawmusic.player.ui.player

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.pawmusic.player.data.model.PlaybackState
import com.pawmusic.player.data.model.Playlist
import com.pawmusic.player.data.model.Song
import com.pawmusic.player.player.PAwMusicController
import com.pawmusic.player.player.PlaybackUiState
import com.pawmusic.player.data.datastore.AppPreferences
import com.pawmusic.player.ui.library.LibraryUiState
import com.pawmusic.player.ui.library.LibraryViewModel
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.FlowPreview

@OptIn(FlowPreview::class)
class PlayerViewModel(
    private val controller: PAwMusicController,
    private val libraryViewModel: LibraryViewModel,
    private val appPreferences: AppPreferences,
) : ViewModel() {
    val uiState: StateFlow<PlaybackUiState> = controller.uiState
    val playlists: StateFlow<List<Playlist>> = libraryViewModel.playlists
    val librarySongs: StateFlow<List<Song>> = libraryViewModel.librarySongs
    val activePlaylistId: StateFlow<String?> = libraryViewModel.activePlaylistId

    init {
        controller.connect()
        viewModelScope.launch {
            libraryViewModel.uiState.collectLatest { state ->
                if (state is LibraryUiState.Ready) {
                    val playbackState = appPreferences.playbackState.first()
                    controller.syncMediaItems(state.playbackSongs, playbackState)
                }
            }
        }
        viewModelScope.launch {
            controller.uiState
                .filter { it.currentSongId != null }
                .debounce(500L)
                .collectLatest { state ->
                    val songId = state.currentSongId ?: return@collectLatest
                    appPreferences.savePlaybackState(songId, state.positionMs)
                }
        }
    }

    fun togglePlayPause() {
        controller.togglePlayPause()
    }

    fun seekTo(positionMs: Long) {
        controller.seekTo(positionMs)
    }

    fun previous() {
        if (syncActivePlaylistQueueForNavigation()) {
            return
        }
        controller.previous()
    }

    fun next() {
        if (syncActivePlaylistQueueForNavigation()) {
            return
        }
        controller.next()
    }

    fun toggleShuffle() {
        controller.toggleShuffle()
    }

    fun toggleRepeatCurrent() {
        controller.toggleRepeatCurrent()
    }

    fun playSong(songId: String) {
        val songs = libraryViewModel.selectLibraryQueue()
        if (songs.any { it.id == songId }) {
            controller.playQueue(songs, songId)
        }
    }

    fun playPlaylist(playlistId: String) {
        val songs = libraryViewModel.selectPlaylistForPlayback(playlistId)
        songs.firstOrNull()?.let { song ->
            controller.playQueue(songs, song.id)
        }
    }

    fun shufflePlaylist(playlistId: String) {
        viewModelScope.launch {
            val songs = libraryViewModel.shufflePlaylistForPlayback(playlistId)
            songs.firstOrNull()?.let { song ->
                controller.playQueue(songs, song.id, shuffleEnabled = false)
            }
        }
    }

    fun shuffleLibrary() {
        viewModelScope.launch {
            val songs = libraryViewModel.shuffleLibraryForPlayback()
            songs.firstOrNull()?.let { song ->
                controller.playQueue(songs, song.id, shuffleEnabled = false)
            }
        }
    }

    fun addSongToPlaylist(playlistId: String, songUri: String) {
        libraryViewModel.addSongToPlaylist(playlistId, songUri)
    }

    fun removeSongFromPlaylist(playlistId: String, songUri: String) {
        libraryViewModel.removeSongFromPlaylist(playlistId, songUri)
    }

    private fun syncActivePlaylistQueueForNavigation(): Boolean {
        val playlistSongs = libraryViewModel.activePlaylistSongsForPlayback() ?: return false
        if (playlistSongs.isEmpty()) {
            return true
        }

        val currentPlayback = uiState.value
        val currentSongId = currentPlayback.currentSongId
        if (currentSongId == null || playlistSongs.none { it.id == currentSongId }) {
            controller.playQueue(
                songs = playlistSongs,
                startSongId = playlistSongs.first().id,
                shuffleEnabled = false,
            )
            return true
        }

        controller.syncMediaItems(
            songs = playlistSongs,
            playbackState = PlaybackState(currentSongId, currentPlayback.positionMs),
        )
        return false
    }

    fun playPlaylistSong(playlistId: String, songId: String) {
        val songs = libraryViewModel.selectPlaylistForPlayback(playlistId)
        if (songs.any { it.id == songId }) {
            controller.playQueue(songs, songId)
        }
    }

    fun clearForFolderChange() {
        controller.clearForFolderChange()
    }

    override fun onCleared() {
        controller.release()
        super.onCleared()
    }
}

class PlayerViewModelFactory(
    private val context: Context,
    private val libraryViewModel: LibraryViewModel,
    private val appPreferences: AppPreferences,
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(PlayerViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return PlayerViewModel(
                controller = PAwMusicController(context),
                libraryViewModel = libraryViewModel,
                appPreferences = appPreferences,
            ) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}

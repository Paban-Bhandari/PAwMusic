package com.pawmusic.player.ui.library

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.shadow
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.automirrored.filled.PlaylistPlay
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.pawmusic.player.R
import com.pawmusic.player.data.model.Song
import com.pawmusic.player.data.saf.FolderPickerUris
import com.pawmusic.player.ui.folder.FolderPickerViewModel
import com.pawmusic.player.ui.components.PAwMusicHeader
import com.pawmusic.player.ui.player.PlayerBar
import com.pawmusic.player.ui.player.PlayerViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
    viewModel: LibraryViewModel,
    playerViewModel: PlayerViewModel,
    folderViewModel: FolderPickerViewModel,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val autoSyncEnabled by viewModel.autoSyncEnabled.collectAsStateWithLifecycle()
    val playlists by viewModel.playlists.collectAsStateWithLifecycle()
    val librarySongs by viewModel.librarySongs.collectAsStateWithLifecycle()
    val playbackUiState by playerViewModel.uiState.collectAsStateWithLifecycle()
    val activePlaylistId by playerViewModel.activePlaylistId.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()
    val songCount = when (val state = uiState) {
        is LibraryUiState.Ready -> state.songs.size
        is LibraryUiState.Empty -> 0
        else -> null
    }
    var overflowMenuExpanded by remember { mutableStateOf(false) }
    var showingPlaylists by remember { mutableStateOf(false) }
    val navigationDockShape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)

    val openFolderLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree(),
    ) { uri ->
        uri?.let {
            folderViewModel.onFolderSelected(it) {
                playerViewModel.clearForFolderChange()
                viewModel.onFolderChanged()
                viewModel.scanSelectedFolder(it)
            }
        }
    }

    Scaffold(
        containerColor = Color(0xFF080808),
        topBar = {
            TopAppBar(
                title = {
                    PAwMusicHeader()
                },
                colors = androidx.compose.material3.TopAppBarDefaults.topAppBarColors(
                    containerColor = Color(0xFF080808),
                ),
                actions = {
                    if (!showingPlaylists) {
                        IconButton(
                            onClick = {
                                playerViewModel.shuffleLibrary()
                                coroutineScope.launch {
                                    listState.scrollToItem(0)
                                }
                            },
                            enabled = librarySongs.isNotEmpty(),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Shuffle,
                                contentDescription = stringResource(R.string.shuffle_library),
                                tint = Color.White,
                            )
                        }
                    }
                    IconButton(onClick = { overflowMenuExpanded = true }) {
                        Icon(
                            imageVector = Icons.Filled.MoreVert,
                            contentDescription = stringResource(R.string.more_options),
                        )
                    }
                    DropdownMenu(
                        expanded = overflowMenuExpanded,
                        onDismissRequest = { overflowMenuExpanded = false },
                    ) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.auto_sync)) },
                            onClick = {
                                viewModel.setAutoSyncEnabled(!autoSyncEnabled)
                            },
                            trailingIcon = {
                                Switch(
                                    checked = autoSyncEnabled,
                                    onCheckedChange = viewModel::setAutoSyncEnabled,
                                )
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.change_folder)) },
                            onClick = {
                                overflowMenuExpanded = false
                                openFolderLauncher.launch(
                                    FolderPickerUris.initialMusicUri(),
                                )
                            },
                        )
                    }
                },
            )
        },
        bottomBar = {
            Column(modifier = Modifier.fillMaxWidth()) {
                PlayerBar(playerViewModel)
                NavigationBar(
                    modifier = Modifier
                        .fillMaxWidth(0.86f)
                        .align(Alignment.CenterHorizontally)
                        .padding(vertical = 4.dp)
                        .height(80.dp)
                        .shadow(8.dp, navigationDockShape)
                        .clip(navigationDockShape),
                    containerColor = Color(0xFF080808),
                    tonalElevation = 0.dp,
                ) {
                    NavigationBarItem(
                        selected = !showingPlaylists,
                        onClick = { showingPlaylists = false },
                        icon = {
                            Icon(
                                imageVector = Icons.Filled.LibraryMusic,
                                contentDescription = null,
                            )
                        },
                        label = { Text(stringResource(R.string.library)) },
                        colors = NavigationBarItemDefaults.colors(
                            indicatorColor = MaterialTheme.colorScheme.primary,
                            selectedIconColor = Color.White,
                            selectedTextColor = Color.White,
                        ),
                    )
                    NavigationBarItem(
                        selected = showingPlaylists,
                        onClick = { showingPlaylists = true },
                        icon = {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.PlaylistPlay,
                                contentDescription = null,
                            )
                        },
                        label = { Text(stringResource(R.string.playlists)) },
                        colors = NavigationBarItemDefaults.colors(
                            indicatorColor = MaterialTheme.colorScheme.primary,
                            selectedIconColor = Color.White,
                            selectedTextColor = Color.White,
                        ),
                    )
                }
            }
        },
    ) { padding ->
        if (showingPlaylists) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
            ) {
                PlaylistScreen(
                    playlists = playlists,
                    songs = librarySongs,
                    activePlaylistId = activePlaylistId,
                    isPlaying = playbackUiState.isPlaying,
                    onCreatePlaylist = viewModel::createPlaylist,
                    onDeletePlaylist = viewModel::deletePlaylist,
                    onRenamePlaylist = viewModel::renamePlaylist,
                    onAddSong = viewModel::addSongToPlaylist,
                    onRemoveSong = viewModel::removeSongFromPlaylist,
                    onPlayPlaylist = playerViewModel::playPlaylist,
                    onShufflePlaylist = playerViewModel::shufflePlaylist,
                    onPlaySong = playerViewModel::playPlaylistSong,
                    onTogglePlayPause = playerViewModel::togglePlayPause,
                )
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
            ) {
            TextField(
                value = searchQuery,
                onValueChange = viewModel::setSearchQuery,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Filled.Search,
                        contentDescription = null,
                    )
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { viewModel.setSearchQuery("") }) {
                            Icon(
                                imageVector = Icons.Filled.Clear,
                                contentDescription = stringResource(R.string.clear_search),
                            )
                        }
                    }
                },
                placeholder = {
                    Text(stringResource(R.string.search_music))
                },
                singleLine = true,
                shape = RoundedCornerShape(28.dp),
                colors = TextFieldDefaults.colors(
                    focusedIndicatorColor = androidx.compose.ui.graphics.Color.Transparent,
                    unfocusedIndicatorColor = androidx.compose.ui.graphics.Color.Transparent,
                    disabledIndicatorColor = androidx.compose.ui.graphics.Color.Transparent,
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                ),
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Spacer(modifier = Modifier.weight(1f))
                songCount?.let { count ->
                    Text(
                        text = pluralStringResource(R.plurals.song_count, count, count),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .weight(1f),
            ) {
                when (val state = uiState) {
                    LibraryUiState.Initializing -> Unit

                    LibraryUiState.Loading -> {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator()
                        }
                    }

                    is LibraryUiState.Ready -> {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            state = listState,
                        ) {
                            if (state.skippedCount > 0) {
                                item {
                                    Text(
                                        text = stringResource(
                                            R.string.skipped_files,
                                            state.skippedCount,
                                        ),
                                        modifier = Modifier.padding(16.dp),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                            }
                            items(state.songs, key = { it.id }) { song ->
                                SongRow(
                                    song = song,
                                    onClick = { playerViewModel.playSong(song.id) },
                                )
                            }
                        }
                    }

                    is LibraryUiState.Empty -> {
                        StateMessage(
                            message = if (state.skippedCount == 0) {
                                stringResource(R.string.empty_folder)
                            } else {
                                stringResource(R.string.no_playable_files, state.skippedCount)
                            },
                        )
                    }

                    LibraryUiState.PermissionLost -> {
                        StateMessage(
                            message = stringResource(R.string.permission_lost),
                            actionLabel = stringResource(R.string.choose_folder_again),
                            onAction = viewModel::clearFolder,
                        )
                    }

                    LibraryUiState.Error -> {
                        StateMessage(
                            message = stringResource(R.string.scan_error),
                            actionLabel = stringResource(R.string.try_again),
                            onAction = viewModel::retryScan,
                        )
                    }

                    LibraryUiState.NeedsFolder -> {
                        StateMessage(
                            message = stringResource(R.string.choose_folder_intro),
                        )
                    }

                    LibraryUiState.NeedsAutoSync -> {
                        StateMessage(message = stringResource(R.string.no_cached_music))
                    }
                }
            }
        }
    }
}
}

@Composable
internal fun SongRow(
    song: Song,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AsyncImage(
            model = song.albumArtUri,
            placeholder = painterResource(R.drawable.ic_album_placeholder),
            error = painterResource(R.drawable.ic_album_placeholder),
            contentDescription = stringResource(R.string.album_art, song.title),
            modifier = Modifier
                .size(56.dp)
                .clip(RoundedCornerShape(12.dp)),
            contentScale = ContentScale.Crop,
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = song.title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = song.artist ?: stringResource(R.string.unknown_artist),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Text(
            text = formatDuration(song.durationMs),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun StateMessage(
    message: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = message,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (actionLabel != null && onAction != null) {
                Button(
                    onClick = onAction,
                    modifier = Modifier.padding(top = 24.dp),
                ) {
                    Text(actionLabel)
                }
            }
        }
    }
}

private fun formatDuration(durationMs: Long): String {
    val totalSeconds = durationMs / 1000L
    val minutes = totalSeconds / 60L
    val seconds = totalSeconds % 60L
    return "%d:%02d".format(minutes, seconds)
}

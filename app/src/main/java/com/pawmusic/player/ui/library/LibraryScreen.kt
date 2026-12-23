package com.pawmusic.player.ui.library

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.pawmusic.player.R
import com.pawmusic.player.data.model.Song
import com.pawmusic.player.data.model.SortDirection
import com.pawmusic.player.data.model.SortField
import com.pawmusic.player.data.model.SortPreference
import com.pawmusic.player.data.saf.FolderPickerUris
import com.pawmusic.player.ui.folder.FolderPickerViewModel
import com.pawmusic.player.ui.components.PAwMusicHeader
import com.pawmusic.player.ui.player.PlayerBar
import com.pawmusic.player.ui.player.PlayerViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
    viewModel: LibraryViewModel,
    playerViewModel: PlayerViewModel,
    folderViewModel: FolderPickerViewModel,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val sortPreference by viewModel.sortPreference.collectAsStateWithLifecycle()
    var sortMenuExpanded by remember { mutableStateOf(false) }
    var overflowMenuExpanded by remember { mutableStateOf(false) }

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
                    IconButton(onClick = { sortMenuExpanded = true }) {
                        Icon(
                            imageVector = Icons.Filled.Sort,
                            contentDescription = stringResource(R.string.sort),
                        )
                    }
                    DropdownMenu(
                        expanded = sortMenuExpanded,
                        onDismissRequest = { sortMenuExpanded = false },
                    ) {
                        SortField.entries.forEach { field ->
                            SortDirection.entries.forEach { direction ->
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            stringResource(
                                                R.string.sort_option,
                                                sortFieldLabel(field),
                                                sortDirectionLabel(direction),
                                            ),
                                        )
                                    },
                                    onClick = {
                                        viewModel.setSortPreference(
                                            SortPreference(field, direction),
                                        )
                                        sortMenuExpanded = false
                                    },
                                )
                            }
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
                            text = { Text(stringResource(R.string.change_folder)) },
                            onClick = {
                                overflowMenuExpanded = false
                                openFolderLauncher.launch(
                                    FolderPickerUris.initialMusicUri(),
                                )
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.refresh)) },
                            onClick = {
                                overflowMenuExpanded = false
                                viewModel.refresh()
                            },
                        )
                    }
                },
            )
        },
        bottomBar = {
            PlayerBar(playerViewModel)
        },
    ) { padding ->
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

            Text(
                text = stringResource(
                    R.string.sort_option,
                    sortFieldLabel(sortPreference.field),
                    sortDirectionLabel(sortPreference.direction),
                ),
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )

            PullToRefreshBox(
                isRefreshing = when (val state = uiState) {
                    LibraryUiState.Loading -> true
                    is LibraryUiState.Ready -> state.isRefreshing
                    is LibraryUiState.Empty -> state.isRefreshing
                    else -> false
                },
                onRefresh = viewModel::refresh,
                modifier = Modifier
                    .fillMaxSize()
                    .weight(1f),
            ) {
                when (val state = uiState) {
                    LibraryUiState.Loading -> {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator()
                        }
                    }

                    is LibraryUiState.Ready -> {
                        LazyColumn(modifier = Modifier.fillMaxSize()) {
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
                            onAction = viewModel::refresh,
                        )
                    }

                    LibraryUiState.NeedsFolder -> {
                        StateMessage(
                            message = stringResource(R.string.choose_folder_intro),
                        )
                    }

                    LibraryUiState.NeedsRefresh -> {
                        StateMessage(
                            message = stringResource(R.string.no_cached_music),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SongRow(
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
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
        Text(
            text = formatDuration(song.durationMs),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun sortFieldLabel(field: SortField): String {
    return stringResource(
        when (field) {
            SortField.TITLE -> R.string.sort_title
            SortField.ARTIST -> R.string.sort_artist
            SortField.DURATION -> R.string.sort_duration
            SortField.DATE_MODIFIED -> R.string.sort_date_modified
        },
    )
}

@Composable
private fun sortDirectionLabel(direction: SortDirection): String {
    return stringResource(
        when (direction) {
            SortDirection.ASCENDING -> R.string.sort_ascending
            SortDirection.DESCENDING -> R.string.sort_descending
        },
    )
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

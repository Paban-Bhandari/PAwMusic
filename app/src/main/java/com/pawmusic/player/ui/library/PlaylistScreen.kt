package com.pawmusic.player.ui.library

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp
import com.pawmusic.player.R
import com.pawmusic.player.data.model.Playlist
import com.pawmusic.player.data.model.Song
import coil3.compose.AsyncImage

@Composable
fun PlaylistScreen(
    playlists: List<Playlist>,
    songs: List<Song>,
    activePlaylistId: String?,
    isPlaying: Boolean,
    onCreatePlaylist: (String) -> Unit,
    onDeletePlaylist: (String) -> Unit,
    onRenamePlaylist: (String, String) -> Unit,
    onAddSong: (String, String) -> Unit,
    onRemoveSong: (String, String) -> Unit,
    onPlayPlaylist: (String) -> Unit,
    onShufflePlaylist: (String) -> Unit,
    onPlaySong: (String, String) -> Unit,
    onTogglePlayPause: () -> Unit,
) {
    var selectedPlaylistId by remember { mutableStateOf<String?>(null) }
    var creatingPlaylist by remember { mutableStateOf(false) }
    var deletingPlaylist by remember { mutableStateOf<Playlist?>(null) }
    var renamingPlaylist by remember { mutableStateOf<Playlist?>(null) }
    var addingSongsToPlaylistId by remember { mutableStateOf<String?>(null) }
    val selectedPlaylist = playlists.firstOrNull { it.id == selectedPlaylistId }
    val songsByUri = remember(songs) { songs.associateBy { it.uri.toString() } }
    val availableSongUris = remember(songs) {
        songs.mapTo(mutableSetOf()) { it.uri.toString() }
    }

    LaunchedEffect(playlists, selectedPlaylistId) {
        if (selectedPlaylistId != null && selectedPlaylist == null) {
            selectedPlaylistId = null
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        if (selectedPlaylist == null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = if (playlists.isEmpty()) 0.dp else 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.playlists),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Button(onClick = { creatingPlaylist = true }) {
                    Text(stringResource(R.string.create_playlist))
                }
            }
            if (playlists.isEmpty()) {
                Text(
                    text = stringResource(R.string.no_playlists),
                    modifier = Modifier.padding(top = 24.dp),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(bottom = 12.dp),
                ) {
                    items(playlists, key = Playlist::id) { playlist ->
                        PlaylistRow(
                            playlist = playlist,
                            songCount = playlist.songUris.count(availableSongUris::contains),
                            durationMs = playlist.songUris
                                .mapNotNull(songsByUri::get)
                                .sumOf(Song::durationMs),
                            canPlay = playlist.songUris.any(availableSongUris::contains),
                            isPlaying = activePlaylistId == playlist.id && isPlaying,
                            onOpen = { selectedPlaylistId = playlist.id },
                            onPlay = {
                                if (activePlaylistId == playlist.id && isPlaying) {
                                    onTogglePlayPause()
                                } else {
                                    onPlayPlaylist(playlist.id)
                                }
                            },
                            onRename = { renamingPlaylist = playlist },
                            onDelete = { deletingPlaylist = playlist },
                        )
                    }
                }
            }
        } else {
            TextButton(
                onClick = { selectedPlaylistId = null },
                modifier = Modifier.align(Alignment.Start),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = null,
                )
                Text(
                    text = stringResource(R.string.back_to_playlists),
                    modifier = Modifier.padding(start = 8.dp),
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = selectedPlaylist.name,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                PlaylistActionsMenu(
                    onRename = { renamingPlaylist = selectedPlaylist },
                    onDelete = { deletingPlaylist = selectedPlaylist },
                )
            }
            val playlistSongs = selectedPlaylist.songUris.mapNotNull(songsByUri::get)
            Text(
                text = playlistSummary(
                    playlistSongs.size,
                    playlistSongs.sumOf(Song::durationMs),
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 8.dp),
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = { onPlayPlaylist(selectedPlaylist.id) },
                    enabled = selectedPlaylist.songUris.any(availableSongUris::contains),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        imageVector = Icons.Filled.PlayArrow,
                        contentDescription = null,
                    )
                    Text(
                        text = stringResource(R.string.play_playlist),
                        modifier = Modifier.padding(start = 8.dp),
                    )
                }
                OutlinedButton(
                    onClick = { onShufflePlaylist(selectedPlaylist.id) },
                    enabled = selectedPlaylist.songUris.any(availableSongUris::contains),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Shuffle,
                        contentDescription = null,
                    )
                    Text(
                        text = stringResource(R.string.shuffle_playlist),
                        modifier = Modifier.padding(start = 8.dp),
                    )
                }
            }
            OutlinedButton(
                onClick = { addingSongsToPlaylistId = selectedPlaylist.id },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
            ) {
                Text(stringResource(R.string.manage_playlist_songs))
            }

            if (playlistSongs.isEmpty()) {
                Text(
                    text = stringResource(R.string.empty_playlist),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                ) {
                    items(playlistSongs, key = { it.uri.toString() }) { song ->
                        SongRow(
                            song = song,
                            onClick = {
                                onPlaySong(selectedPlaylist.id, song.id)
                            },
                        )
                    }
                }
            }
        }
    }

    if (creatingPlaylist) {
        CreatePlaylistDialog(
            onDismiss = { creatingPlaylist = false },
            onCreate = { name ->
                onCreatePlaylist(name)
                creatingPlaylist = false
            },
        )
    }

    renamingPlaylist?.let { playlist ->
        RenamePlaylistDialog(
            playlist = playlist,
            onDismiss = { renamingPlaylist = null },
            onRename = { name ->
                onRenamePlaylist(playlist.id, name)
                renamingPlaylist = null
            },
        )
    }

    deletingPlaylist?.let { playlist ->
        AlertDialog(
            onDismissRequest = { deletingPlaylist = null },
            title = { Text(stringResource(R.string.delete_playlist)) },
            text = {
                Text(stringResource(R.string.delete_playlist_confirmation, playlist.name))
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeletePlaylist(playlist.id)
                        deletingPlaylist = null
                    },
                ) {
                    Text(stringResource(R.string.delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingPlaylist = null }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }

    playlists.firstOrNull { it.id == addingSongsToPlaylistId }?.let { playlist ->
        AddSongsDialog(
            playlist = playlist,
            songs = songs,
            onAddSong = onAddSong,
            onRemoveSong = onRemoveSong,
            onDismiss = { addingSongsToPlaylistId = null },
        )
    }
}

@Composable
private fun PlaylistRow(
    playlist: Playlist,
    songCount: Int,
    durationMs: Long,
    canPlay: Boolean,
    isPlaying: Boolean,
    onOpen: () -> Unit,
    onPlay: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
) {
    Surface(
        onClick = onOpen,
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(1f),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(10.dp),
        ) {
            Text(
                text = playlist.name,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = playlistSummary(songCount, durationMs),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center,
            ) {
                Surface(
                    modifier = Modifier.size(40.dp),
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.MusicNote,
                            contentDescription = null,
                            modifier = Modifier.size(24.dp),
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onPlay, enabled = canPlay) {
                    Icon(
                        imageVector = if (isPlaying) {
                            Icons.Filled.Pause
                        } else {
                            Icons.Filled.PlayArrow
                        },
                        contentDescription = stringResource(
                            if (isPlaying) R.string.pause else R.string.play,
                        ),
                        tint = MaterialTheme.colorScheme.onSurface,
                    )
                }
                PlaylistActionsMenu(onRename = onRename, onDelete = onDelete)
            }
        }
    }
}

@Composable
private fun PlaylistActionsMenu(
    onRename: () -> Unit,
    onDelete: () -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { expanded = true }) {
            Icon(
                imageVector = Icons.Filled.MoreVert,
                contentDescription = stringResource(R.string.playlist_options),
                tint = MaterialTheme.colorScheme.onSurface,
            )
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
        ) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.rename_playlist)) },
                onClick = {
                    expanded = false
                    onRename()
                },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.delete_playlist)) },
                onClick = {
                    expanded = false
                    onDelete()
                },
            )
        }
    }
}

@Composable
private fun RenamePlaylistDialog(
    playlist: Playlist,
    onDismiss: () -> Unit,
    onRename: (String) -> Unit,
) {
    var name by remember(playlist.id) { mutableStateOf(playlist.name) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.rename_playlist)) },
        text = {
            TextField(
                value = name,
                onValueChange = { name = it },
                label = { Text(stringResource(R.string.playlist_name)) },
                singleLine = true,
            )
        },
        confirmButton = {
            TextButton(
                onClick = { onRename(name.trim()) },
                enabled = name.isNotBlank(),
            ) {
                Text(stringResource(R.string.rename))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        },
    )
}

@Composable
private fun CreatePlaylistDialog(
    onDismiss: () -> Unit,
    onCreate: (String) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.create_playlist)) },
        text = {
            TextField(
                value = name,
                onValueChange = { name = it },
                label = { Text(stringResource(R.string.playlist_name)) },
                singleLine = true,
            )
        },
        confirmButton = {
            TextButton(
                onClick = { onCreate(name.trim()) },
                enabled = name.isNotBlank(),
            ) {
                Text(stringResource(R.string.create))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        },
    )
}

@Composable
private fun playlistSummary(songCount: Int, durationMs: Long): String {
    val songCountLabel = pluralStringResource(
        R.plurals.playlist_song_count,
        songCount,
        songCount,
    )
    return stringResource(
        R.string.playlist_summary,
        songCountLabel,
        formatPlaylistDuration(durationMs),
    )
}

private fun formatPlaylistDuration(durationMs: Long): String {
    val totalSeconds = durationMs / 1000L
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0L) {
        "%d:%02d:%02d".format(hours, minutes, seconds)
    } else {
        "%d:%02d".format(minutes, seconds)
    }
}

@Composable
private fun AddSongsDialog(
    playlist: Playlist,
    songs: List<Song>,
    onAddSong: (String, String) -> Unit,
    onRemoveSong: (String, String) -> Unit,
    onDismiss: () -> Unit,
) {
    var query by remember(playlist.id) { mutableStateOf("") }
    val playlistSongs = remember(songs, playlist.songUris) {
        songs.filter { it.uri.toString() in playlist.songUris }
    }
    val matchingSongs = remember(songs, query) {
        val normalizedQuery = query.trim()
        if (normalizedQuery.isEmpty()) {
            songs
        } else {
            songs.filter { song ->
                song.title.contains(normalizedQuery, ignoreCase = true) ||
                    song.artist?.contains(normalizedQuery, ignoreCase = true) == true
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = playlist.name,
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFFA855F7),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = playlistSummary(
                        playlistSongs.size,
                        playlistSongs.sumOf(Song::durationMs),
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = stringResource(R.string.close),
                    )
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(28.dp),
                    color = Color(0xFF29252F),
                ) {
                    TextField(
                        value = query,
                        onValueChange = { query = it },
                        modifier = Modifier.fillMaxWidth(),
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Filled.Search,
                                contentDescription = null,
                            )
                        },
                        trailingIcon = {
                            if (query.isNotEmpty()) {
                                IconButton(onClick = { query = "" }) {
                                    Icon(
                                        imageVector = Icons.Filled.Clear,
                                        contentDescription = stringResource(R.string.clear_search),
                                    )
                                }
                            }
                        },
                        placeholder = { Text(stringResource(R.string.search_music)) },
                        singleLine = true,
                        shape = RoundedCornerShape(28.dp),
                        colors = TextFieldDefaults.colors(
                            focusedIndicatorColor = Color.Transparent,
                            unfocusedIndicatorColor = Color.Transparent,
                            disabledIndicatorColor = Color.Transparent,
                            focusedContainerColor = Color.Transparent,
                            unfocusedContainerColor = Color.Transparent,
                            disabledContainerColor = Color.Transparent,
                        ),
                    )
                }
                if (songs.isEmpty()) {
                    Text(stringResource(R.string.no_songs_available))
                } else if (matchingSongs.isEmpty()) {
                    Text(stringResource(R.string.no_matching_songs))
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 300.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        items(matchingSongs, key = { it.uri.toString() }) { song ->
                            val songUri = song.uri.toString()
                            val alreadyAdded = songUri in playlist.songUris
                            PlaylistSongPickerRow(
                                song = song,
                                alreadyAdded = alreadyAdded,
                                onClick = {
                                    if (alreadyAdded) {
                                        onRemoveSong(playlist.id, songUri)
                                    } else {
                                        onAddSong(playlist.id, songUri)
                                    }
                                },
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {},
    )
}

@Composable
private fun PlaylistSongPickerRow(
    song: Song,
    alreadyAdded: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Row(
            modifier = Modifier.padding(8.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AsyncImage(
                model = song.albumArtUri,
                placeholder = painterResource(R.drawable.ic_album_placeholder),
                error = painterResource(R.drawable.ic_album_placeholder),
                contentDescription = stringResource(R.string.album_art, song.title),
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(10.dp)),
                contentScale = ContentScale.Crop,
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = song.title,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = song.artist ?: stringResource(R.string.unknown_artist),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = formatPlaylistDuration(song.durationMs),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (alreadyAdded) {
                OutlinedButton(onClick = onClick) {
                    Text(stringResource(R.string.remove))
                }
            } else {
                Button(
                    onClick = onClick,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFFA855F7),
                        contentColor = Color.White,
                    ),
                ) {
                    Text(stringResource(R.string.add))
                }
            }
        }
    }
}

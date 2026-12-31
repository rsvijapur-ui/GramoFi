package com.auradac.player.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.auradac.player.data.db.PlaylistEntity
import com.auradac.player.data.db.TrackEntity
import com.auradac.player.ui.components.TrackRow
import com.auradac.player.ui.theme.AuraColors
import com.auradac.player.ui.theme.bouncyPress
import kotlinx.coroutines.flow.Flow

@Composable
fun PlaylistsScreen(
    playlists: List<PlaylistEntity>,
    favorites: List<TrackEntity>,
    currentTrackId: Long?,
    observePlaylistTracks: (Long) -> Flow<List<TrackEntity>>,
    onCreatePlaylist: (String) -> Unit,
    onDeletePlaylist: (Long) -> Unit,
    onExportM3u8: (PlaylistEntity) -> Unit,
    onPlayTracks: (List<TrackEntity>, Int) -> Unit,
    onToggleFavorite: (TrackEntity) -> Unit,
    onPlayNext: (TrackEntity) -> Unit,
    onAddToQueue: (TrackEntity) -> Unit,
    onAddToPlaylist: (TrackEntity) -> Unit,
    onInspectTags: (TrackEntity) -> Unit,
    onDeleteTrack: (TrackEntity) -> Unit = {}
) {
    var showFavorites by remember { mutableStateOf(false) }
    var selectedPlaylist by remember { mutableStateOf<PlaylistEntity?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var newName by remember { mutableStateOf("") }

    androidx.activity.compose.BackHandler(enabled = showFavorites || selectedPlaylist != null) {
        showFavorites = false
        selectedPlaylist = null
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (showFavorites || selectedPlaylist != null) {
                    IconButton(onClick = { showFavorites = false; selectedPlaylist = null }) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, null, tint = AuraColors.TextPrimary)
                    }
                }
                Column {
                    Text(
                        when {
                            showFavorites -> "Favorites"
                            selectedPlaylist != null -> selectedPlaylist!!.name
                            else -> "Playlists"
                        },
                        style = MaterialTheme.typography.headlineSmall
                    )
                    Text(
                        when {
                            showFavorites -> "${favorites.size} liked tracks"
                            selectedPlaylist != null -> "Custom playlist"
                            else -> "Favorites & custom M3U8 playlists"
                        },
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
            if (!showFavorites && selectedPlaylist == null) {
                val newSrc = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
                Button(
                    onClick = { showCreateDialog = true },
                    interactionSource = newSrc,
                    colors = ButtonDefaults.buttonColors(containerColor = AuraColors.Gold),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier.bouncyPress(newSrc, 0.90f)
                ) {
                    Icon(Icons.Rounded.Add, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("New")
                }
            } else if (selectedPlaylist != null) {
                val expSrc = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
                IconButton(
                    onClick = { onExportM3u8(selectedPlaylist!!) },
                    interactionSource = expSrc,
                    modifier = Modifier.bouncyPress(expSrc, 0.82f)
                ) {
                    Icon(Icons.Rounded.FileDownload, contentDescription = "Export M3U8", tint = AuraColors.Cyan)
                }
            }
        }

        when {
            showFavorites -> {
                if (favorites.isEmpty()) {
                    Text(
                        "Tap the heart icon on any track to save it here.",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(24.dp)
                    )
                } else {
                    LazyColumn(contentPadding = PaddingValues(bottom = 168.dp)) {
                        itemsIndexed(favorites, key = { _, t -> t.id }) { idx, track ->
                            TrackRow(
                                track = track,
                                isCurrent = track.id == currentTrackId,
                                onClick = { onPlayTracks(favorites, idx) },
                                onToggleFavorite = { onToggleFavorite(track) },
                                onPlayNext = { onPlayNext(track) },
                                onAddToQueue = { onAddToQueue(track) },
                                onAddToPlaylist = { onAddToPlaylist(track) },
                                onInspectTags = { onInspectTags(track) },
                                onDeleteTrack = onDeleteTrack
                            )
                        }
                    }
                }
            }
            selectedPlaylist != null -> {
                val plTracks by observePlaylistTracks(selectedPlaylist!!.id).collectAsState(initial = emptyList())
                if (plTracks.isEmpty()) {
                    Text(
                        "Empty playlist. Use the menu on any track to add it here.",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(24.dp)
                    )
                } else {
                    Button(
                        onClick = { onPlayTracks(plTracks, 0) },
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(containerColor = AuraColors.Gold),
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                    ) {
                        Icon(Icons.Rounded.PlayArrow, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Play All (${plTracks.size})")
                    }
                    LazyColumn(contentPadding = PaddingValues(bottom = 168.dp)) {
                        itemsIndexed(plTracks, key = { idx, t -> "${t.id}_$idx" }) { idx, track ->
                            TrackRow(
                                track = track,
                                isCurrent = track.id == currentTrackId,
                                onClick = { onPlayTracks(plTracks, idx) },
                                onToggleFavorite = { onToggleFavorite(track) },
                                onPlayNext = { onPlayNext(track) },
                                onAddToQueue = { onAddToQueue(track) },
                                onAddToPlaylist = { onAddToPlaylist(track) },
                                onInspectTags = { onInspectTags(track) },
                                onDeleteTrack = onDeleteTrack
                            )
                        }
                    }
                }
            }
            else -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 168.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        com.auradac.player.ui.theme.GlassCard(
                            cornerRadius = 20.dp,
                            tint = AuraColors.Rose,
                            borderTint = AuraColors.Rose,
                            elevated = true,
                            onClick = { showFavorites = true },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.Favorite, null, tint = AuraColors.Rose, modifier = Modifier.size(28.dp))
                                Spacer(Modifier.width(14.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Favorites", style = MaterialTheme.typography.titleMedium)
                                    Text("${favorites.size} track${if (favorites.size == 1) "" else "s"}", style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }
                    items(playlists, key = { it.id }) { pl ->
                        com.auradac.player.ui.theme.GlassCard(
                            cornerRadius = 18.dp,
                            onClick = { selectedPlaylist = pl },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.QueueMusic, null, tint = AuraColors.Gold, modifier = Modifier.size(26.dp))
                                Spacer(Modifier.width(12.dp))
                                Text(pl.name, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                                IconButton(onClick = { onExportM3u8(pl) }, modifier = Modifier.size(34.dp)) {
                                    Icon(Icons.Rounded.FileDownload, "Export M3U8", tint = AuraColors.Cyan, modifier = Modifier.size(18.dp))
                                }
                                IconButton(onClick = { onDeletePlaylist(pl.id) }, modifier = Modifier.size(34.dp)) {
                                    Icon(Icons.Rounded.DeleteOutline, "Delete", tint = AuraColors.TextMuted, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                    item { Spacer(Modifier.height(16.dp)) }
                }
            }
        }
    }

    if (showCreateDialog) {
        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            containerColor = AuraColors.SurfaceElevated,
            title = { Text("Create Playlist") },
            text = {
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    label = { Text("Playlist name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (newName.isNotBlank()) {
                            onCreatePlaylist(newName)
                            newName = ""
                        }
                        showCreateDialog = false
                    }
                ) { Text("Create", color = AuraColors.Gold) }
            },
            dismissButton = {
                TextButton(onClick = { showCreateDialog = false }) { Text("Cancel", color = AuraColors.TextSecondary) }
            }
        )
    }
}

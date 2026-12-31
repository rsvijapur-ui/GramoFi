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
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.auradac.player.data.db.SavedFolderEntity
import com.auradac.player.data.db.TrackEntity
import com.auradac.player.ui.FolderGroup
import com.auradac.player.ui.components.SpecBadge
import com.auradac.player.ui.components.TrackRow
import com.auradac.player.ui.theme.AuraColors
import com.auradac.player.ui.theme.bouncyPress

@Composable
fun FoldersScreen(
    folders: List<FolderGroup>,
    savedSafFolders: List<SavedFolderEntity>,
    currentTrackId: Long?,
    onAddSafFolder: () -> Unit,
    onRemoveSafFolder: (String) -> Unit,
    onPlayTracks: (List<TrackEntity>, Int) -> Unit,
    onAddAllToQueue: (List<TrackEntity>) -> Unit,
    onToggleFavorite: (TrackEntity) -> Unit,
    onPlayNext: (TrackEntity) -> Unit,
    onAddToQueue: (TrackEntity) -> Unit,
    onAddToPlaylist: (TrackEntity) -> Unit,
    onInspectTags: (TrackEntity) -> Unit,
    onDeleteTrack: (TrackEntity) -> Unit = {}
) {
    var openFolder by remember { mutableStateOf<FolderGroup?>(null) }

    androidx.activity.compose.BackHandler(enabled = openFolder != null) {
        openFolder = null
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (openFolder != null) {
                    IconButton(onClick = { openFolder = null }) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, null, tint = AuraColors.TextPrimary)
                    }
                }
                Column {
                    Text(
                        openFolder?.folderName ?: "Folders",
                        style = MaterialTheme.typography.headlineSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        openFolder?.let { "${it.tracks.size} audio files" } ?: "Browse local & SD card trees (incl. DSD)",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
            if (openFolder == null) {
                val addSrc = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
                Button(
                    onClick = onAddSafFolder,
                    interactionSource = addSrc,
                    colors = ButtonDefaults.buttonColors(containerColor = AuraColors.CyanDim, contentColor = AuraColors.Cyan),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier.bouncyPress(addSrc, 0.90f)
                ) {
                    Icon(Icons.Rounded.CreateNewFolder, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Add Folder")
                }
            }
        }

        val active = openFolder
        if (active != null) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val playSrc = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
                Button(
                    onClick = { onPlayTracks(active.tracks, 0) },
                    interactionSource = playSrc,
                    colors = ButtonDefaults.buttonColors(containerColor = AuraColors.Gold),
                    modifier = Modifier.bouncyPress(playSrc, 0.90f)
                ) {
                    Icon(Icons.Rounded.PlayArrow, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Play All")
                }
                val qSrc = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
                Button(
                    onClick = { onAddAllToQueue(active.tracks) },
                    interactionSource = qSrc,
                    colors = ButtonDefaults.buttonColors(containerColor = AuraColors.SurfaceElevated, contentColor = AuraColors.TextPrimary),
                    modifier = Modifier.bouncyPress(qSrc, 0.90f)
                ) {
                    Icon(Icons.AutoMirrored.Rounded.PlaylistAdd, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Queue All")
                }
            }
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 168.dp)
            ) {
                itemsIndexed(active.tracks, key = { _, t -> t.id }) { idx, track ->
                    TrackRow(
                        track = track,
                        isCurrent = track.id == currentTrackId,
                        onClick = { onPlayTracks(active.tracks, idx) },
                        onToggleFavorite = { onToggleFavorite(track) },
                        onPlayNext = { onPlayNext(track) },
                        onAddToQueue = { onAddToQueue(track) },
                        onAddToPlaylist = { onAddToPlaylist(track) },
                        onInspectTags = { onInspectTags(track) },
                        onDeleteTrack = onDeleteTrack
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 168.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (savedSafFolders.isNotEmpty()) {
                    item {
                        Text(
                            "MOUNTED SAF FOLDERS",
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                    items(savedSafFolders, key = { it.treeUri }) { saf ->
                        com.auradac.player.ui.theme.GlassCard(
                            cornerRadius = 16.dp,
                            tint = AuraColors.Cyan,
                            borderTint = AuraColors.Cyan,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.Folder, null, tint = AuraColors.Cyan, modifier = Modifier.size(20.dp))
                                Spacer(Modifier.width(10.dp))
                                Text(saf.displayName, modifier = Modifier.weight(1f), color = AuraColors.TextPrimary)
                                IconButton(onClick = { onRemoveSafFolder(saf.treeUri) }, modifier = Modifier.size(30.dp)) {
                                    Icon(Icons.Rounded.DeleteOutline, null, tint = AuraColors.TextMuted, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                    item {
                        Text(
                            "DISCOVERED DIRECTORIES",
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.padding(top = 8.dp)
                        )
                    }
                }

                items(folders, key = { it.folderPath }) { folder ->
                    val hiResCount = folder.tracks.count { it.isHiRes }
                    com.auradac.player.ui.theme.GlassCard(
                        cornerRadius = 18.dp,
                        onClick = { openFolder = folder },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.Folder, null, tint = AuraColors.Gold, modifier = Modifier.size(28.dp))
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(folder.folderName, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    "${folder.tracks.size} tracks • ${folder.folderPath}",
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (hiResCount > 0) {
                                SpecBadge("$hiResCount HI-RES")
                            }
                        }
                    }
                }
            }
        }
    }
}

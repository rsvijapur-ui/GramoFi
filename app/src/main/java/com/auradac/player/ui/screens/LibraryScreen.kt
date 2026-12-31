package com.auradac.player.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.auradac.player.data.ScanProgress
import com.auradac.player.data.db.TrackEntity
import com.auradac.player.ui.AlbumGroup
import com.auradac.player.ui.ArtistGroup
import com.auradac.player.ui.SortOrder
import com.auradac.player.ui.components.AlbumArtwork
import com.auradac.player.ui.components.SpecBadge
import com.auradac.player.ui.components.TrackRow
import com.auradac.player.ui.components.formatDateGroupHeader
import com.auradac.player.ui.theme.AuraColors
import com.auradac.player.ui.theme.bouncyPress
import com.auradac.player.ui.theme.liquidTouch

@Composable
fun LibraryScreen(
    tracks: List<TrackEntity>,
    albums: List<AlbumGroup>,
    artists: List<ArtistGroup>,
    currentTrackId: Long?,
    searchQuery: String,
    sortOrder: SortOrder,
    hiResOnly: Boolean,
    scanProgress: ScanProgress,
    dacConnected: Boolean = false,
    onOpenDac: () -> Unit = {},
    onSearchChange: (String) -> Unit,
    onSortChange: (SortOrder) -> Unit,
    onToggleHiResOnly: () -> Unit,
    onScan: () -> Unit,
    onGenerateSamples: () -> Unit,
    onPlayTracks: (List<TrackEntity>, Int) -> Unit,
    onToggleFavorite: (TrackEntity) -> Unit,
    onPlayNext: (TrackEntity) -> Unit,
    onAddToQueue: (TrackEntity) -> Unit,
    onAddToPlaylist: (TrackEntity) -> Unit,
    onInspectTags: (TrackEntity) -> Unit,
    onDeleteTrack: (TrackEntity) -> Unit = {}
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var sortMenuOpen by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize()) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "GRAMOFI",
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontFamily = androidx.compose.ui.text.font.FontFamily.Serif,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 2.6.sp,
                            fontSize = 21.sp,
                            color = androidx.compose.ui.graphics.Color(0xFFF5EDE0)
                        )
                    )
                    SpecBadge(
                        text = "HI-FI",
                        accent = androidx.compose.ui.graphics.Color(0xFFF0C674),
                        background = androidx.compose.ui.graphics.Color(0xFF3A2B15)
                    )
                    if (dacConnected) {
                        SpecBadge(
                            text = "USB DAC",
                            accent = AuraColors.Emerald,
                            background = AuraColors.EmeraldDim,
                            modifier = Modifier.liquidTouch(pressedScale = 0.90f, onClick = onOpenDac)
                        )
                    }
                }
                Text(
                    "${tracks.size} track${if (tracks.size == 1) "" else "s"} • Offline • ByRaghu Sound",
                    style = MaterialTheme.typography.bodySmall
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                val genSrc = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
                IconButton(
                    onClick = onGenerateSamples,
                    interactionSource = genSrc,
                    modifier = Modifier.bouncyPress(genSrc, 0.82f)
                ) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = "Generate Test Tracks", tint = AuraColors.Gold)
                }
                Box {
                    val sortSrc = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
                    IconButton(
                        onClick = { sortMenuOpen = true },
                        interactionSource = sortSrc,
                        modifier = Modifier.bouncyPress(sortSrc, 0.82f)
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Sort, contentDescription = "Sort", tint = AuraColors.TextSecondary)
                    }
                    DropdownMenu(
                        expanded = sortMenuOpen,
                        onDismissRequest = { sortMenuOpen = false },
                        containerColor = AuraColors.SurfaceElevated
                    ) {
                        SortOrder.entries.forEach { order ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        order.label,
                                        color = if (order == sortOrder) AuraColors.Gold else AuraColors.TextPrimary
                                    )
                                },
                                onClick = {
                                    onSortChange(order)
                                    sortMenuOpen = false
                                }
                            )
                        }
                    }
                }
                val scanSrc = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
                IconButton(
                    onClick = onScan,
                    interactionSource = scanSrc,
                    modifier = Modifier.bouncyPress(scanSrc, 0.82f)
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Scan Library", tint = AuraColors.Cyan)
                }
            }
        }

        if (scanProgress.isScanning) {
            LinearProgressIndicator(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).height(2.dp),
                color = AuraColors.Cyan,
                trackColor = AuraColors.SurfaceHighlight
            )
            Text(
                "Scanning (${scanProgress.scannedCount}): ${scanProgress.currentFile}",
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
            )
        }

        // Clean full-width frosted glass Search capsule
        OutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchChange,
            placeholder = { Text("Search tracks, artists, FLAC, DSD…", fontSize = 13.sp, color = AuraColors.TextMuted) },
            leadingIcon = { Icon(Icons.Rounded.Search, null, tint = AuraColors.TextSecondary, modifier = Modifier.size(18.dp)) },
            trailingIcon = if (searchQuery.isNotEmpty()) {
                {
                    IconButton(onClick = { onSearchChange("") }) {
                        Icon(Icons.Rounded.Close, null, modifier = Modifier.size(16.dp))
                    }
                }
            } else null,
            singleLine = true,
            shape = RoundedCornerShape(50),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = AuraColors.Gold.copy(alpha = 0.75f),
                unfocusedBorderColor = androidx.compose.ui.graphics.Color.White.copy(alpha = 0.16f),
                focusedContainerColor = androidx.compose.ui.graphics.Color.White.copy(alpha = 0.10f),
                unfocusedContainerColor = androidx.compose.ui.graphics.Color.White.copy(alpha = 0.06f)
            ),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)
        )

        // Quick Categorize & Date Sort Chip Bar (Default: New → Old)
        androidx.compose.foundation.lazy.LazyRow(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                val isNew = sortOrder == SortOrder.NEWEST_FIRST
                FilterChip(
                    selected = isNew,
                    onClick = { onSortChange(SortOrder.NEWEST_FIRST) },
                    shape = RoundedCornerShape(50),
                    leadingIcon = {
                        Icon(
                            if (isNew) Icons.Rounded.Check else Icons.Rounded.ArrowDownward,
                            null,
                            modifier = Modifier.size(14.dp)
                        )
                    },
                    label = { Text("New → Old", fontSize = 11.sp, fontWeight = if (isNew) FontWeight.Bold else FontWeight.SemiBold) },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = androidx.compose.ui.graphics.Color.White.copy(alpha = 0.05f),
                        selectedContainerColor = AuraColors.CyanDim,
                        selectedLabelColor = AuraColors.Cyan,
                        selectedLeadingIconColor = AuraColors.Cyan
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = isNew,
                        selectedBorderColor = AuraColors.Cyan.copy(alpha = 0.7f),
                        borderColor = androidx.compose.ui.graphics.Color.White.copy(alpha = 0.14f)
                    )
                )
            }
            item {
                val isOld = sortOrder == SortOrder.OLDEST_FIRST
                FilterChip(
                    selected = isOld,
                    onClick = { onSortChange(SortOrder.OLDEST_FIRST) },
                    shape = RoundedCornerShape(50),
                    leadingIcon = {
                        Icon(
                            if (isOld) Icons.Rounded.Check else Icons.Rounded.ArrowUpward,
                            null,
                            modifier = Modifier.size(14.dp)
                        )
                    },
                    label = { Text("Old → New", fontSize = 11.sp, fontWeight = if (isOld) FontWeight.Bold else FontWeight.Normal) },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = androidx.compose.ui.graphics.Color.White.copy(alpha = 0.05f),
                        selectedContainerColor = AuraColors.CyanDim,
                        selectedLabelColor = AuraColors.Cyan,
                        selectedLeadingIconColor = AuraColors.Cyan
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = isOld,
                        selectedBorderColor = AuraColors.Cyan.copy(alpha = 0.7f),
                        borderColor = androidx.compose.ui.graphics.Color.White.copy(alpha = 0.14f)
                    )
                )
            }
            item {
                FilterChip(
                    selected = hiResOnly,
                    onClick = onToggleHiResOnly,
                    shape = RoundedCornerShape(50),
                    leadingIcon = if (hiResOnly) {{ Icon(Icons.Rounded.Check, null, modifier = Modifier.size(14.dp)) }} else null,
                    label = { Text("Hi-Res", fontSize = 11.sp, fontWeight = FontWeight.Bold) },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = androidx.compose.ui.graphics.Color.White.copy(alpha = 0.05f),
                        selectedContainerColor = AuraColors.GoldDim,
                        selectedLabelColor = AuraColors.Gold,
                        selectedLeadingIconColor = AuraColors.Gold
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = hiResOnly,
                        selectedBorderColor = AuraColors.Gold.copy(alpha = 0.7f),
                        borderColor = androidx.compose.ui.graphics.Color.White.copy(alpha = 0.14f)
                    )
                )
            }
            item {
                val isTitle = sortOrder == SortOrder.TITLE
                FilterChip(
                    selected = isTitle,
                    onClick = { onSortChange(SortOrder.TITLE) },
                    shape = RoundedCornerShape(50),
                    leadingIcon = if (isTitle) {{ Icon(Icons.Rounded.Check, null, modifier = Modifier.size(14.dp)) }} else null,
                    label = { Text("A → Z", fontSize = 11.sp) },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = androidx.compose.ui.graphics.Color.White.copy(alpha = 0.05f),
                        selectedContainerColor = AuraColors.GoldDim,
                        selectedLabelColor = AuraColors.Gold,
                        selectedLeadingIconColor = AuraColors.Gold
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = isTitle,
                        selectedBorderColor = AuraColors.Gold.copy(alpha = 0.7f),
                        borderColor = androidx.compose.ui.graphics.Color.White.copy(alpha = 0.14f)
                    )
                )
            }
            item {
                val isRate = sortOrder == SortOrder.SAMPLE_RATE
                FilterChip(
                    selected = isRate,
                    onClick = { onSortChange(SortOrder.SAMPLE_RATE) },
                    shape = RoundedCornerShape(50),
                    leadingIcon = if (isRate) {{ Icon(Icons.Rounded.Check, null, modifier = Modifier.size(14.dp)) }} else null,
                    label = { Text("Bitrate/kHz", fontSize = 11.sp) },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = androidx.compose.ui.graphics.Color.White.copy(alpha = 0.05f),
                        selectedContainerColor = AuraColors.GoldDim,
                        selectedLabelColor = AuraColors.Gold,
                        selectedLeadingIconColor = AuraColors.Gold
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = isRate,
                        selectedBorderColor = AuraColors.Gold.copy(alpha = 0.7f),
                        borderColor = androidx.compose.ui.graphics.Color.White.copy(alpha = 0.14f)
                    )
                )
            }
        }

        // Apple Music-style segmented frosted glass pill tabs
        com.auradac.player.ui.components.GlassSegmentedTabs(
            tabs = listOf("Tracks", "Albums", "Artists"),
            selectedIndex = selectedTab,
            onSelect = { selectedTab = it },
            accentColor = AuraColors.Gold,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
        )

        if (tracks.isEmpty() && !scanProgress.isScanning) {
            Box(
                modifier = Modifier.fillMaxSize().padding(32.dp),
                contentAlignment = Alignment.Center
            ) {
                com.auradac.player.ui.theme.GlassCard(cornerRadius = 24.dp, elevated = true) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text("Your Hi-Res Library is empty", style = MaterialTheme.typography.titleLarge)
                        Text(
                            "Scan device storage, add a folder with FLAC/DSD files, or generate the built-in Hi-Res test pack (24/96 WAV, AIFF & DSD64).",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = onGenerateSamples,
                                shape = RoundedCornerShape(50),
                                colors = ButtonDefaults.buttonColors(containerColor = AuraColors.Gold)
                            ) { Text("Generate Test Pack") }
                            OutlinedButton(onClick = onScan, shape = RoundedCornerShape(50)) {
                                Text("Rescan", color = AuraColors.Cyan)
                            }
                        }
                    }
                }
            }
        } else {
            val dateSortActive = (sortOrder == SortOrder.NEWEST_FIRST || sortOrder == SortOrder.OLDEST_FIRST)
            when (selectedTab) {
                0 -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 168.dp)
                ) {
                    itemsIndexed(tracks, key = { _, t -> t.id }) { idx, track ->
                        if (dateSortActive) {
                            val header = formatDateGroupHeader(track.dateAddedMs)
                            val prevHeader = if (idx > 0) formatDateGroupHeader(tracks[idx - 1].dateAddedMs) else null
                            if (header != prevHeader) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 18.dp, end = 18.dp, top = if (idx == 0) 6.dp else 14.dp, bottom = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = header.uppercase(),
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            color = AuraColors.Cyan.copy(alpha = 0.90f),
                                            letterSpacing = 1.1.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    )
                                    if (idx == 0) {
                                        Text(
                                            text = if (sortOrder == SortOrder.NEWEST_FIRST) "Newest first" else "Oldest first",
                                            style = MaterialTheme.typography.labelSmall.copy(color = AuraColors.TextMuted)
                                        )
                                    }
                                }
                            }
                        }
                        TrackRow(
                            track = track,
                            isCurrent = track.id == currentTrackId,
                            onClick = { onPlayTracks(tracks, idx) },
                            onToggleFavorite = { onToggleFavorite(track) },
                            onPlayNext = { onPlayNext(track) },
                            onAddToQueue = { onAddToQueue(track) },
                            onAddToPlaylist = { onAddToPlaylist(track) },
                            onInspectTags = { onInspectTags(track) },
                            onDeleteTrack = onDeleteTrack,
                            showDate = dateSortActive
                        )
                    }
                }
                1 -> LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 168.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(albums, key = { "${it.name}_${it.artist}" }) { album ->
                        com.auradac.player.ui.theme.GlassCard(
                            cornerRadius = 20.dp,
                            onClick = { onPlayTracks(album.tracks, 0) }
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Box {
                                    AlbumArtwork(
                                        artworkPath = album.artworkPath,
                                        title = album.name,
                                        modifier = Modifier.fillMaxWidth().aspectRatio(1f),
                                        cornerRadius = 14.dp
                                    )
                                    if (album.isHiRes) {
                                        SpecBadge(
                                            text = "HI-RES",
                                            modifier = Modifier.align(Alignment.TopEnd).padding(6.dp)
                                        )
                                    }
                                }
                                Spacer(Modifier.height(8.dp))
                                Text(album.name, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold))
                                Text(
                                    "${album.artist} • ${album.tracks.size} trk",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    }
                }
                2 -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(artists, key = { it.name }) { artist ->
                        com.auradac.player.ui.theme.GlassCard(
                            cornerRadius = 18.dp,
                            onClick = { onPlayTracks(artist.tracks, 0) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                AlbumArtwork(
                                    artworkPath = artist.tracks.firstOrNull { !it.artworkPath.isNullOrBlank() }?.artworkPath,
                                    title = artist.name,
                                    modifier = Modifier.size(46.dp),
                                    cornerRadius = 23.dp
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(artist.name, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold))
                                    Text(
                                        "${artist.tracks.size} track${if (artist.tracks.size == 1) "" else "s"}",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                            }
                        }
                    }
                    item { Spacer(Modifier.height(168.dp)) }
                }
            }
        }
    }
}

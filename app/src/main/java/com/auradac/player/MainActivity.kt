package com.auradac.player

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Usb
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.auradac.player.data.db.TrackEntity
import com.auradac.player.ui.PlayerViewModel
import com.auradac.player.ui.components.AddToPlaylistDialog
import com.auradac.player.ui.components.MiniPlayerBar
import com.auradac.player.ui.components.QueueBottomSheet
import com.auradac.player.ui.components.TagInspectorDialog
import com.auradac.player.ui.screens.DacEqScreen
import com.auradac.player.ui.screens.FoldersScreen
import com.auradac.player.ui.screens.LibraryScreen
import com.auradac.player.ui.screens.NowPlayingScreen
import com.auradac.player.ui.screens.PlaylistsScreen
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.activity.result.IntentSenderRequest
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.TextButton
import android.view.HapticFeedbackConstants
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.auradac.player.ui.theme.AmbientGlassBackdrop
import com.auradac.player.ui.theme.AuraColors
import com.auradac.player.ui.theme.AuraDacTheme
import com.auradac.player.ui.theme.liquidTouch
import com.auradac.player.ui.theme.rememberArtworkPalette

private enum class NavTab(val label: String, val icon: ImageVector) {
    PLAYING("Playing", Icons.Rounded.PlayCircle),
    LIBRARY("Library", Icons.Rounded.LibraryMusic),
    FOLDERS("Folders", Icons.Rounded.Folder),
    PLAYLISTS("Lists", Icons.AutoMirrored.Rounded.QueueMusic),
    DAC_EQ("DAC / EQ", Icons.Rounded.Usb)
}

class MainActivity : ComponentActivity() {
    private val viewModel: PlayerViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        requestHighRefreshRate()
        handleViewIntent(intent)

        setContent {
            AuraDacTheme {
                AuraDacApp(viewModel = viewModel)
            }
        }
    }

    private fun requestHighRefreshRate() {
        runCatching {
            val curDisplay = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                display
            } else {
                @Suppress("DEPRECATION")
                windowManager.defaultDisplay
            } ?: return
            val active = curDisplay.mode
            val bestMode = curDisplay.supportedModes
                .filter { it.physicalWidth == active.physicalWidth && it.physicalHeight == active.physicalHeight }
                .maxByOrNull { it.refreshRate }
            if (bestMode != null && bestMode.refreshRate > active.refreshRate + 1f) {
                val lp = window.attributes
                lp.preferredDisplayModeId = bestMode.modeId
                window.attributes = lp
            }
        }
    }

    override fun onResume() {
        super.onResume()
        requestHighRefreshRate()
        viewModel.refreshBatteryStatus()
        viewModel.refreshDacStatus()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleViewIntent(intent)
    }

    private fun handleViewIntent(intent: Intent?) {
        if (intent?.action == Intent.ACTION_VIEW) {
            intent.data?.let { uri -> viewModel.openExternalUri(uri) }
        }
    }
}

@Composable
private fun AuraDacApp(viewModel: PlayerViewModel) {
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    var currentTab by remember { mutableStateOf(NavTab.LIBRARY) }
    var lastBrowseTab by remember { mutableStateOf(NavTab.LIBRARY) }
    var dacSubTab by remember { mutableIntStateOf(0) }
    var dacSubTabNonce by remember { mutableIntStateOf(0) }
    var showQueueSheet by remember { mutableStateOf(false) }
    var inspectingTrack by remember { mutableStateOf<TrackEntity?>(null) }
    var playlistTargetTrack by remember { mutableStateOf<TrackEntity?>(null) }
    var deleteCandidateTrack by remember { mutableStateOf<TrackEntity?>(null) }
    var pendingSystemDeleteTrack by remember { mutableStateOf<TrackEntity?>(null) }
    val appScope = androidx.compose.runtime.rememberCoroutineScope()

    val deleteSenderLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        val target = pendingSystemDeleteTrack
        pendingSystemDeleteTrack = null
        if (result.resultCode == android.app.Activity.RESULT_OK && target != null) {
            viewModel.finalizeDeletedTrack(target)
        } else if (target != null) {
            appScope.launch {
                snackbarHostState.showSnackbar("Delete cancelled")
            }
        }
    }

    val requestSystemDelete: (TrackEntity) -> Unit = { t ->
        deleteCandidateTrack = t
    }

    // Pressing Back from the Main Player returns smoothly to the Track list / previous playlist!
    BackHandler(enabled = currentTab != NavTab.LIBRARY) {
        currentTab = if (currentTab == NavTab.PLAYING) {
            lastBrowseTab
        } else {
            NavTab.LIBRARY
        }
    }

    val filteredTracks by viewModel.filteredTracks.collectAsState()
    val albums by viewModel.albums.collectAsState()
    val artists by viewModel.artists.collectAsState()
    val folders by viewModel.folders.collectAsState()
    val savedSafFolders by viewModel.savedFolders.collectAsState()
    val favorites by viewModel.favoriteTracks.collectAsState()
    val playlists by viewModel.playlists.collectAsState()
    val queue by viewModel.queue.collectAsState()
    val currentTrack by viewModel.currentTrack.collectAsState()
    val isPlaying by viewModel.isPlaying.collectAsState()
    val positionMs by viewModel.positionMs.collectAsState()
    val signalPath by viewModel.signalPath.collectAsState()
    val meters by viewModel.meters.collectAsState()
    val dacInfo by viewModel.dacInfo.collectAsState()
    val dspSettings by viewModel.dspSettings.collectAsState()
    val customPresets by viewModel.customPresets.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    val sortOrder by viewModel.sortOrder.collectAsState()
    val hiResOnly by viewModel.hiResOnly.collectAsState()
    val scanProgress by viewModel.scanProgress.collectAsState()
    val shuffleEnabled by viewModel.shuffleEnabled.collectAsState()
    val repeatMode by viewModel.repeatMode.collectAsState()
    val sleepTimerMinutes by viewModel.sleepTimerMinutesRemaining.collectAsState()
    val systemVolume by viewModel.systemVolume.collectAsState()
    val batteryUnrestricted by viewModel.batteryUnrestricted.collectAsState()
    val darkSwipeDisclaimerSeen by viewModel.darkSwipeDisclaimerSeen.collectAsState()
    var showDarkSwipeDisclaimer by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        viewModel.scanLibrary(showToast = false)
    }

    val safFolderLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) viewModel.addSafFolder(uri)
    }

    LaunchedEffect(Unit) {
        val perms = buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.READ_MEDIA_AUDIO)
                add(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                add(Manifest.permission.READ_EXTERNAL_STORAGE)
            }
        }
        permissionLauncher.launch(perms.toTypedArray())
    }

    LaunchedEffect(Unit) {
        viewModel.toastMessage.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    val presets = remember(customPresets) { viewModel.allPresets() }
    val artworkPalette = rememberArtworkPalette(currentTrack?.artworkPath, currentTrack?.title)
    val liquidGlassConfig = remember(
        dspSettings.glassClarityPercent,
        dspSettings.liquidRefractionEnabled,
        dspSettings.glassTintTheme,
        dspSettings.displayGlassMode
    ) {
        com.auradac.player.ui.theme.LiquidGlassConfig(
            clarityPercent = dspSettings.glassClarityPercent,
            refractionEnabled = dspSettings.liquidRefractionEnabled,
            tintTheme = dspSettings.glassTintTheme,
            displayMode = dspSettings.displayGlassMode
        )
    }

    androidx.compose.runtime.CompositionLocalProvider(
        com.auradac.player.ui.theme.LocalLiquidGlassConfig provides liquidGlassConfig
    ) {
    Box(modifier = Modifier.fillMaxSize()) {
        // Full-bleed edge-to-edge Apple Music ambient Liquid Glass backdrop
        AmbientGlassBackdrop(
            palette = artworkPalette,
            isPlaying = isPlaying,
            artworkPath = currentTrack?.artworkPath,
            intense = (currentTab == NavTab.PLAYING),
            beatPulse = meters.beatPulse
        )

        Scaffold(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing),
            containerColor = Color.Transparent,
            snackbarHost = {
                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier.padding(bottom = when {
                        currentTab == NavTab.PLAYING -> 16.dp
                        currentTrack != null -> 146.dp
                        else -> 80.dp
                    })
                )
            }
        ) { innerPadding ->
            Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                androidx.compose.animation.AnimatedContent(
                    targetState = currentTab,
                    transitionSpec = {
                        when {
                            targetState == NavTab.PLAYING -> {
                                (androidx.compose.animation.slideInVertically(
                                    animationSpec = androidx.compose.animation.core.spring(
                                        dampingRatio = 0.84f,
                                        stiffness = 300f
                                    )
                                ) { fullH -> (fullH * 0.34f).toInt() } +
                                    androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(230)))
                                    .togetherWith(
                                        androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(180)) +
                                            androidx.compose.animation.scaleOut(
                                                targetScale = 0.965f,
                                                animationSpec = androidx.compose.animation.core.tween(200)
                                            )
                                    )
                            }
                            initialState == NavTab.PLAYING -> {
                                (androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(220)) +
                                    androidx.compose.animation.scaleIn(
                                        initialScale = 0.965f,
                                        animationSpec = androidx.compose.animation.core.spring(dampingRatio = 0.88f, stiffness = 340f)
                                    ))
                                    .togetherWith(
                                        androidx.compose.animation.slideOutVertically(
                                            animationSpec = androidx.compose.animation.core.spring(dampingRatio = 0.88f, stiffness = 320f)
                                        ) { fullH -> (fullH * 0.38f).toInt() } +
                                            androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(190))
                                    )
                            }
                            else -> {
                                val forward = targetState.ordinal >= initialState.ordinal
                                val slideIn = androidx.compose.animation.slideInHorizontally(
                                    animationSpec = androidx.compose.animation.core.spring(
                                        dampingRatio = 0.86f,
                                        stiffness = 320f
                                    )
                                ) { fullW -> if (forward) (fullW * 0.20f).toInt() else -(fullW * 0.20f).toInt() }
                                val slideOut = androidx.compose.animation.slideOutHorizontally(
                                    animationSpec = androidx.compose.animation.core.spring(
                                        dampingRatio = 0.90f,
                                        stiffness = 360f
                                    )
                                ) { fullW -> if (forward) -(fullW * 0.14f).toInt() else (fullW * 0.14f).toInt() }
                                (slideIn +
                                    androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(220)) +
                                    androidx.compose.animation.scaleIn(
                                        initialScale = 0.985f,
                                        animationSpec = androidx.compose.animation.core.spring(dampingRatio = 0.88f, stiffness = 360f)
                                    ))
                                    .togetherWith(
                                        slideOut + androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(170))
                                    )
                            }
                        }
                    },
                    label = "tabFluidTransition"
                ) { tab ->
                when (tab) {
                NavTab.PLAYING -> NowPlayingScreen(
                    track = currentTrack,
                    isPlaying = isPlaying,
                    positionMs = positionMs,
                    signalPath = signalPath,
                    meters = meters,
                    dspSettings = dspSettings,
                    systemVolume = systemVolume,
                    shuffleEnabled = shuffleEnabled,
                    repeatMode = repeatMode,
                    sleepTimerMinutes = sleepTimerMinutes,
                    onBack = { currentTab = lastBrowseTab },
                    onTogglePlayPause = { viewModel.togglePlayPause() },
                    onPrev = { viewModel.skipPrevious() },
                    onNext = { viewModel.skipNext() },
                    onSeek = { viewModel.seekTo(it) },
                    onToggleShuffle = { viewModel.toggleShuffle() },
                    onCycleRepeat = { viewModel.cycleRepeatMode() },
                    onToggleFavorite = { currentTrack?.let { viewModel.toggleFavorite(it) } },
                    onOpenQueue = { showQueueSheet = true },
                    onOpenDac = { dacSubTab = 0; dacSubTabNonce++; currentTab = NavTab.DAC_EQ },
                    onOpenEq = { dacSubTab = 1; dacSubTabNonce++; currentTab = NavTab.DAC_EQ },
                    onInspectTags = { inspectingTrack = currentTrack },
                    onSetSleepTimer = { viewModel.setSleepTimer(it) },
                    onOpenDarkSwipe = {
                        if (darkSwipeDisclaimerSeen) {
                            context.startActivity(Intent(context, ScreenOffGestureActivity::class.java))
                        } else {
                            showDarkSwipeDisclaimer = true
                        }
                    },
                    onSetVolumeMode = { viewModel.setVolumeMode(it) },
                    onSetSystemVolume = { viewModel.setSystemVolume(it) },
                    onStepSystemVolume = { viewModel.stepSystemVolume(it) },
                    onSetSoftwareVolumeDb = { viewModel.setSoftwareVolumeDb(it) },
                    onToggleMute = { viewModel.toggleMute() },
                    onDeleteTrack = { currentTrack?.let(requestSystemDelete) }
                )
                NavTab.LIBRARY -> LibraryScreen(
                    tracks = filteredTracks,
                    albums = albums,
                    artists = artists,
                    currentTrackId = currentTrack?.id,
                    searchQuery = searchQuery,
                    sortOrder = sortOrder,
                    hiResOnly = hiResOnly,
                    scanProgress = scanProgress,
                    dacConnected = dacInfo.connected,
                    onOpenDac = { dacSubTab = 0; dacSubTabNonce++; currentTab = NavTab.DAC_EQ },
                    onSearchChange = { viewModel.setSearchQuery(it) },
                    onSortChange = { viewModel.setSortOrder(it) },
                    onToggleHiResOnly = { viewModel.toggleHiResOnly() },
                    onScan = { viewModel.scanLibrary(showToast = true) },
                    onGenerateSamples = { viewModel.generateHiResTestPack() },
                    onPlayTracks = { list, idx ->
                        lastBrowseTab = NavTab.LIBRARY
                        viewModel.playTracks(list, idx)
                        currentTab = NavTab.PLAYING
                    },
                    onToggleFavorite = { viewModel.toggleFavorite(it) },
                    onPlayNext = { viewModel.playNextInQueue(it) },
                    onAddToQueue = { viewModel.addToQueue(it) },
                    onAddToPlaylist = { playlistTargetTrack = it },
                    onInspectTags = { inspectingTrack = it },
                    onDeleteTrack = requestSystemDelete
                )
                NavTab.FOLDERS -> FoldersScreen(
                    folders = folders,
                    savedSafFolders = savedSafFolders,
                    currentTrackId = currentTrack?.id,
                    onAddSafFolder = { safFolderLauncher.launch(null) },
                    onRemoveSafFolder = { viewModel.removeSafFolder(it) },
                    onPlayTracks = { list, idx ->
                        lastBrowseTab = NavTab.FOLDERS
                        viewModel.playTracks(list, idx)
                        currentTab = NavTab.PLAYING
                    },
                    onAddAllToQueue = { viewModel.addAllToQueue(it) },
                    onToggleFavorite = { viewModel.toggleFavorite(it) },
                    onPlayNext = { viewModel.playNextInQueue(it) },
                    onAddToQueue = { viewModel.addToQueue(it) },
                    onAddToPlaylist = { playlistTargetTrack = it },
                    onInspectTags = { inspectingTrack = it },
                    onDeleteTrack = requestSystemDelete
                )
                NavTab.PLAYLISTS -> PlaylistsScreen(
                    playlists = playlists,
                    favorites = favorites,
                    currentTrackId = currentTrack?.id,
                    observePlaylistTracks = { viewModel.observePlaylistTracks(it) },
                    onCreatePlaylist = { viewModel.createPlaylist(it) },
                    onDeletePlaylist = { viewModel.deletePlaylist(it) },
                    onExportM3u8 = { viewModel.exportPlaylistM3u8(it) },
                    onPlayTracks = { list, idx ->
                        lastBrowseTab = NavTab.PLAYLISTS
                        viewModel.playTracks(list, idx)
                        currentTab = NavTab.PLAYING
                    },
                    onToggleFavorite = { viewModel.toggleFavorite(it) },
                    onPlayNext = { viewModel.playNextInQueue(it) },
                    onAddToQueue = { viewModel.addToQueue(it) },
                    onAddToPlaylist = { playlistTargetTrack = it },
                    onInspectTags = { inspectingTrack = it },
                    onDeleteTrack = requestSystemDelete
                )
                NavTab.DAC_EQ -> DacEqScreen(
                    initialTab = dacSubTab,
                    initialTabNonce = dacSubTabNonce,
                    dacInfo = dacInfo,
                    signalPath = signalPath,
                    meters = meters,
                    dspSettings = dspSettings,
                    presets = presets,
                    batteryUnrestricted = batteryUnrestricted,
                    onRequestUsbPermission = { viewModel.requestUsbDacPermission() },
                    onRefreshDac = { viewModel.refreshDacStatus() },
                    onForceResyncDac = { viewModel.forceResyncDac() },
                    onPlayTestTone = { viewModel.playDacTestTone(it) },
                    onApplyPlanarProfile = { viewModel.applyPlanarIemProfile() },
                    onDisablePlanarProfile = { viewModel.disablePlanarIemProfile() },
                    onToggleFullPowerDac = { viewModel.toggleFullPowerDac(it) },
                    onSetSpatialMode = { viewModel.setSpatialMode(it) },
                    onResetDefaults = { viewModel.resetAudioDefaults() },
                    onRequestBatteryUnrestricted = { viewModel.requestBatteryOptimizationExemption(context) },
                    onResetClipCounter = { viewModel.resetClipCounter() },
                    onSetBitPerfect = { viewModel.setBitPerfectMode(it) },
                    onSetDspEnabled = { viewModel.setDspEnabled(it) },
                    onUpdateDsp = { viewModel.updateDsp(it) },
                    onUpdateBand = { idx, t -> viewModel.updateBand(idx, t) },
                    onApplyPreset = { viewModel.applyPreset(it) },
                    onSaveCustomPreset = { viewModel.saveCustomPreset(it) },
                    onSetReplayGain = { viewModel.setReplayGainMode(it) }
                )
            }
                }
        }
        }

        // Floating Apple Music Liquid Glass bottom dock + MiniPlayer overlay
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .let { m ->
                    if (currentTab != NavTab.PLAYING) {
                        m.background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    Color(0x2803050C),
                                    Color(0x4E03050C),
                                    Color(0x6603050C)
                                )
                            )
                        )
                    } else m
                }
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(top = 18.dp, bottom = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            val track = currentTrack
            androidx.compose.animation.AnimatedVisibility(
                visible = (track != null && currentTab != NavTab.PLAYING),
                enter = androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(220)) +
                    androidx.compose.animation.slideInVertically(
                        animationSpec = androidx.compose.animation.core.spring(dampingRatio = 0.78f, stiffness = 360f)
                    ) { it / 2 },
                exit = androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(160)) +
                    androidx.compose.animation.slideOutVertically { it / 2 }
            ) {
                if (track != null) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        MiniPlayerBar(
                            track = track,
                            isPlaying = isPlaying,
                            positionMs = positionMs,
                            isBitPerfect = signalPath.isBitPerfectActive,
                            onOpenNowPlaying = { currentTab = NavTab.PLAYING },
                            onTogglePlayPause = { viewModel.togglePlayPause() },
                            onPrev = { viewModel.skipPrevious() },
                            onNext = { viewModel.skipNext() }
                        )
                        Spacer(Modifier.height(4.dp))
                    }
                }
            }
            androidx.compose.animation.AnimatedVisibility(
                visible = (currentTab != NavTab.PLAYING),
                enter = androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(200)) +
                    androidx.compose.animation.slideInVertically(
                        animationSpec = androidx.compose.animation.core.spring(dampingRatio = 0.72f, stiffness = 360f)
                    ) { it },
                exit = androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(160)) +
                    androidx.compose.animation.slideOutVertically { it }
            ) {
                GlassNavigationBar(
                    currentTab = currentTab,
                    dacConnected = dacInfo.connected,
                    onSelect = { tab ->
                        if (tab != NavTab.PLAYING) lastBrowseTab = tab
                        currentTab = tab
                    }
                )
            }
        }
    }
    }

    if (showQueueSheet) {
        QueueBottomSheet(
            queue = queue,
            currentTrackId = currentTrack?.id,
            onPlayIndex = { viewModel.playQueueItem(it) },
            onMoveItem = { from, to -> viewModel.moveQueueItem(from, to) },
            onRemoveIndex = { viewModel.removeFromQueue(it) },
            onClearQueue = { viewModel.clearQueue(); showQueueSheet = false },
            onDismiss = { showQueueSheet = false }
        )
    }

    inspectingTrack?.let { t ->
        TagInspectorDialog(track = t, onDismiss = { inspectingTrack = null })
    }

    playlistTargetTrack?.let { target ->
        AddToPlaylistDialog(
            playlists = playlists,
            onSelect = { plId -> viewModel.addTrackToPlaylist(plId, target) },
            onCreateNew = { name -> viewModel.createPlaylistAndAddTrack(name, target) },
            onDismiss = { playlistTargetTrack = null }
        )
    }

    deleteCandidateTrack?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteCandidateTrack = null },
            containerColor = AuraColors.SurfaceElevated,
            icon = {
                Icon(
                    imageVector = Icons.Rounded.DeleteForever,
                    contentDescription = null,
                    tint = AuraColors.Rose,
                    modifier = Modifier.size(28.dp)
                )
            },
            title = { Text("Delete from Device?") },
            text = {
                Text(
                    "\"${target.title}\" will be permanently deleted from your phone storage and removed from GramoFi library & playlists.",
                    color = AuraColors.TextSecondary,
                    fontSize = 13.5.sp
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val toDelete = target
                        deleteCandidateTrack = null
                        appScope.launch {
                            val res = viewModel.deleteTrackFromSystem(toDelete)
                            res.onSuccess { sender ->
                                if (sender != null) {
                                    pendingSystemDeleteTrack = toDelete
                                    deleteSenderLauncher.launch(IntentSenderRequest.Builder(sender).build())
                                }
                            }.onFailure { err ->
                                snackbarHostState.showSnackbar("Delete failed: ${err.message ?: "permission denied"}")
                            }
                        }
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = AuraColors.Rose)
                ) {
                    Text("Delete Permanently", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteCandidateTrack = null }) {
                    Text("Cancel", color = AuraColors.TextSecondary)
                }
            }
        )
    }

    if (showDarkSwipeDisclaimer) {
        AlertDialog(
            onDismissRequest = { showDarkSwipeDisclaimer = false },
            containerColor = AuraColors.SurfaceElevated,
            shape = RoundedCornerShape(26.dp),
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Bedtime,
                        contentDescription = null,
                        tint = AuraColors.Gold,
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        "How Dark Swipe Mode Works",
                        color = AuraColors.Gold,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleMedium
                    )
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Dark Swipe turns your screen pure OLED black to save battery and prevent night glare while listening.",
                        style = MaterialTheme.typography.bodySmall,
                        color = AuraColors.TextSecondary
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("• Swipe Left / Right  →  Next / Previous Song", style = MaterialTheme.typography.bodySmall, color = Color.White, fontWeight = FontWeight.Medium)
                        Text("• Double-Tap Screen  →  Play / Pause", style = MaterialTheme.typography.bodySmall, color = Color.White, fontWeight = FontWeight.Medium)
                        Text("• Swipe Down / Exit  →  Return to Player", style = MaterialTheme.typography.bodySmall, color = Color.White, fontWeight = FontWeight.Medium)
                    }
                    Text(
                        "This guide is shown only once for first-time users and will not appear again.",
                        style = MaterialTheme.typography.labelSmall,
                        color = AuraColors.Cyan
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDarkSwipeDisclaimer = false
                        viewModel.markDarkSwipeDisclaimerSeen()
                        context.startActivity(Intent(context, ScreenOffGestureActivity::class.java))
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = AuraColors.Gold)
                ) {
                    Text("Got it • Enable", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDarkSwipeDisclaimer = false }) {
                    Text("Cancel", color = AuraColors.TextSecondary)
                }
            }
        )
    }
}

@Composable
private fun GlassNavigationBar(
    currentTab: NavTab,
    dacConnected: Boolean,
    onSelect: (NavTab) -> Unit
) {
    val entries = NavTab.entries
    val selectedIdx = entries.indexOf(currentTab).coerceAtLeast(0)
    val activeAccent = if (currentTab == NavTab.DAC_EQ && dacConnected) AuraColors.Emerald else AuraColors.Gold
    val causticTint = if (currentTab == NavTab.DAC_EQ && dacConnected) Color(0xFF42F5B3) else Color(0xFF4CE8FF)
    val view = LocalView.current
    val density = LocalDensity.current
    val latestOnSelect by androidx.compose.runtime.rememberUpdatedState(onSelect)
    val latestSelectedIdx by androidx.compose.runtime.rememberUpdatedState(selectedIdx)

    var isDragging by remember { mutableStateOf(false) }
    var dragDropletPx by remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
    var tapBounceIdx by remember { mutableIntStateOf(-1) }

    LaunchedEffect(tapBounceIdx) {
        if (tapBounceIdx >= 0) {
            delay(180)
            tapBounceIdx = -1
        }
    }

    val dockScale by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (isDragging) 1.024f else 1f,
        animationSpec = androidx.compose.animation.core.spring(dampingRatio = 0.44f, stiffness = 460f),
        label = "dockScale"
    )

    val glass = com.auradac.player.ui.theme.LocalLiquidGlassConfig.current
    // Crystal-clear optical capsule fill so vibrant blurred album art refracts right through
    val capsuleFillAlpha = when {
        glass.isAmoled -> (0.28f + (glass.clarityPercent - 10) * 0.0028f).coerceIn(0.28f, 0.52f)
        else -> (0.14f + (glass.clarityPercent - 10) * 0.0028f).coerceIn(0.14f, 0.40f)
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp)
            .height(70.dp)
            .graphicsLayer {
                scaleX = dockScale
                scaleY = dockScale
            },
        shape = RoundedCornerShape(50),
        color = Color(0xFF101622).copy(alpha = capsuleFillAlpha + if (isDragging) 0.05f else 0f),
        border = BorderStroke(
            width = if (isDragging) 1.65.dp else 1.4.dp,
            brush = Brush.verticalGradient(
                listOf(
                    Color.White.copy(alpha = 0.92f),
                    Color(0xFFD9EEFF).copy(alpha = 0.42f),
                    Color.White.copy(alpha = 0.22f),
                    Color(0xFFB5ECFF).copy(alpha = 0.72f)
                )
            )
        ),
        shadowElevation = if (isDragging) 28.dp else 20.dp
    ) {
        androidx.compose.foundation.layout.BoxWithConstraints(
            modifier = Modifier.fillMaxSize()
        ) {
            // Optical bevelled capsule glass reflections + curved left/right refraction arcs
            androidx.compose.foundation.Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                if (w <= 8f || h <= 8f) return@Canvas
                val r = h / 2f

                // Wide glossy upper meniscus reflection band
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.34f * glass.sheenScale),
                            Color.White.copy(alpha = 0.11f * glass.sheenScale),
                            Color.Transparent
                        ),
                        startY = 0f,
                        endY = h * 0.50f
                    ),
                    topLeft = androidx.compose.ui.geometry.Offset(2.dp.toPx(), 1.5.dp.toPx()),
                    size = androidx.compose.ui.geometry.Size(w - 4.dp.toPx(), h * 0.48f),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(r, r)
                )

                // Soft lower internal optical bounce glow
                drawLine(
                    brush = Brush.horizontalGradient(
                        listOf(
                            Color.Transparent,
                            Color(0xFFC2F0FF).copy(alpha = 0.34f * glass.sheenScale),
                            Color.White.copy(alpha = 0.48f * glass.sheenScale),
                            Color(0xFFC2F0FF).copy(alpha = 0.34f * glass.sheenScale),
                            Color.Transparent
                        )
                    ),
                    start = androidx.compose.ui.geometry.Offset(r * 0.7f, h - 2.2.dp.toPx()),
                    end = androidx.compose.ui.geometry.Offset(w - r * 0.7f, h - 2.2.dp.toPx()),
                    strokeWidth = 2.0.dp.toPx()
                )

                // Secondary inner left rounded cap glass thickness arc
                drawArc(
                    brush = Brush.verticalGradient(
                        listOf(Color.White.copy(alpha = 0.55f), Color(0xFF7BE3FF).copy(alpha = 0.25f), Color.White.copy(alpha = 0.40f))
                    ),
                    startAngle = 115f,
                    sweepAngle = 130f,
                    useCenter = false,
                    topLeft = androidx.compose.ui.geometry.Offset(3.5.dp.toPx(), 3.5.dp.toPx()),
                    size = androidx.compose.ui.geometry.Size(h - 7.dp.toPx(), h - 7.dp.toPx()),
                    style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.6.dp.toPx())
                )
                // Secondary inner right rounded cap glass thickness arc
                drawArc(
                    brush = Brush.verticalGradient(
                        listOf(Color.White.copy(alpha = 0.55f), Color(0xFF7BE3FF).copy(alpha = 0.25f), Color.White.copy(alpha = 0.40f))
                    ),
                    startAngle = -65f,
                    sweepAngle = 130f,
                    useCenter = false,
                    topLeft = androidx.compose.ui.geometry.Offset(w - h + 3.5.dp.toPx(), 3.5.dp.toPx()),
                    size = androidx.compose.ui.geometry.Size(h - 7.dp.toPx(), h - 7.dp.toPx()),
                    style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.6.dp.toPx())
                )
            }

            val totalBarWidth = maxWidth
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 4.dp, vertical = 4.dp)
            ) {
                val innerW = totalBarWidth - 8.dp
                val itemWidth = innerW / entries.size
                val itemWidthPx = with(density) { itemWidth.toPx() }
                val maxDropletPx = (itemWidthPx * (entries.size - 1)).coerceAtLeast(1f)

                val settledDropletX by androidx.compose.animation.core.animateDpAsState(
                    targetValue = itemWidth * selectedIdx,
                    animationSpec = androidx.compose.animation.core.spring(dampingRatio = 0.48f, stiffness = 430f),
                    label = "dockDroplet"
                )
                val liveDropletX = if (isDragging) {
                    with(density) { dragDropletPx.coerceIn(0f, maxDropletPx).toDp() }
                } else {
                    settledDropletX
                }

                // BOTH Tap AND Fluid Water-Droplet Swipe
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(itemWidthPx) {
                            detectTapGestures(
                                onTap = { offset ->
                                    val idx = (offset.x / itemWidthPx).toInt().coerceIn(0, entries.lastIndex)
                                    tapBounceIdx = idx
                                    runCatching { view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK) }
                                    latestOnSelect(entries[idx])
                                }
                            )
                        }
                        .pointerInput(itemWidthPx) {
                            detectHorizontalDragGestures(
                                onDragStart = { startOffset ->
                                    isDragging = true
                                    val targetStart = (startOffset.x - itemWidthPx / 2f).coerceIn(0f, maxDropletPx)
                                    dragDropletPx = (itemWidthPx * latestSelectedIdx) * 0.25f + targetStart * 0.75f
                                    runCatching { view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK) }
                                },
                                onHorizontalDrag = { change, dragAmount ->
                                    change.consume()
                                    dragDropletPx = (dragDropletPx + dragAmount).coerceIn(0f, maxDropletPx)
                                    val hoverIdx = ((dragDropletPx + itemWidthPx * 0.5f) / itemWidthPx)
                                        .toInt()
                                        .coerceIn(0, entries.lastIndex)
                                    if (hoverIdx != latestSelectedIdx) {
                                        tapBounceIdx = hoverIdx
                                        runCatching { view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK) }
                                        latestOnSelect(entries[hoverIdx])
                                    }
                                },
                                onDragEnd = {
                                    val finalIdx = ((dragDropletPx + itemWidthPx * 0.5f) / itemWidthPx)
                                        .toInt()
                                        .coerceIn(0, entries.lastIndex)
                                    if (finalIdx != latestSelectedIdx) {
                                        latestOnSelect(entries[finalIdx])
                                    }
                                    isDragging = false
                                },
                                onDragCancel = {
                                    isDragging = false
                                }
                            )
                        }
                ) {
                    // 3D Crystal Water-Droplet Lens Bubble (matches reference aqua-refracted optical bubble!)
                    val dropletScaleX by androidx.compose.animation.core.animateFloatAsState(
                        targetValue = if (isDragging) 1.14f else if (tapBounceIdx >= 0) 0.91f else 1.03f,
                        animationSpec = androidx.compose.animation.core.spring(dampingRatio = 0.36f, stiffness = 500f),
                        label = "dropletScaleX"
                    )
                    val dropletScaleY by androidx.compose.animation.core.animateFloatAsState(
                        targetValue = if (isDragging) 1.08f else if (tapBounceIdx >= 0) 0.92f else 1.0f,
                        animationSpec = androidx.compose.animation.core.spring(dampingRatio = 0.36f, stiffness = 500f),
                        label = "dropletScaleY"
                    )
                    Box(
                        modifier = Modifier
                            .size(width = itemWidth, height = 62.dp)
                            .graphicsLayer {
                                translationX = with(density) { liveDropletX.toPx() }
                                scaleX = dropletScaleX
                                scaleY = dropletScaleY
                            }
                            .clip(RoundedCornerShape(50))
                    ) {
                        androidx.compose.foundation.Canvas(modifier = Modifier.fillMaxSize()) {
                            val bw = size.width
                            val bh = size.height
                            if (bw <= 8f || bh <= 8f) return@Canvas
                            val cr = androidx.compose.ui.geometry.CornerRadius(bh / 2f, bh / 2f)

                            // Clear lens center with faint aqua caustic depth rim
                            drawRoundRect(
                                brush = Brush.radialGradient(
                                    colors = listOf(
                                        Color.White.copy(alpha = 0.14f),
                                        causticTint.copy(alpha = 0.08f),
                                        causticTint.copy(alpha = 0.28f)
                                    ),
                                    center = androidx.compose.ui.geometry.Offset(bw * 0.5f, bh * 0.44f),
                                    radius = bw * 0.68f
                                ),
                                cornerRadius = cr
                            )

                            // Upper bright glass dome meniscus reflection
                            drawRoundRect(
                                brush = Brush.verticalGradient(
                                    colors = listOf(
                                        Color.White.copy(alpha = 0.58f),
                                        Color.White.copy(alpha = 0.16f),
                                        Color.Transparent
                                    ),
                                    startY = 0f,
                                    endY = bh * 0.46f
                                ),
                                topLeft = androidx.compose.ui.geometry.Offset(bw * 0.10f, 1.5.dp.toPx()),
                                size = androidx.compose.ui.geometry.Size(bw * 0.80f, bh * 0.40f),
                                cornerRadius = androidx.compose.ui.geometry.CornerRadius(bh * 0.24f, bh * 0.24f)
                            )

                            // Inner luminous cyan/emerald optical caustic refraction ring
                            drawRoundRect(
                                brush = Brush.linearGradient(
                                    listOf(
                                        Color.White.copy(alpha = 0.88f),
                                        causticTint.copy(alpha = 0.62f),
                                        Color(0xFF0A3A48).copy(alpha = 0.38f),
                                        causticTint.copy(alpha = 0.72f),
                                        Color.White.copy(alpha = 0.78f)
                                    )
                                ),
                                topLeft = androidx.compose.ui.geometry.Offset(2.5.dp.toPx(), 2.5.dp.toPx()),
                                size = androidx.compose.ui.geometry.Size(bw - 5.dp.toPx(), bh - 5.dp.toPx()),
                                cornerRadius = androidx.compose.ui.geometry.CornerRadius((bh - 5.dp.toPx()) / 2f),
                                style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2.6.dp.toPx())
                            )

                            // Outer crisp razor-thin crystal rim
                            drawRoundRect(
                                brush = Brush.verticalGradient(
                                    listOf(
                                        Color.White.copy(alpha = 0.96f),
                                        Color.White.copy(alpha = 0.30f),
                                        Color.White.copy(alpha = 0.82f)
                                    )
                                ),
                                topLeft = androidx.compose.ui.geometry.Offset(0.8.dp.toPx(), 0.8.dp.toPx()),
                                size = androidx.compose.ui.geometry.Size(bw - 1.6.dp.toPx(), bh - 1.6.dp.toPx()),
                                cornerRadius = androidx.compose.ui.geometry.CornerRadius((bh - 1.6.dp.toPx()) / 2f),
                                style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.25.dp.toPx())
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxSize(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val labelShadow = androidx.compose.ui.graphics.Shadow(
                            color = Color(0xCC000000),
                            offset = androidx.compose.ui.geometry.Offset(0f, 1.5f),
                            blurRadius = 6f
                        )
                        entries.forEachIndexed { idx, tab ->
                            val selected = currentTab == tab
                            val itemAccent = if (tab == NavTab.DAC_EQ && dacConnected) AuraColors.Emerald else activeAccent
                            val iconBounce by androidx.compose.animation.core.animateFloatAsState(
                                targetValue = if (tapBounceIdx == idx) 0.80f else if (selected) 1.12f else 1f,
                                animationSpec = androidx.compose.animation.core.spring(dampingRatio = 0.38f, stiffness = 520f),
                                label = "dockIconBounce_$idx"
                            )
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(62.dp)
                                    .clip(RoundedCornerShape(50)),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center,
                                    modifier = Modifier.graphicsLayer {
                                        scaleX = iconBounce
                                        scaleY = iconBounce
                                    }
                                ) {
                                    Box {
                                        // Subtle dark halo behind icon so white stays crisp over bright album art
                                        Icon(
                                            imageVector = tab.icon,
                                            contentDescription = null,
                                            tint = Color(0x99000000),
                                            modifier = Modifier
                                                .size(22.dp)
                                                .graphicsLayer { translationY = 1.4.dp.toPx() }
                                        )
                                        Icon(
                                            imageVector = tab.icon,
                                            contentDescription = tab.label,
                                            tint = if (selected) itemAccent else Color.White.copy(alpha = 0.94f),
                                            modifier = Modifier.size(22.dp)
                                        )
                                        if (tab == NavTab.DAC_EQ && dacConnected) {
                                            Box(
                                                modifier = Modifier
                                                    .size(6.5.dp)
                                                    .align(Alignment.TopEnd)
                                                    .clip(CircleShape)
                                                    .background(AuraColors.Emerald)
                                            )
                                        }
                                    }
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = tab.label,
                                        style = androidx.compose.ui.text.TextStyle(
                                            fontSize = 9.5.sp,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                                            color = if (selected) itemAccent else Color.White.copy(alpha = 0.92f),
                                            shadow = labelShadow
                                        ),
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun Modifier.graphicsLayerOffset(x: androidx.compose.ui.unit.Dp): Modifier =
    this.then(Modifier.graphicsLayer { translationX = x.toPx() })



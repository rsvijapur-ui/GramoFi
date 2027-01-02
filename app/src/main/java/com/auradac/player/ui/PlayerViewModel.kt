package com.auradac.player.ui

import android.app.Application
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.database.ContentObserver
import android.net.Uri
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.provider.Settings
import androidx.documentfile.provider.DocumentFile
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.auradac.player.AuraDacApplication
import com.auradac.player.audio.PlaybackService
import com.auradac.player.audio.dac.UsbDacInfo
import com.auradac.player.audio.dsp.EqPresets
import com.auradac.player.audio.model.DspSettings
import com.auradac.player.audio.model.EqPreset
import com.auradac.player.audio.model.MeterLevels
import com.auradac.player.audio.model.ParametricBand
import com.auradac.player.audio.model.ReplayGainMode
import com.auradac.player.audio.model.SignalPathInfo
import com.auradac.player.audio.model.VolumeControlMode
import com.auradac.player.data.HiResSampleGenerator
import com.auradac.player.data.SavedPlaybackState
import com.auradac.player.data.ScanProgress
import com.auradac.player.data.db.PlaylistEntity
import com.auradac.player.data.db.SavedFolderEntity
import com.auradac.player.data.db.TrackEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

enum class SortOrder(val label: String) {
    NEWEST_FIRST("Date (New → Old)"),
    OLDEST_FIRST("Date (Old → New)"),
    TITLE("Title"),
    ARTIST("Artist"),
    ALBUM("Album"),
    SAMPLE_RATE("Sample Rate"),
    FORMAT("Format"),
    DURATION("Duration")
}

enum class RepeatMode(val label: String) {
    OFF("Off"),
    ALL("All"),
    ONE("One")
}

data class AlbumGroup(
    val name: String,
    val artist: String,
    val year: Int,
    val artworkPath: String?,
    val tracks: List<TrackEntity>
) {
    val isHiRes: Boolean get() = tracks.any { it.isHiRes }
}

data class ArtistGroup(
    val name: String,
    val tracks: List<TrackEntity>
)

data class FolderGroup(
    val folderPath: String,
    val folderName: String,
    val tracks: List<TrackEntity>
)

class PlayerViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as AuraDacApplication
    private val db = app.database
    private val settingsRepo = app.settingsRepository
    private val scanner = app.libraryScanner
    val dacManager = app.usbDacManager
    private val engine = app.audioEngine

    private val _toastMessage = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val toastMessage = _toastMessage.asSharedFlow()

    private val _scanProgress = MutableStateFlow(ScanProgress())
    val scanProgress: StateFlow<ScanProgress> = _scanProgress.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _sortOrder = MutableStateFlow(SortOrder.NEWEST_FIRST)
    val sortOrder: StateFlow<SortOrder> = _sortOrder.asStateFlow()

    private val _hiResOnly = MutableStateFlow(false)
    val hiResOnly: StateFlow<Boolean> = _hiResOnly.asStateFlow()

    private val _queue = MutableStateFlow<List<TrackEntity>>(emptyList())
    val queue: StateFlow<List<TrackEntity>> = _queue.asStateFlow()

    private val _currentTrack = MutableStateFlow<TrackEntity?>(null)
    val currentTrack: StateFlow<TrackEntity?> = _currentTrack.asStateFlow()

    private val _shuffleEnabled = MutableStateFlow(false)
    val shuffleEnabled: StateFlow<Boolean> = _shuffleEnabled.asStateFlow()

    private val _repeatMode = MutableStateFlow(RepeatMode.OFF)
    val repeatMode: StateFlow<RepeatMode> = _repeatMode.asStateFlow()

    private val _sleepTimerMinutesRemaining = MutableStateFlow<Int?>(null)
    val sleepTimerMinutesRemaining: StateFlow<Int?> = _sleepTimerMinutesRemaining.asStateFlow()

    private val _dspSettings = MutableStateFlow(DspSettings())
    val dspSettings: StateFlow<DspSettings> = _dspSettings.asStateFlow()

    private val _customPresets = MutableStateFlow<List<EqPreset>>(emptyList())
    val customPresets: StateFlow<List<EqPreset>> = _customPresets.asStateFlow()

    private val _systemVolume = MutableStateFlow(dacManager.getSystemVolumeFraction())
    val systemVolume: StateFlow<Float> = _systemVolume.asStateFlow()

    private val _batteryUnrestricted = MutableStateFlow(checkBatteryUnrestricted())
    val batteryUnrestricted: StateFlow<Boolean> = _batteryUnrestricted.asStateFlow()

    val darkSwipeDisclaimerSeen: StateFlow<Boolean> = settingsRepo.darkSwipeDisclaimerSeenFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    fun markDarkSwipeDisclaimerSeen() {
        viewModelScope.launch {
            settingsRepo.markDarkSwipeDisclaimerSeen()
        }
    }

    val allTracks: StateFlow<List<TrackEntity>> = db.trackDao().observeAllTracks()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val favoriteTracks: StateFlow<List<TrackEntity>> = db.trackDao().observeFavorites()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val playlists: StateFlow<List<PlaylistEntity>> = db.playlistDao().observePlaylists()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val savedFolders: StateFlow<List<SavedFolderEntity>> = db.savedFolderDao().observeFolders()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val filteredTracks: StateFlow<List<TrackEntity>> = combine(
        allTracks, searchQuery, sortOrder, hiResOnly
    ) { tracks, query, sort, hiRes ->
        val q = query.trim().lowercase()
        val filtered = tracks.filter { t ->
            (!hiRes || t.isHiRes) && (
                q.isEmpty() ||
                    t.title.lowercase().contains(q) ||
                    t.artist.lowercase().contains(q) ||
                    t.album.lowercase().contains(q) ||
                    t.format.lowercase().contains(q)
                )
        }
        when (sort) {
            SortOrder.NEWEST_FIRST -> filtered.sortedWith(compareByDescending<TrackEntity> { it.dateAddedMs }.thenByDescending { it.id })
            SortOrder.OLDEST_FIRST -> filtered.sortedWith(compareBy<TrackEntity> { it.dateAddedMs }.thenBy { it.id })
            SortOrder.TITLE -> filtered.sortedBy { it.title.lowercase() }
            SortOrder.ARTIST -> filtered.sortedWith(compareBy({ it.artist.lowercase() }, { it.album.lowercase() }, { it.trackNumber }))
            SortOrder.ALBUM -> filtered.sortedWith(compareBy({ it.album.lowercase() }, { it.discNumber }, { it.trackNumber }))
            SortOrder.SAMPLE_RATE -> filtered.sortedByDescending { if (it.dsdRateHz > 0) it.dsdRateHz else it.sampleRateHz }
            SortOrder.FORMAT -> filtered.sortedWith(compareBy({ it.format }, { it.title.lowercase() }))
            SortOrder.DURATION -> filtered.sortedByDescending { it.durationMs }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val albums: StateFlow<List<AlbumGroup>> = allTracks.combine(searchQuery) { tracks, query ->
        val q = query.trim().lowercase()
        tracks.filter { q.isEmpty() || it.album.lowercase().contains(q) || it.artist.lowercase().contains(q) }
            .groupBy { "${it.album.lowercase()}__${it.albumArtist.lowercase()}" }
            .values
            .map { list ->
                val first = list.first()
                AlbumGroup(
                    name = first.album,
                    artist = first.albumArtist,
                    year = list.maxOfOrNull { it.year } ?: 0,
                    artworkPath = list.firstOrNull { !it.artworkPath.isNullOrBlank() }?.artworkPath,
                    tracks = list.sortedWith(compareBy({ it.discNumber }, { it.trackNumber }, { it.title }))
                )
            }
            .sortedBy { it.name.lowercase() }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val artists: StateFlow<List<ArtistGroup>> = allTracks.combine(searchQuery) { tracks, query ->
        val q = query.trim().lowercase()
        tracks.filter { q.isEmpty() || it.artist.lowercase().contains(q) }
            .groupBy { it.artist }
            .map { (artist, list) -> ArtistGroup(artist, list.sortedBy { it.album.lowercase() }) }
            .sortedBy { it.name.lowercase() }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val folders: StateFlow<List<FolderGroup>> = allTracks.combine(searchQuery) { tracks, query ->
        val q = query.trim().lowercase()
        tracks.filter {
            q.isEmpty() || it.folderName.lowercase().contains(q) || it.fileName.lowercase().contains(q)
        }
            .groupBy { it.folderPath }
            .map { (path, list) ->
                FolderGroup(
                    folderPath = path,
                    folderName = list.first().folderName.ifBlank { path.substringAfterLast('/') },
                    tracks = list.sortedBy { it.fileName.lowercase() }
                )
            }
            .sortedBy { it.folderName.lowercase() }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val dacInfo: StateFlow<UsbDacInfo> = dacManager.dacInfo
    val isPlaying: StateFlow<Boolean> = engine.isPlaying
    val positionMs: StateFlow<Long> = engine.positionMs
    val signalPath: StateFlow<SignalPathInfo> = engine.signalPath
    val meters: StateFlow<MeterLevels> = engine.meters

    private var playbackService: PlaybackService? = null
    private var serviceBound = false
    private var sleepTimerJob: Job? = null
    private var dspSaveJob: Job? = null
    private var currentQueueIndex: Int = -1
    private val shuffleDeck = ShuffleCycleDeck()
    private var pausedByDacUnplug = false

    private val volumeObserver = object : ContentObserver(Handler(Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean) {
            _systemVolume.value = dacManager.getSystemVolumeFraction()
        }
    }

    private val volumeChangeReceiver = object : android.content.BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == "android.media.VOLUME_CHANGED_ACTION") {
                val prev = _systemVolume.value
                val now = dacManager.getSystemVolumeFraction()
                _systemVolume.value = now
                if (_dspSettings.value.isMuted && now > prev + 0.005f) {
                    updateDsp { it.copy(isMuted = false) }
                }
            }
        }
    }

    private val serviceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            val svc = (service as? PlaybackService.LocalBinder)?.getService() ?: return
            playbackService = svc
            serviceBound = true
            svc.onPlayPauseAction = { togglePlayPause() }
            svc.onNextAction = { skipNext() }
            svc.onPrevAction = { skipPrevious() }
            svc.onSeekAction = { seekTo(it) }
            svc.onStopAction = { stopPlayback() }
            syncServiceNotification()
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            playbackService = null
            serviceBound = false
        }
    }

    init {
        app.requestNextTrackHandler = { findNextTrackEntity(userTriggered = false)?.toPlayable() }
        app.darkSwipeNextHandler = { skipNext() }
        app.darkSwipePrevHandler = { skipPrevious() }
        app.darkSwipePlayPauseHandler = { togglePlayPause() }
        app.trackTransitionedHandler = { nextPlayable ->
            val entity = _queue.value.firstOrNull { it.id == nextPlayable.id }
            if (entity != null) {
                currentQueueIndex = _queue.value.indexOfFirst { it.id == entity.id }
                _currentTrack.value = entity
                shuffleDeck.onTrackPlayed(entity.id, _queue.value.map { it.id })
                viewModelScope.launch {
                    db.trackDao().incrementPlayCount(entity.id)
                    persistSession()
                }
                syncServiceNotification()
            }
        }
        app.playbackCompletedHandler = { syncServiceNotification() }
        app.engineErrorHandler = { msg -> _toastMessage.tryEmit(msg) }

        dacManager.start { dacPluggedIn, dacUnplugged ->
            if (dacUnplugged && _dspSettings.value.autoPauseOnDacUnplug && engine.isPlaying.value) {
                pausedByDacUnplug = true
                engine.pause()
                _toastMessage.tryEmit("USB DAC unplugged — playback paused")
                syncServiceNotification()
            } else if (dacPluggedIn) {
                val info = dacManager.dacInfo.value
                _toastMessage.tryEmit("USB DAC connected: ${info.productName}")
                if (_dspSettings.value.rememberPerDacProfile && info.vidPidHex != "—") {
                    viewModelScope.launch {
                        val savedProfile = settingsRepo.getDacProfile(info.vidPidHex)
                        if (savedProfile != null) {
                            updateDsp { s ->
                                s.copy(
                                    bitPerfectMode = savedProfile.bitPerfectMode,
                                    dopEnabled = savedProfile.dopEnabled,
                                    bufferProfile = savedProfile.bufferProfile,
                                    gainStageMode = savedProfile.gainStageMode,
                                    digitalFilterMode = savedProfile.digitalFilterMode,
                                    punchModeEnabled = savedProfile.punchModeEnabled,
                                    clarityModeEnabled = savedProfile.clarityModeEnabled,
                                    stereoWidthPercent = savedProfile.stereoWidthPercent,
                                    ditherMode = savedProfile.ditherMode,
                                    performanceMode = savedProfile.performanceMode
                                )
                            }
                            _toastMessage.tryEmit("Loaded DAC profile: ${savedProfile.name}")
                        }
                    }
                }
                if (_dspSettings.value.autoResumeOnDacPlug && pausedByDacUnplug && _currentTrack.value != null) {
                    pausedByDacUnplug = false
                    engine.resume()
                    syncServiceNotification()
                }
            }
            engine.onAudioDeviceChanged()
        }

        runCatching {
            app.contentResolver.registerContentObserver(
                Settings.System.CONTENT_URI,
                true,
                volumeObserver
            )
            val volFilter = android.content.IntentFilter("android.media.VOLUME_CHANGED_ACTION")
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
                // System protected broadcast requires RECEIVER_EXPORTED on Android 13–15
                app.registerReceiver(volumeChangeReceiver, volFilter, Context.RECEIVER_EXPORTED)
            } else {
                @Suppress("UnspecifiedRegisterReceiverFlag")
                app.registerReceiver(volumeChangeReceiver, volFilter)
            }
        }

        bindPlaybackService()

        // Load initial DSP settings ONCE so DataStore persistence never snaps sliders back mid-drag!
        viewModelScope.launch {
            val initial = settingsRepo.dspSettingsFlow.first()
            _dspSettings.value = initial
            engine.updateDspSettings(initial)
            syncServiceNotification()
        }
        viewModelScope.launch {
            settingsRepo.customPresetsFlow.collect { _customPresets.value = it }
        }
        viewModelScope.launch {
            engine.isPlaying.collect { syncServiceNotification() }
        }
        viewModelScope.launch {
            restoreLastSession()
        }
        viewModelScope.launch {
            delay(500)
            val existing = allTracks.first()
            val needsFilterRescan = settingsRepo.needsMusicFilterRescan()
            if (existing.isEmpty()) {
                val sampleDir = File(app.filesDir, "HiResSamples")
                if (!sampleDir.exists() || sampleDir.listFiles().isNullOrEmpty()) {
                    HiResSampleGenerator.generateTestPack(app)
                }
                scanLibrary(showToast = false)
                settingsRepo.markMusicFilterRescanDone()
            } else if (needsFilterRescan) {
                scanLibrary(showToast = true)
                settingsRepo.markMusicFilterRescanDone()
            }
        }
    }

    private fun bindPlaybackService() {
        val intent = Intent(app, PlaybackService::class.java)
        runCatching { app.bindService(intent, serviceConnection, Context.BIND_AUTO_CREATE) }
    }

    private fun syncServiceNotification() {
        val track = _currentTrack.value?.toPlayable()
        val route = signalPath.value.outputRoute.label
        playbackService?.updatePlaybackState(track, engine.isPlaying.value, engine.positionMs.value, route)
    }

    private fun checkBatteryUnrestricted(): Boolean {
        val pm = app.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return false
        return pm.isIgnoringBatteryOptimizations(app.packageName)
    }

    fun refreshBatteryStatus() {
        _batteryUnrestricted.value = checkBatteryUnrestricted()
    }

    fun requestBatteryOptimizationExemption(context: Context) {
        val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
            data = Uri.parse("package:${context.packageName}")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }.onFailure {
            runCatching {
                context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                })
            }
        }
    }

    private suspend fun restoreLastSession() {
        val saved = settingsRepo.loadPlaybackState()
        _shuffleEnabled.value = saved.shuffleEnabled
        _repeatMode.value = RepeatMode.entries.getOrElse(saved.repeatMode) { RepeatMode.OFF }
        if (saved.queueTrackIds.isNotEmpty()) {
            val uniqueIds = saved.queueTrackIds.distinct()
            val map = db.trackDao().getByIds(uniqueIds).associateBy { it.id }
            val restoredQueue = uniqueIds.mapNotNull { map[it] }
            if (restoredQueue.isNotEmpty()) {
                _queue.value = restoredQueue
                val cur = restoredQueue.firstOrNull { it.id == saved.currentTrackId } ?: restoredQueue.first()
                _currentTrack.value = cur
                currentQueueIndex = restoredQueue.indexOfFirst { it.id == cur.id }
                shuffleDeck.reset(restoredQueue.map { it.id }, cur.id)
                shuffleDeck.onTrackPlayed(cur.id, restoredQueue.map { it.id })
            }
        }
    }

    private suspend fun persistSession() {
        settingsRepo.savePlaybackState(
            SavedPlaybackState(
                queueTrackIds = _queue.value.map { it.id },
                currentTrackId = _currentTrack.value?.id ?: -1L,
                positionMs = engine.positionMs.value,
                shuffleEnabled = _shuffleEnabled.value,
                repeatMode = _repeatMode.value.ordinal
            )
        )
    }

    // --- Library & Folders ---

    fun setSearchQuery(q: String) { _searchQuery.value = q }
    fun setSortOrder(order: SortOrder) { _sortOrder.value = order }
    fun toggleHiResOnly() { _hiResOnly.value = !_hiResOnly.value }

    fun scanLibrary(showToast: Boolean = true) {
        if (_scanProgress.value.isScanning) return
        viewModelScope.launch {
            val count = scanner.scanAll { _scanProgress.value = it }
            if (showToast) {
                _toastMessage.tryEmit("Library scanned: $count audio track${if (count == 1) "" else "s"}")
            }
        }
    }

    fun generateHiResTestPack() {
        viewModelScope.launch {
            _toastMessage.tryEmit("Generating Hi-Res WAV, AIFF & DSD64 test pack…")
            HiResSampleGenerator.generateTestPack(app)
            val count = scanner.scanAll { _scanProgress.value = it }
            _toastMessage.tryEmit("Hi-Res test pack ready! ($count tracks in library)")
        }
    }

    fun addSafFolder(treeUri: Uri) {
        viewModelScope.launch {
            runCatching {
                app.contentResolver.takePersistableUriPermission(
                    treeUri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            val name = DocumentFile.fromTreeUri(app, treeUri)?.name ?: "Music Folder"
            db.savedFolderDao().upsert(SavedFolderEntity(treeUri.toString(), name))
            _toastMessage.tryEmit("Added folder: $name. Scanning…")
            scanLibrary(showToast = true)
        }
    }

    fun removeSafFolder(treeUri: String) {
        viewModelScope.launch {
            db.savedFolderDao().delete(treeUri)
            scanLibrary(showToast = false)
        }
    }

    fun openExternalUri(uri: Uri) {
        viewModelScope.launch {
            val name = DocumentFile.fromSingleUri(app, uri)?.name ?: uri.lastPathSegment ?: "Audio Track"
            val ext = name.substringAfterLast('.', "").lowercase()
            val meta = withContext(Dispatchers.IO) {
                com.auradac.player.audio.decoder.MetadataParser.parse(app, uri.toString(), name, 0L)
            }
            val entity = TrackEntity(
                id = -System.currentTimeMillis(),
                uri = uri.toString(),
                filePath = uri.toString(),
                folderPath = "External",
                folderName = "External",
                fileName = name,
                title = meta.title ?: name,
                artist = meta.artist ?: "Unknown Artist",
                album = meta.album ?: "Unknown Album",
                albumArtist = meta.albumArtist ?: "Unknown Artist",
                genre = meta.genre ?: "",
                composer = meta.composer ?: "",
                year = meta.year,
                trackNumber = meta.trackNumber,
                discNumber = meta.discNumber,
                format = if (meta.format.name != "UNKNOWN") meta.format.name else com.auradac.player.audio.model.AudioFormatType.fromExtension(ext).name,
                sampleRateHz = meta.sampleRateHz,
                bitDepth = meta.bitDepth,
                channels = meta.channels,
                bitrateKbps = meta.bitrateKbps,
                durationMs = meta.durationMs,
                fileSizeBytes = 0L,
                dsdRateHz = meta.dsdRateHz,
                isHiRes = meta.isHiRes,
                replayGainTrackDb = meta.replayGainTrackDb,
                replayGainAlbumDb = meta.replayGainAlbumDb,
                artworkPath = null
            )
            playTracks(listOf(entity), 0)
        }
    }

    // --- Playback & Queue ---

    fun playTracks(tracks: List<TrackEntity>, startIndex: Int = 0) {
        if (tracks.isEmpty()) return
        val requested = tracks.getOrNull(startIndex.coerceIn(0, tracks.lastIndex)) ?: tracks.first()
        val uniqueTracks = tracks.distinctBy { it.id }
        val safeIdx = uniqueTracks.indexOfFirst { it.id == requested.id }.coerceAtLeast(0)
        _queue.value = uniqueTracks
        currentQueueIndex = safeIdx
        val target = uniqueTracks[safeIdx]
        _currentTrack.value = target
        val qIds = uniqueTracks.map { it.id }
        shuffleDeck.reset(qIds, target.id)
        shuffleDeck.onTrackPlayed(target.id, qIds)
        pausedByDacUnplug = false
        app.ensurePlaybackServiceStarted()
        playbackService?.requestAudioFocus()
        engine.playTrack(target.toPlayable(), 0L)
        viewModelScope.launch {
            if (target.id > 0) db.trackDao().incrementPlayCount(target.id)
            persistSession()
        }
        syncServiceNotification()
    }

    fun playQueueItem(index: Int) {
        val list = _queue.value
        if (index !in list.indices) return
        currentQueueIndex = index
        val target = list[index]
        _currentTrack.value = target
        shuffleDeck.onTrackPlayed(target.id, list.map { it.id })
        pausedByDacUnplug = false
        app.ensurePlaybackServiceStarted()
        playbackService?.requestAudioFocus()
        engine.playTrack(target.toPlayable(), 0L)
        viewModelScope.launch { persistSession() }
        syncServiceNotification()
    }

    fun playNextInQueue(track: TrackEntity) {
        val list = _queue.value.toMutableList()
        if (list.isEmpty()) {
            playTracks(listOf(track), 0)
            return
        }
        if (_currentTrack.value?.id == track.id) {
            _toastMessage.tryEmit("Already playing: ${track.title}")
            return
        }
        val existingIdx = list.indexOfFirst { it.id == track.id }
        if (existingIdx >= 0) {
            list.removeAt(existingIdx)
            if (existingIdx < currentQueueIndex) currentQueueIndex--
        }
        val insertIdx = (currentQueueIndex + 1).coerceIn(0, list.size)
        list.add(insertIdx, track)
        _queue.value = list
        engine.invalidateNextPreload()
        _toastMessage.tryEmit("Playing next: ${track.title}")
    }

    fun addToQueue(track: TrackEntity) {
        val list = _queue.value.toMutableList()
        if (list.isEmpty()) {
            playTracks(listOf(track), 0)
            return
        }
        if (list.any { it.id == track.id }) {
            _toastMessage.tryEmit("Already in queue: ${track.title}")
            return
        }
        list.add(track)
        _queue.value = list
        engine.invalidateNextPreload()
        _toastMessage.tryEmit("Added to queue: ${track.title}")
    }

    fun addAllToQueue(tracks: List<TrackEntity>) {
        if (tracks.isEmpty()) return
        val list = _queue.value.toMutableList()
        if (list.isEmpty()) {
            playTracks(tracks, 0)
            return
        }
        val existingIds = list.map { it.id }.toHashSet()
        val fresh = tracks.distinctBy { it.id }.filter { it.id !in existingIds }
        if (fresh.isEmpty()) {
            _toastMessage.tryEmit("All selected tracks are already in queue")
            return
        }
        list.addAll(fresh)
        _queue.value = list
        engine.invalidateNextPreload()
        _toastMessage.tryEmit("Added ${fresh.size} new track${if (fresh.size == 1) "" else "s"} to queue")
    }

    fun removeFromQueue(index: Int) {
        val list = _queue.value.toMutableList()
        if (index !in list.indices) return
        list.removeAt(index)
        _queue.value = list
        if (index < currentQueueIndex) currentQueueIndex--
        else if (index == currentQueueIndex) {
            if (list.isEmpty()) {
                stopPlayback()
            } else {
                val nextIdx = index.coerceAtMost(list.lastIndex)
                playQueueItem(nextIdx)
            }
        }
        engine.invalidateNextPreload()
    }

    fun moveQueueItem(from: Int, to: Int) {
        val list = _queue.value.toMutableList()
        if (from !in list.indices || to !in list.indices || from == to) return
        val item = list.removeAt(from)
        list.add(to, item)
        _queue.value = list
        currentQueueIndex = _currentTrack.value?.let { cur -> list.indexOfFirst { it.id == cur.id } } ?: -1
        engine.invalidateNextPreload()
    }

    fun clearQueue() {
        stopPlayback()
        _queue.value = emptyList()
        _currentTrack.value = null
        currentQueueIndex = -1
        shuffleDeck.reset(emptyList(), null)
        viewModelScope.launch { persistSession() }
    }

    fun togglePlayPause() {
        val cur = _currentTrack.value
        if (cur == null) {
            val first = filteredTracks.value.firstOrNull() ?: return
            playTracks(filteredTracks.value, filteredTracks.value.indexOf(first))
            return
        }
        if (engine.isPlaying.value) {
            engine.pause()
            viewModelScope.launch { persistSession() }
        } else {
            app.ensurePlaybackServiceStarted()
            playbackService?.requestAudioFocus()
            if (signalPath.value.outputRateHz == 0) {
                engine.playTrack(cur.toPlayable(), engine.positionMs.value)
            } else {
                engine.resume()
            }
        }
        syncServiceNotification()
    }

    fun stopPlayback() {
        engine.stop()
        syncServiceNotification()
    }

    fun seekTo(posMs: Long) {
        engine.seekTo(posMs)
        syncServiceNotification()
    }

    fun skipNext() {
        val next = findNextTrackEntity(userTriggered = true) ?: return
        val idx = _queue.value.indexOfFirst { it.id == next.id }
        if (idx >= 0) playQueueItem(idx)
    }

    fun skipPrevious() {
        val list = _queue.value
        if (list.isEmpty()) return
        if (list.size == 1) {
            seekTo(0L)
            return
        }
        val curId = _currentTrack.value?.id
        if (_shuffleEnabled.value) {
            val prevId = shuffleDeck.prevTrackId(list.map { it.id }, curId)
            if (prevId != null && prevId != curId) {
                val idx = list.indexOfFirst { it.id == prevId }
                if (idx >= 0) {
                    playQueueItem(idx)
                    return
                }
            }
        }
        val prevIdx = if (currentQueueIndex > 0) currentQueueIndex - 1 else list.lastIndex
        playQueueItem(prevIdx)
    }

    fun toggleShuffle() {
        val nowShuffle = !_shuffleEnabled.value
        _shuffleEnabled.value = nowShuffle
        val qIds = _queue.value.map { it.id }
        val curId = _currentTrack.value?.id
        shuffleDeck.reset(qIds, curId)
        if (curId != null) shuffleDeck.onTrackPlayed(curId, qIds)
        engine.invalidateNextPreload()
        viewModelScope.launch { persistSession() }
    }

    fun cycleRepeatMode() {
        _repeatMode.value = when (_repeatMode.value) {
            RepeatMode.OFF -> RepeatMode.ALL
            RepeatMode.ALL -> RepeatMode.ONE
            RepeatMode.ONE -> RepeatMode.OFF
        }
        engine.invalidateNextPreload()
        viewModelScope.launch { persistSession() }
    }

    private fun findNextTrackEntity(userTriggered: Boolean = false): TrackEntity? {
        val list = _queue.value
        if (list.isEmpty()) return null
        if (_repeatMode.value == RepeatMode.ONE && !userTriggered) return _currentTrack.value
        if (_shuffleEnabled.value && list.size > 1) {
            val allowWrap = userTriggered || _repeatMode.value == RepeatMode.ALL
            val nextId = shuffleDeck.nextTrackId(
                queueIds = list.map { it.id },
                currentId = _currentTrack.value?.id,
                allowWrapCycle = allowWrap
            )
            if (nextId != null) {
                return list.firstOrNull { it.id == nextId }
            }
            return null
        }
        val nextIdx = currentQueueIndex + 1
        return when {
            nextIdx < list.size -> list[nextIdx]
            _repeatMode.value == RepeatMode.ALL || userTriggered -> list.first()
            else -> null
        }
    }

    fun setSleepTimer(minutes: Int?) {
        sleepTimerJob?.cancel()
        if (minutes == null || minutes <= 0) {
            _sleepTimerMinutesRemaining.value = null
            _toastMessage.tryEmit("Sleep timer canceled")
            return
        }
        _sleepTimerMinutesRemaining.value = minutes
        _toastMessage.tryEmit("Sleep timer set for $minutes min")
        sleepTimerJob = viewModelScope.launch {
            var remaining = minutes
            while (remaining > 0) {
                delay(60_000L)
                remaining--
                _sleepTimerMinutesRemaining.value = if (remaining > 0) remaining else null
            }
            if (engine.isPlaying.value) {
                val origVol = dacManager.getSystemVolumeFraction()
                val steps = 15
                for (step in steps - 1 downTo 1) {
                    dacManager.setSystemVolumeFraction(origVol * (step.toFloat() / steps))
                    delay(180L)
                }
                engine.pause()
                delay(120L)
                dacManager.setSystemVolumeFraction(origVol)
            } else {
                engine.pause()
            }
            _toastMessage.tryEmit("Sleep timer finished — faded out & paused")
        }
    }

    // --- Volume Control ---

    fun setVolumeMode(mode: VolumeControlMode) {
        updateDsp { s ->
            s.copy(
                volumeMode = mode,
                bitPerfectMode = if (mode == VolumeControlMode.PRECISION_DSP) false else s.bitPerfectMode
            )
        }
        _toastMessage.tryEmit(
            if (mode == VolumeControlMode.PRECISION_DSP) "64-bit dB Precision Volume active"
            else "System Hardware Volume active"
        )
    }

    fun setSystemVolume(fraction: Float) {
        val maxSafe = (_dspSettings.value.maxVolumeLimitPercent.coerceIn(40, 100) / 100f)
        val clamped = fraction.coerceIn(0f, maxSafe)
        if (_dspSettings.value.isMuted && clamped > 0.01f) {
            updateDsp { it.copy(isMuted = false) }
        }
        dacManager.setSystemVolumeFraction(clamped)
        _systemVolume.value = dacManager.getSystemVolumeFraction()
    }

    fun stepSystemVolume(deltaSteps: Int) {
        val maxSafe = (_dspSettings.value.maxVolumeLimitPercent.coerceIn(40, 100) / 100f)
        val cur = dacManager.getSystemVolumeFraction()
        if (deltaSteps > 0 && cur >= maxSafe) {
            _toastMessage.tryEmit("Safe volume limit (${_dspSettings.value.maxVolumeLimitPercent}%) reached")
            return
        }
        dacManager.stepSystemVolume(deltaSteps)
        _systemVolume.value = dacManager.getSystemVolumeFraction()
    }

    fun setSoftwareVolumeDb(db: Float) {
        val clamped = db.coerceIn(-60f, 0f)
        updateDsp { it.copy(softwareVolumeDb = clamped, isMuted = false) }
    }

    fun toggleMute() {
        val nowMuted = !_dspSettings.value.isMuted
        updateDsp { it.copy(isMuted = nowMuted) }
    }

    fun resetClipCounter() {
        engine.resetClipCounter()
        _toastMessage.tryEmit("Clip counter reset")
    }

    // --- Favorites & Playlists ---

    fun toggleFavorite(track: TrackEntity) {
        if (track.id <= 0) return
        val newFav = !track.isFavorite
        viewModelScope.launch {
            db.trackDao().setFavorite(track.id, newFav)
            if (_currentTrack.value?.id == track.id) {
                _currentTrack.value = _currentTrack.value?.copy(isFavorite = newFav)
            }
        }
    }

    fun createPlaylist(name: String) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            db.playlistDao().insertPlaylist(PlaylistEntity(name = trimmed))
            _toastMessage.tryEmit("Created playlist \"$trimmed\"")
        }
    }

    fun createPlaylistAndAddTrack(name: String, track: TrackEntity) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            val newId = db.playlistDao().insertPlaylist(PlaylistEntity(name = trimmed))
            if (track.id > 0 && newId > 0) {
                db.playlistDao().addTrackToPlaylist(newId, track.id)
                _toastMessage.tryEmit("Created \"$trimmed\" & added \"${track.title}\"")
            } else {
                _toastMessage.tryEmit("Created playlist \"$trimmed\"")
            }
        }
    }

    fun deletePlaylist(id: Long) {
        viewModelScope.launch { db.playlistDao().deletePlaylist(id) }
    }

    fun addTrackToPlaylist(playlistId: Long, track: TrackEntity) {
        if (track.id <= 0) return
        viewModelScope.launch {
            db.playlistDao().addTrackToPlaylist(playlistId, track.id)
            _toastMessage.tryEmit("Added \"${track.title}\" to playlist")
        }
    }

    fun observePlaylistTracks(playlistId: Long) = db.playlistDao().observeTracksInPlaylist(playlistId)

    fun exportPlaylistM3u8(playlist: PlaylistEntity) {
        viewModelScope.launch {
            val tracks = db.playlistDao().getTracksInPlaylist(playlist.id)
            val exportDir = File(app.getExternalFilesDir(null) ?: app.filesDir, "Playlists").apply { mkdirs() }
            val safeName = playlist.name.replace(Regex("[^a-zA-Z0-9._-]"), "_")
            val outFile = File(exportDir, "$safeName.m3u8")
            withContext(Dispatchers.IO) {
                buildString {
                    appendLine("#EXTM3U")
                    tracks.forEach { t ->
                        appendLine("#EXTINF:${t.durationMs / 1000L},${t.artist} - ${t.title}")
                        appendLine(t.filePath)
                    }
                }.let { outFile.writeText(it) }
            }
            _toastMessage.tryEmit("Exported M3U8: ${outFile.name}")
        }
    }

    // --- USB DAC, Bit-Perfect & Parametric EQ / DSP ---

    fun requestUsbDacPermission() {
        dacManager.requestUsbPermission()
    }

    fun refreshDacStatus() {
        dacManager.refreshDevices()
    }

    fun forceResyncDac() {
        dacManager.forceResync()
        _toastMessage.tryEmit("USB DAC re-synced & descriptors refreshed")
    }

    fun playDacTestTone(type: com.auradac.player.audio.dac.DacTestToneType) {
        viewModelScope.launch {
            _toastMessage.tryEmit("Playing DAC test: ${type.label}")
            val wasPlaying = engine.isPlaying.value
            if (wasPlaying) engine.pause()
            com.auradac.player.audio.dac.DacTestTonePlayer.playTone(type, dacManager.getPreferredUsbAudioDevice())
            if (wasPlaying) engine.resume()
        }
    }

    fun updateDsp(transform: (DspSettings) -> DspSettings) {
        val next = transform(_dspSettings.value)
        _dspSettings.value = next
        engine.updateDspSettings(next)
        dspSaveJob?.cancel()
        dspSaveJob = viewModelScope.launch {
            delay(180)
            settingsRepo.saveDspSettings(next)
            val info = dacManager.dacInfo.value
            if (next.rememberPerDacProfile && info.connected && info.vidPidHex != "—") {
                settingsRepo.saveDacProfile(
                    com.auradac.player.audio.model.DacDeviceProfile(
                        vidPid = info.vidPidHex,
                        name = info.productName,
                        bitPerfectMode = next.bitPerfectMode,
                        dopEnabled = next.dopEnabled,
                        bufferProfile = next.bufferProfile,
                        gainStageMode = next.gainStageMode,
                        digitalFilterMode = next.digitalFilterMode,
                        punchModeEnabled = next.punchModeEnabled,
                        clarityModeEnabled = next.clarityModeEnabled,
                        stereoWidthPercent = next.stereoWidthPercent,
                        ditherMode = next.ditherMode,
                        performanceMode = next.performanceMode
                    )
                )
            }
        }
    }

    fun applyPlanarIemProfile() {
        val pla13Preset = EqPresets.builtIn.firstOrNull { it.name == "CCA PLA13 Planar" }
        updateDsp { s ->
            s.copy(
                enabled = true,
                bitPerfectMode = false,
                gainStageMode = com.auradac.player.audio.model.GainStageMode.CCA_PLA13_DRIVE,
                digitalFilterMode = com.auradac.player.audio.model.DigitalFilterMode.LINEAR_FAST,
                bufferProfile = com.auradac.player.audio.model.DacBufferProfile.ULTRA_STABLE,
                performanceMode = com.auradac.player.audio.model.DacPerformanceMode.LOW_LATENCY,
                dacFullPowerEnabled = true,
                softLimiterEnabled = true,
                truePeakLimiterEnabled = true,
                subBassGuardEnabled = true,
                punchModeEnabled = false, // Avoid double-boosting bright peaks on CCA PLA13
                clarityModeEnabled = true,
                sibilanceGuardEnabled = true, // Smooths 7.6 kHz PLA13 peak
                harmonicAirEnabled = true, // Open 13.5 kHz air
                stereoWidthPercent = 108,
                bassMonoAnchorEnabled = true,
                dcBlockerEnabled = true,
                antiPopRampEnabled = true,
                autoPreamp = true,
                ditherEnabled = true,
                ditherMode = com.auradac.player.audio.model.DitherMode.NOISE_SHAPED,
                tubeWarmthPercent = 0,
                preampDb = pla13Preset?.preampDb ?: -3.2f,
                bands = pla13Preset?.bands ?: s.bands,
                activePresetName = pla13Preset?.name ?: "CCA PLA13 Planar",
                maxVolumeLimitPercent = 100
            )
        }
        _toastMessage.tryEmit("CCA PLA13 Planar Studio + Full Power DAC applied!")
    }

    fun disablePlanarIemProfile() {
        val flatPreset = EqPresets.builtIn.firstOrNull { it.name == "Flat" }
        updateDsp { s ->
            s.copy(
                enabled = false,
                gainStageMode = com.auradac.player.audio.model.GainStageMode.STANDARD,
                dacFullPowerEnabled = false,
                sibilanceGuardEnabled = false,
                harmonicAirEnabled = false,
                clarityModeEnabled = false,
                punchModeEnabled = false,
                stereoWidthPercent = 100,
                preampDb = 0f,
                bands = flatPreset?.bands ?: com.auradac.player.audio.model.defaultEqBands(),
                activePresetName = "Flat",
                performanceMode = com.auradac.player.audio.model.DacPerformanceMode.BALANCED
            )
        }
        _toastMessage.tryEmit("CCA PLA13 Studio Profile disabled — back to Flat")
    }

    fun setSpatialMode(mode: com.auradac.player.audio.model.SpatialAudioMode) {
        updateDsp { s ->
            s.copy(
                spatialMode = mode,
                bitPerfectMode = if (mode != com.auradac.player.audio.model.SpatialAudioMode.OFF) false else s.bitPerfectMode,
                softLimiterEnabled = if (mode != com.auradac.player.audio.model.SpatialAudioMode.OFF) true else s.softLimiterEnabled,
                truePeakLimiterEnabled = if (mode != com.auradac.player.audio.model.SpatialAudioMode.OFF) true else s.truePeakLimiterEnabled
            )
        }
        _toastMessage.tryEmit(
            when (mode) {
                com.auradac.player.audio.model.SpatialAudioMode.OFF -> "Spatial Audio disabled — Pure Stereo"
                com.auradac.player.audio.model.SpatialAudioMode.SURROUND_5_1 -> "5.1 Virtual Surround active"
                com.auradac.player.audio.model.SpatialAudioMode.DOLBY_ATMOS -> "Atmos 3D Spatial Virtualizer active"
            }
        )
    }

    fun toggleFullPowerDac(enabled: Boolean) {
        updateDsp { s ->
            s.copy(
                dacFullPowerEnabled = enabled,
                bitPerfectMode = if (enabled) false else s.bitPerfectMode,
                softLimiterEnabled = if (enabled) true else s.softLimiterEnabled,
                truePeakLimiterEnabled = if (enabled) true else s.truePeakLimiterEnabled,
                subBassGuardEnabled = if (enabled) true else s.subBassGuardEnabled,
                performanceMode = if (enabled) com.auradac.player.audio.model.DacPerformanceMode.LOW_LATENCY else s.performanceMode
            )
        }
        _toastMessage.tryEmit(
            if (enabled) "Full Potential DAC Power ON — 32-bit/Float + ISP zero-clip guard"
            else "Full Potential DAC Power OFF"
        )
    }

    /**
     * Attempts to permanently delete a track from Android storage (MediaStore / SAF / File).
     * Returns an IntentSender if Android 10+ requires an OS confirmation dialog.
     */
    suspend fun deleteTrackFromSystem(track: TrackEntity): Result<android.content.IntentSender?> =
        withContext(Dispatchers.IO) {
            runCatching {
                val uri = Uri.parse(track.uri)
                when {
                    track.uri.startsWith("content://media/") -> {
                        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
                            val pi = android.provider.MediaStore.createDeleteRequest(app.contentResolver, listOf(uri))
                            pi.intentSender
                        } else {
                            try {
                                val deleted = app.contentResolver.delete(uri, null, null)
                                if (deleted > 0) {
                                    finalizeDeletedTrack(track)
                                    null
                                } else {
                                    throw IllegalStateException("System denied deleting this file")
                                }
                            } catch (sec: SecurityException) {
                                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q &&
                                    sec is android.app.RecoverableSecurityException
                                ) {
                                    sec.userAction.actionIntent.intentSender
                                } else {
                                    throw sec
                                }
                            }
                        }
                    }
                    track.uri.startsWith("content://") -> {
                        val doc = DocumentFile.fromSingleUri(app, uri)
                        val deleted = doc?.delete() == true || runCatching {
                            android.provider.DocumentsContract.deleteDocument(app.contentResolver, uri)
                        }.getOrDefault(false)
                        if (deleted) {
                            finalizeDeletedTrack(track)
                            null
                        } else {
                            throw IllegalStateException("Could not delete file from folder")
                        }
                    }
                    track.uri.startsWith("file://") -> {
                        val f = uri.path?.let { File(it) } ?: File(track.filePath)
                        val deleted = !f.exists() || f.delete()
                        if (deleted) {
                            runCatching {
                                android.media.MediaScannerConnection.scanFile(
                                    app, arrayOf(f.absolutePath), null, null
                                )
                            }
                            finalizeDeletedTrack(track)
                            null
                        } else {
                            throw IllegalStateException("Could not delete local file")
                        }
                    }
                    else -> {
                        val f = File(track.filePath)
                        if (!f.exists() || f.delete()) {
                            finalizeDeletedTrack(track)
                            null
                        } else {
                            throw IllegalStateException("Unsupported file location")
                        }
                    }
                }
            }
        }

    fun finalizeDeletedTrack(track: TrackEntity) {
        viewModelScope.launch {
            val wasCurrent = (_currentTrack.value?.id == track.id)
            val currentList = _queue.value
            val updatedQueue = currentList.filterNot { it.id == track.id }
            _queue.value = updatedQueue
            if (wasCurrent) {
                if (updatedQueue.isNotEmpty()) {
                    val nextIdx = currentQueueIndex.coerceIn(0, updatedQueue.lastIndex)
                    currentQueueIndex = nextIdx
                    playQueueItem(nextIdx)
                } else {
                    stopPlayback()
                    _currentTrack.value = null
                    currentQueueIndex = -1
                }
            } else {
                currentQueueIndex = updatedQueue.indexOfFirst { it.id == _currentTrack.value?.id }
            }
            withContext(Dispatchers.IO) {
                db.trackDao().deleteById(track.id)
            }
            _toastMessage.tryEmit("Deleted \"${track.title}\" from device")
        }
    }

    fun resetAudioDefaults() {
        engine.resetClipCounter()
        updateDsp { DspSettings() }
        _toastMessage.tryEmit("Audio settings reset to defaults")
    }

    fun setBitPerfectMode(enabled: Boolean) {
        updateDsp { s ->
            if (enabled) {
                s.copy(
                    bitPerfectMode = true,
                    enabled = false,
                    volumeMode = VolumeControlMode.SYSTEM,
                    punchModeEnabled = false,
                    clarityModeEnabled = false,
                    sibilanceGuardEnabled = false,
                    harmonicAirEnabled = false,
                    dacFullPowerEnabled = false,
                    spatialMode = com.auradac.player.audio.model.SpatialAudioMode.OFF,
                    subBassGuardEnabled = false,
                    subSonicFreqHz = 0,
                    ultrasonicFilterEnabled = false,
                    loudnessContourEnabled = false,
                    nightDrcEnabled = false,
                    vocalFocusEnabled = false,
                    vinylWarmthEnabled = false,
                    tiltEqDb = 0f,
                    transientPunchPercent = 0,
                    bassHarmonicsPercent = 0,
                    roomAmbienceMode = com.auradac.player.audio.model.RoomAmbienceMode.OFF,
                    midGainDb = 0f,
                    sideGainDb = 0f,
                    channelDelayUs = 0,
                    polarityMode = com.auradac.player.audio.model.PolarityMode.NORMAL,
                    channelRouteMode = com.auradac.player.audio.model.ChannelRouteMode.STEREO,
                    stereoWidthPercent = 100,
                    tubeWarmthPercent = 0,
                    phaseInvert = false,
                    swapChannels = false,
                    monoSum = false,
                    gainStageMode = com.auradac.player.audio.model.GainStageMode.STANDARD,
                    digitalFilterMode = com.auradac.player.audio.model.DigitalFilterMode.LINEAR_FAST,
                    hiResUpsampleEnabled = false,
                    deClipperEnabled = false,
                    exciterPercent = 0,
                    haasDepthPercent = 0,
                    boxCutEnabled = false,
                    dynamicBassPercent = 0,
                    safeHearingDb = 0
                )
            } else {
                s.copy(bitPerfectMode = false)
            }
        }
        _toastMessage.tryEmit(
            if (enabled) "Bit-Perfect active — all EQ/DSP & upsampler bypassed cleanly"
            else "DSP mode ready — EQ, Upsampler & 64-bit volume active"
        )
    }

    fun setDspEnabled(enabled: Boolean) {
        updateDsp { s ->
            s.copy(
                enabled = enabled,
                bitPerfectMode = if (enabled) false else s.bitPerfectMode
            )
        }
    }

    fun updateBand(index: Int, transform: (ParametricBand) -> ParametricBand) {
        updateDsp { s ->
            val updated = s.bands.mapIndexed { i, b -> if (i == index) transform(b) else b }
            // Auto-enable EQ & disable Bit-Perfect so dragging any band produces instant audible change!
            s.copy(
                enabled = true,
                bitPerfectMode = false,
                bands = updated,
                activePresetName = "Custom"
            )
        }
    }

    fun applyPreset(preset: EqPreset) {
        updateDsp { s ->
            s.copy(
                enabled = true,
                bitPerfectMode = false,
                preampDb = preset.preampDb,
                bands = preset.bands,
                activePresetName = preset.name
            )
        }
        _toastMessage.tryEmit("Preset: ${preset.name}")
    }

    fun saveCustomPreset(name: String) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        val s = _dspSettings.value
        val preset = EqPreset(trimmed, isBuiltIn = false, preampDb = s.preampDb, bands = s.bands)
        val updated = _customPresets.value.filterNot { it.name.equals(trimmed, ignoreCase = true) } + preset
        _customPresets.value = updated
        updateDsp { it.copy(activePresetName = trimmed) }
        viewModelScope.launch { settingsRepo.saveCustomPresets(updated) }
        _toastMessage.tryEmit("Saved preset \"$trimmed\"")
    }

    fun allPresets(): List<EqPreset> = EqPresets.builtIn + _customPresets.value

    fun setReplayGainMode(mode: ReplayGainMode) {
        updateDsp { it.copy(replayGainMode = mode) }
    }

    override fun onCleared() {
        // NOTE: Do NOT call engine.stop() here — music must continue smoothly in background!
        runCatching { app.contentResolver.unregisterContentObserver(volumeObserver) }
        runCatching { app.unregisterReceiver(volumeChangeReceiver) }
        if (serviceBound) {
            runCatching { app.unbindService(serviceConnection) }
        }
        super.onCleared()
    }
}

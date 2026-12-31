package com.auradac.player

import android.app.Application
import android.content.Intent
import com.auradac.player.audio.AuraAudioEngine
import com.auradac.player.audio.PlaybackService
import com.auradac.player.audio.PlayableTrack
import com.auradac.player.audio.dac.UsbDacManager
import com.auradac.player.data.LibraryScanner
import com.auradac.player.data.SettingsRepository
import com.auradac.player.data.db.AuraDatabase

/**
 * Holds process-wide singletons including [audioEngine] so playback continues uninterrupted
 * even when the user leaves the UI or swipes the app away from Recents.
 */
class AuraDacApplication : Application() {
    lateinit var database: AuraDatabase
        private set
    lateinit var settingsRepository: SettingsRepository
        private set
    lateinit var libraryScanner: LibraryScanner
        private set
    lateinit var usbDacManager: UsbDacManager
        private set
    lateinit var audioEngine: AuraAudioEngine
        private set

    var requestNextTrackHandler: (() -> PlayableTrack?)? = null
    var trackTransitionedHandler: ((PlayableTrack) -> Unit)? = null
    var playbackCompletedHandler: (() -> Unit)? = null
    var engineErrorHandler: ((String) -> Unit)? = null
    var darkSwipeNextHandler: (() -> Unit)? = null
    var darkSwipePrevHandler: (() -> Unit)? = null
    var darkSwipePlayPauseHandler: (() -> Unit)? = null

    override fun onCreate() {
        super.onCreate()
        database = AuraDatabase.getInstance(this)
        settingsRepository = SettingsRepository(this)
        libraryScanner = LibraryScanner(this, database)
        usbDacManager = UsbDacManager(this)
        audioEngine = AuraAudioEngine(
            context = this,
            dacManager = usbDacManager,
            onRequestNextTrack = { requestNextTrackHandler?.invoke() },
            onTrackTransitioned = { trackTransitionedHandler?.invoke(it) },
            onPlaybackCompleted = { playbackCompletedHandler?.invoke() },
            onError = { engineErrorHandler?.invoke(it) }
        )
    }

    fun ensurePlaybackServiceStarted() {
        val intent = Intent(this, PlaybackService::class.java)
        runCatching { startForegroundService(intent) }
    }
}

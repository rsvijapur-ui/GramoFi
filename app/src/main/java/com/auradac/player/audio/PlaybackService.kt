package com.auradac.player.audio

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.BitmapFactory
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Binder
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.support.v4.media.MediaMetadataCompat
import android.support.v4.media.session.MediaSessionCompat
import android.support.v4.media.session.PlaybackStateCompat
import androidx.core.app.NotificationCompat
import androidx.media.app.NotificationCompat.MediaStyle
import com.auradac.player.MainActivity
import com.auradac.player.audio.model.formatShortBadge

class PlaybackService : Service() {

    companion object {
        const val CHANNEL_ID = "gramofi_playback"
        const val NOTIFICATION_ID = 1001
        const val ACTION_PLAY_PAUSE = "com.byraghu.gramofi.PLAY_PAUSE"
        const val ACTION_NEXT = "com.byraghu.gramofi.NEXT"
        const val ACTION_PREV = "com.byraghu.gramofi.PREV"
        const val ACTION_STOP = "com.byraghu.gramofi.STOP"
    }

    inner class LocalBinder : Binder() {
        fun getService(): PlaybackService = this@PlaybackService
    }

    private val binder = LocalBinder()
    private lateinit var mediaSession: MediaSessionCompat
    private lateinit var audioManager: AudioManager
    private var focusRequest: AudioFocusRequest? = null
    private var wakeLock: PowerManager.WakeLock? = null

    var onPlayPauseAction: (() -> Unit)? = null
    var onNextAction: (() -> Unit)? = null
    var onPrevAction: (() -> Unit)? = null
    var onSeekAction: ((Long) -> Unit)? = null
    var onStopAction: (() -> Unit)? = null

    private var currentTrack: PlayableTrack? = null
    private var currentIsPlaying: Boolean = false
    private var currentPositionMs: Long = 0L
    private var cachedArtworkPath: String? = null
    private var cachedArtworkBitmap: android.graphics.Bitmap? = null
    private var lastTrackId: Long = Long.MIN_VALUE
    private var lastNotifIsPlaying: Boolean? = null
    private var lastNotifRoute: String = ""

    private val noisyReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action == AudioManager.ACTION_AUDIO_BECOMING_NOISY && currentIsPlaying) {
                onPlayPauseAction?.invoke()
            }
        }
    }

    private val focusChangeListener = AudioManager.OnAudioFocusChangeListener { change ->
        when (change) {
            AudioManager.AUDIOFOCUS_LOSS,
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
                if (currentIsPlaying) onPlayPauseAction?.invoke()
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        audioManager = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "GramoFi::HiResPlaybackLock").apply {
            setReferenceCounted(false)
        }
        createNotificationChannel()

        mediaSession = MediaSessionCompat(this, "GramoFiSession").apply {
            setCallback(object : MediaSessionCompat.Callback() {
                override fun onPlay() {
                    if (!currentIsPlaying) onPlayPauseAction?.invoke()
                }

                override fun onPause() {
                    if (currentIsPlaying) onPlayPauseAction?.invoke()
                }

                override fun onSkipToNext() {
                    onNextAction?.invoke()
                }

                override fun onSkipToPrevious() {
                    onPrevAction?.invoke()
                }

                override fun onSeekTo(pos: Long) {
                    onSeekAction?.invoke(pos)
                }

                override fun onStop() {
                    onStopAction?.invoke()
                }
            })
            isActive = true
        }

        val noisyFilter = IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(noisyReceiver, noisyFilter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("UnspecifiedRegisterReceiverFlag")
            registerReceiver(noisyReceiver, noisyFilter)
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_PLAY_PAUSE -> onPlayPauseAction?.invoke()
            ACTION_NEXT -> onNextAction?.invoke()
            ACTION_PREV -> onPrevAction?.invoke()
            ACTION_STOP -> {
                onStopAction?.invoke()
                releaseWakeLock()
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return START_NOT_STICKY
            }
        }
        // Keep service alive in background while actively playing music
        return if (currentIsPlaying) START_STICKY else START_NOT_STICKY
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        // Keep Hi-Res audio playing smoothly if user swipes the app away from Recents!
        if (!currentIsPlaying) {
            releaseWakeLock()
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
        super.onTaskRemoved(rootIntent)
    }

    override fun onBind(intent: Intent?): IBinder = binder

    private fun acquireWakeLock() {
        runCatching {
            if (wakeLock?.isHeld == false) {
                wakeLock?.acquire(4 * 60 * 60 * 1000L) // safety timeout 4h
            }
        }
    }

    private fun releaseWakeLock() {
        runCatching {
            if (wakeLock?.isHeld == true) {
                wakeLock?.release()
            }
        }
    }

    fun requestAudioFocus(): Boolean {
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
            .build()
        val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
            .setAudioAttributes(attrs)
            .setAcceptsDelayedFocusGain(true)
            .setOnAudioFocusChangeListener(focusChangeListener)
            .build()
        focusRequest = req
        return audioManager.requestAudioFocus(req) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
    }

    fun updatePlaybackState(track: PlayableTrack?, isPlaying: Boolean, positionMs: Long, routeBadge: String) {
        currentTrack = track
        currentIsPlaying = isPlaying
        currentPositionMs = positionMs

        if (track == null) {
            releaseWakeLock()
            stopForeground(STOP_FOREGROUND_REMOVE)
            return
        }

        if (isPlaying) {
            acquireWakeLock()
        } else {
            releaseWakeLock()
        }

        val state = if (isPlaying) PlaybackStateCompat.STATE_PLAYING else PlaybackStateCompat.STATE_PAUSED
        val actions = PlaybackStateCompat.ACTION_PLAY_PAUSE or
            PlaybackStateCompat.ACTION_PLAY or
            PlaybackStateCompat.ACTION_PAUSE or
            PlaybackStateCompat.ACTION_SKIP_TO_NEXT or
            PlaybackStateCompat.ACTION_SKIP_TO_PREVIOUS or
            PlaybackStateCompat.ACTION_SEEK_TO or
            PlaybackStateCompat.ACTION_STOP

        mediaSession.setPlaybackState(
            PlaybackStateCompat.Builder()
                .setActions(actions)
                .setState(state, positionMs, if (isPlaying) 1f else 0f)
                .build()
        )

        val unchanged = (track.id == lastTrackId && isPlaying == lastNotifIsPlaying && routeBadge == lastNotifRoute)
        if (unchanged) return
        lastTrackId = track.id
        lastNotifIsPlaying = isPlaying
        lastNotifRoute = routeBadge

        val quality = formatShortBadge(track.format, track.sampleRateHz, track.bitDepth, track.dsdRateHz)
        val art = if (track.artworkPath == cachedArtworkPath) {
            cachedArtworkBitmap
        } else {
            cachedArtworkPath = track.artworkPath
            val decoded = track.artworkPath?.let { path ->
                runCatching {
                    val opts = BitmapFactory.Options().apply { inSampleSize = 2 }
                    BitmapFactory.decodeFile(path, opts)
                }.getOrNull()
            }
            cachedArtworkBitmap = decoded
            decoded
        }

        val metaBuilder = MediaMetadataCompat.Builder()
            .putString(MediaMetadataCompat.METADATA_KEY_TITLE, track.title)
            .putString(MediaMetadataCompat.METADATA_KEY_ARTIST, "${track.artist} • $quality")
            .putString(MediaMetadataCompat.METADATA_KEY_ALBUM, "${track.album} ($routeBadge)")
            .putLong(MediaMetadataCompat.METADATA_KEY_DURATION, track.durationMs)
        if (art != null) {
            metaBuilder.putBitmap(MediaMetadataCompat.METADATA_KEY_ALBUM_ART, art)
        }
        mediaSession.setMetadata(metaBuilder.build())

        val notif = buildNotification(track, isPlaying, quality, routeBadge, art)
        if (isPlaying) {
            startForeground(NOTIFICATION_ID, notif)
        } else {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.notify(NOTIFICATION_ID, notif)
            stopForeground(STOP_FOREGROUND_DETACH)
        }
    }

    private fun buildNotification(
        track: PlayableTrack,
        isPlaying: Boolean,
        qualityBadge: String,
        routeBadge: String,
        art: android.graphics.Bitmap?
    ): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val prevPi = servicePendingIntent(ACTION_PREV, 1)
        val playPausePi = servicePendingIntent(ACTION_PLAY_PAUSE, 2)
        val nextPi = servicePendingIntent(ACTION_NEXT, 3)
        val darkSwipePi = PendingIntent.getActivity(
            this,
            4,
            Intent(this, com.auradac.player.ScreenOffGestureActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setContentTitle(track.title)
            .setContentText("${track.artist}  ·  $qualityBadge  ·  $routeBadge")
            .setSubText(track.format.label)
            .setContentIntent(openIntent)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setOnlyAlertOnce(true)
            .setOngoing(isPlaying)
            .addAction(android.R.drawable.ic_media_previous, "Previous", prevPi)
            .addAction(
                if (isPlaying) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play,
                if (isPlaying) "Pause" else "Play",
                playPausePi
            )
            .addAction(android.R.drawable.ic_media_next, "Next", nextPi)
            .addAction(android.R.drawable.ic_lock_idle_lock, "Dark Swipe", darkSwipePi)
            .setStyle(
                MediaStyle()
                    .setMediaSession(mediaSession.sessionToken)
                    .setShowActionsInCompactView(0, 1, 2)
            )
        if (art != null) {
            builder.setLargeIcon(art)
        }
        return builder.build()
    }

    private fun servicePendingIntent(action: String, reqCode: Int): PendingIntent =
        PendingIntent.getService(
            this,
            reqCode,
            Intent(this, PlaybackService::class.java).setAction(action),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            "GramoFi Playback",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Hi-Res audio playback controls and active DAC output status"
            setShowBadge(false)
        }
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.createNotificationChannel(channel)
    }

    override fun onDestroy() {
        releaseWakeLock()
        focusRequest?.let { audioManager.abandonAudioFocusRequest(it) }
        runCatching { unregisterReceiver(noisyReceiver) }
        mediaSession.isActive = false
        mediaSession.release()
        super.onDestroy()
    }
}

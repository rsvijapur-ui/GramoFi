package com.auradac.player.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Build
import android.os.Process
import com.auradac.player.audio.dac.UsbDacManager
import com.auradac.player.audio.decoder.DecodedAudioChunk
import com.auradac.player.audio.decoder.DecoderFactory
import com.auradac.player.audio.decoder.HiResAudioDecoder
import com.auradac.player.audio.dsp.AudioDspProcessor
import com.auradac.player.audio.dsp.HiResUpsampler
import com.auradac.player.audio.model.AudioFormatType
import com.auradac.player.audio.model.BitDepthPreference
import com.auradac.player.audio.model.DspSettings
import com.auradac.player.audio.model.MeterLevels
import com.auradac.player.audio.model.OutputRouteMode
import com.auradac.player.audio.model.SampleRatePolicy
import com.auradac.player.audio.model.SignalPathInfo
import com.auradac.player.audio.model.VolumeControlMode
import com.auradac.player.audio.model.formatDsdLabel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

data class PlayableTrack(
    val id: Long,
    val uri: String,
    val title: String,
    val artist: String,
    val album: String,
    val format: AudioFormatType,
    val sampleRateHz: Int,
    val bitDepth: Int,
    val dsdRateHz: Int,
    val durationMs: Long,
    val artworkPath: String? = null,
    val replayGainTrackDb: Float? = null,
    val replayGainAlbumDb: Float? = null
)

/**
 * Continuous, sample-accurate gapless Hi-Res AudioTrack playback engine.
 * - Pre-opens the next track for zero-gap chaining when format/rate match.
 * - Supports Bit-Perfect USB DAC output (Android 14+ MIXER_BEHAVIOR_BIT_PERFECT) and DoP.
 * - Configurable buffer profiles (2x..8x), sample rate policy, and bit depth preference.
 * - Anti-pop cosine fade-in ramps + 64-bit DSP + DC blocker + soft-knee limiter against distortion.
 */
class AuraAudioEngine(
    private val context: Context,
    private val dacManager: UsbDacManager,
    private val onRequestNextTrack: () -> PlayableTrack?,
    private val onTrackTransitioned: (PlayableTrack) -> Unit,
    private val onPlaybackCompleted: () -> Unit,
    private val onError: (String) -> Unit
) {
    private val dsp = AudioDspProcessor()
    private val upsampler = HiResUpsampler()
    private var upsampleBuffer: FloatArray? = null
    private val audioAttributes: AudioAttributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_MEDIA)
        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
        .build()

    @Volatile private var dspSettings: DspSettings = DspSettings()
    @Volatile var currentTrack: PlayableTrack? = null
        private set
    @Volatile private var preloadedNextTrack: PlayableTrack? = null
    @Volatile private var preloadedNextDecoder: HiResAudioDecoder? = null
    @Volatile private var pendingSeekMs: Long = -1L
    @Volatile private var forceReconfigureTrack: Boolean = false
    @Volatile private var pendingFadeIn: Boolean = true

    private val isPlayingFlag = AtomicBoolean(false)
    private val isStoppedFlag = AtomicBoolean(true)
    private val trackEpoch = AtomicLong(0L)
    private var playbackThread: Thread? = null

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private val _positionMs = MutableStateFlow(0L)
    val positionMs: StateFlow<Long> = _positionMs.asStateFlow()

    private val _signalPath = MutableStateFlow(SignalPathInfo())
    val signalPath: StateFlow<SignalPathInfo> = _signalPath.asStateFlow()

    private val _meters = MutableStateFlow(MeterLevels())
    val meters: StateFlow<MeterLevels> = _meters.asStateFlow()

    private var activeTrack: AudioTrack? = null
    private var activeRateHz: Int = 0
    private var activeEncoding: Int = AudioFormat.ENCODING_PCM_16BIT
    private var activeOutputBits: Int = 16
    private var activeBufferLatencyMs: Int = 0
    private var activeIsBitPerfect: Boolean = false
    private var activeIsDop: Boolean = false

    fun updateDspSettings(newSettings: DspSettings) {
        val prev = dspSettings
        dspSettings = newSettings
        if (prev.bitPerfectMode != newSettings.bitPerfectMode ||
            prev.enabled != newSettings.enabled ||
            prev.dopEnabled != newSettings.dopEnabled ||
            prev.dsdTargetSampleRate != newSettings.dsdTargetSampleRate ||
            prev.bufferProfile != newSettings.bufferProfile ||
            prev.sampleRatePolicy != newSettings.sampleRatePolicy ||
            prev.bitDepthPreference != newSettings.bitDepthPreference ||
            prev.performanceMode != newSettings.performanceMode ||
            prev.dacFullPowerEnabled != newSettings.dacFullPowerEnabled ||
            prev.hiResUpsampleEnabled != newSettings.hiResUpsampleEnabled ||
            prev.hiResUpsampleTargetHz != newSettings.hiResUpsampleTargetHz ||
            prev.usbHighPriorityEnabled != newSettings.usbHighPriorityEnabled ||
            needsDspPipeline(prev) != needsDspPipeline(newSettings)
        ) {
            forceReconfigureTrack = true
            clearPreloadedNext()
        }
        currentTrack?.let { updateSignalPath(it, activeRateHz, activeOutputBits, activeIsBitPerfect, activeIsDop) }
    }

    fun onAudioDeviceChanged() {
        forceReconfigureTrack = true
        currentTrack?.let { updateSignalPath(it, activeRateHz, activeOutputBits, activeIsBitPerfect, activeIsDop) }
    }

    fun resetClipCounter() {
        dsp.resetClipCounter()
    }

    fun playTrack(track: PlayableTrack, startPositionMs: Long = 0L) {
        currentTrack = track
        pendingSeekMs = startPositionMs
        pendingFadeIn = true
        clearPreloadedNext()
        trackEpoch.incrementAndGet()
        isPlayingFlag.set(true)
        isStoppedFlag.set(false)
        _isPlaying.value = true
        _positionMs.value = startPositionMs
        ensureThreadRunning()
    }

    fun pause() {
        isPlayingFlag.set(false)
        _isPlaying.value = false
        runCatching { activeTrack?.pause() }
    }

    fun resume() {
        if (currentTrack == null) return
        pendingFadeIn = true
        isPlayingFlag.set(true)
        isStoppedFlag.set(false)
        _isPlaying.value = true
        runCatching { activeTrack?.play() }
        ensureThreadRunning()
    }

    fun stop() {
        isPlayingFlag.set(false)
        isStoppedFlag.set(true)
        _isPlaying.value = false
        trackEpoch.incrementAndGet()
        clearPreloadedNext()
        _meters.value = MeterLevels()
        releaseAudioTrack()
    }

    fun seekTo(positionMs: Long) {
        val dur = currentTrack?.durationMs ?: 0L
        val clamped = if (dur > 0L) positionMs.coerceIn(0L, dur) else positionMs.coerceAtLeast(0L)
        pendingSeekMs = clamped
        pendingFadeIn = true
        _positionMs.value = clamped
    }

    fun invalidateNextPreload() {
        clearPreloadedNext()
    }

    private fun clearPreloadedNext() {
        val dec = preloadedNextDecoder
        preloadedNextDecoder = null
        preloadedNextTrack = null
        runCatching { dec?.close() }
    }

    @Synchronized
    private fun ensureThreadRunning() {
        if (playbackThread?.isAlive == true) return
        playbackThread = Thread({ runPlaybackLoop() }, "GramoFi-AudioThread").apply {
            priority = Thread.MAX_PRIORITY
            start()
        }
    }

    private fun needsDspPipeline(settings: DspSettings): Boolean =
        settings.enabled ||
            settings.volumeMode == VolumeControlMode.PRECISION_DSP ||
            settings.isMuted ||
            settings.maxVolumeLimitPercent < 100 ||
            settings.subBassGuardEnabled ||
            settings.subSonicFreqHz > 0 ||
            settings.ultrasonicFilterEnabled ||
            settings.loudnessContourEnabled ||
            settings.nightDrcEnabled ||
            settings.vocalFocusEnabled ||
            settings.vinylWarmthEnabled ||
            kotlin.math.abs(settings.tiltEqDb) > 0.05f ||
            settings.transientPunchPercent > 0 ||
            settings.bassHarmonicsPercent > 0 ||
            settings.roomAmbienceMode != com.auradac.player.audio.model.RoomAmbienceMode.OFF ||
            kotlin.math.abs(settings.midGainDb) > 0.05f ||
            kotlin.math.abs(settings.sideGainDb) > 0.05f ||
            settings.channelDelayUs != 0 ||
            settings.polarityMode != com.auradac.player.audio.model.PolarityMode.NORMAL ||
            settings.channelRouteMode != com.auradac.player.audio.model.ChannelRouteMode.STEREO ||
            settings.punchModeEnabled ||
            settings.clarityModeEnabled ||
            settings.stereoWidthPercent != 100 ||
            settings.digitalFilterMode != com.auradac.player.audio.model.DigitalFilterMode.LINEAR_FAST ||
            settings.gainStageMode != com.auradac.player.audio.model.GainStageMode.STANDARD ||
            settings.tubeWarmthPercent > 0 ||
            settings.sibilanceGuardEnabled ||
            settings.harmonicAirEnabled ||
            settings.dacFullPowerEnabled ||
            settings.spatialMode != com.auradac.player.audio.model.SpatialAudioMode.OFF ||
            settings.hiResUpsampleEnabled ||
            settings.deClipperEnabled ||
            settings.exciterPercent > 0 ||
            settings.haasDepthPercent > 0 ||
            settings.boxCutEnabled ||
            settings.dynamicBassPercent > 0 ||
            settings.safeHearingDb != 0 ||
            settings.crossfeedEnabled ||
            settings.detailRestorePercent > 0 ||
            settings.binauralFocusEnabled ||
            (settings.btUpscaleMode == com.auradac.player.audio.model.BtUpscaleMode.AUTO && dacManager.dacInfo.value.isBluetoothConnected) ||
            (settings.btUpscaleMode != com.auradac.player.audio.model.BtUpscaleMode.OFF && settings.btUpscaleMode != com.auradac.player.audio.model.BtUpscaleMode.AUTO) ||
            settings.phaseInvert ||
            settings.swapChannels ||
            settings.monoSum

    private fun openDecoderFor(track: PlayableTrack): HiResAudioDecoder {
        val settings = dspSettings
        val dacInfo = dacManager.dacInfo.value
        val strictBitPerfect = settings.bitPerfectMode && !needsDspPipeline(settings)
        val canDoDop = strictBitPerfect && settings.dopEnabled &&
            track.format.isDsd && (dacInfo.supportsDop || dacInfo.connected)
        return DecoderFactory.open(
            context = context,
            uriString = track.uri,
            format = track.format,
            knownBitDepth = track.bitDepth.coerceAtLeast(16),
            preserveRawPcm = strictBitPerfect,
            useDopForDsd = canDoDop,
            dsdTargetPcmRateHz = settings.dsdTargetSampleRate,
            dsdGainDb = settings.dsdGainDb
        )
    }

    private fun runPlaybackLoop() {
        runCatching {
            val prio = if (dspSettings.usbHighPriorityEnabled) Process.THREAD_PRIORITY_URGENT_AUDIO else Process.THREAD_PRIORITY_AUDIO
            Process.setThreadPriority(prio)
        }

        var decoder: HiResAudioDecoder? = null
        var runningTrack: PlayableTrack? = null
        var runningEpoch = -1L
        var framesPlayed = 0L
        var lastMeterEmitMs = 0L

        try {
            while (!isStoppedFlag.get()) {
                val desiredEpoch = trackEpoch.get()
                val desiredTrack = currentTrack

                if (desiredTrack == null) {
                    Thread.sleep(25)
                    continue
                }

                if (decoder == null || runningEpoch != desiredEpoch) {
                    runCatching { decoder?.close() }
                    decoder = null
                    runningTrack = desiredTrack
                    runningEpoch = desiredEpoch
                    val startSeek = pendingSeekMs
                    pendingSeekMs = -1L

                    val opened = try {
                        openDecoderFor(desiredTrack)
                    } catch (e: Exception) {
                        onError("Failed to decode ${desiredTrack.title}: ${e.message ?: "unsupported format"}")
                        isPlayingFlag.set(false)
                        _isPlaying.value = false
                        currentTrack = null
                        continue
                    }
                    decoder = opened
                    if (startSeek > 0L) {
                        runCatching { opened.seekToMs(startSeek) }
                        framesPlayed = (startSeek * opened.sampleRateHz) / 1000L
                    } else {
                        framesPlayed = 0L
                    }
                    dsp.resetState()
                    upsampler.reset()
                    pendingFadeIn = true
                    configureAudioTrack(opened.sampleRateHz, opened.sourceBitDepth, opened.isDopOutput, desiredTrack)
                }

                if (!isPlayingFlag.get()) {
                    Thread.sleep(20)
                    continue
                }

                val seekReq = pendingSeekMs
                if (seekReq >= 0L) {
                    pendingSeekMs = -1L
                    runCatching {
                        decoder.seekToMs(seekReq)
                        activeTrack?.pause()
                        activeTrack?.flush()
                        activeTrack?.play()
                    }
                    framesPlayed = (seekReq * decoder.sampleRateHz) / 1000L
                    dsp.resetState()
                    upsampler.reset()
                    pendingFadeIn = true
                }

                if (forceReconfigureTrack) {
                    forceReconfigureTrack = false
                    runCatching {
                        val prio = if (dspSettings.usbHighPriorityEnabled) Process.THREAD_PRIORITY_URGENT_AUDIO else Process.THREAD_PRIORITY_AUDIO
                        Process.setThreadPriority(prio)
                    }
                    val posNow = _positionMs.value
                    val rt = runningTrack
                    if (rt != null && (rt.format.isDsd || rt.format == AudioFormatType.WAV || rt.format == AudioFormatType.AIFF)) {
                        runCatching { decoder.close() }
                        decoder = openDecoderFor(rt)
                        runCatching { decoder.seekToMs(posNow) }
                        framesPlayed = (posNow * decoder.sampleRateHz) / 1000L
                    }
                    upsampler.reset()
                    configureAudioTrack(decoder.sampleRateHz, decoder.sourceBitDepth, decoder.isDopOutput, rt)
                    pendingFadeIn = true
                }

                val chunkFrames = if (decoder.sampleRateHz >= 88200 || decoder.isDopOutput) 2048 else 1024
                val chunk = decoder.readFrames(chunkFrames)
                if (chunk == null) {
                    val next = if (dspSettings.gaplessEnabled) {
                        preloadedNextTrack ?: onRequestNextTrack()
                    } else {
                        onRequestNextTrack()
                    }

                    if (next == null) {
                        clearPreloadedNext()
                        runCatching { decoder.close() }
                        decoder = null
                        runningTrack = null
                        isPlayingFlag.set(false)
                        _isPlaying.value = false
                        _meters.value = MeterLevels()
                        onPlaybackCompleted()
                        continue
                    }

                    val nextDec = if (preloadedNextTrack?.id == next.id && preloadedNextDecoder != null) {
                        val d = preloadedNextDecoder!!
                        preloadedNextDecoder = null
                        preloadedNextTrack = null
                        d
                    } else {
                        clearPreloadedNext()
                        runCatching { openDecoderFor(next) }.getOrNull()
                    }

                    runCatching { decoder.close() }
                    if (nextDec == null) {
                        onError("Could not open next track: ${next.title}")
                        decoder = null
                        runningTrack = null
                        continue
                    }

                    val desiredNextRate = resolveTargetRate(nextDec.sampleRateHz, dspSettings, nextDec.isDopOutput)
                    val sameFormat = (desiredNextRate == activeRateHz && nextDec.isDopOutput == activeIsDop)
                    decoder = nextDec
                    runningTrack = next
                    currentTrack = next
                    framesPlayed = 0L
                    upsampler.reset()
                    onTrackTransitioned(next)

                    if (!sameFormat) {
                        pendingFadeIn = true
                        configureAudioTrack(nextDec.sampleRateHz, nextDec.sourceBitDepth, nextDec.isDopOutput, next)
                    } else {
                        updateSignalPath(next, activeRateHz, activeOutputBits, activeIsBitPerfect, activeIsDop)
                    }
                    continue
                }

                val curTrack = runningTrack
                if (dspSettings.gaplessEnabled && curTrack != null && curTrack.durationMs > 4000L && preloadedNextDecoder == null) {
                    val curPosMs = (framesPlayed * 1000L) / decoder.sampleRateHz.coerceAtLeast(1)
                    if (curTrack.durationMs - curPosMs in 500L..3500L) {
                        val candidate = onRequestNextTrack()
                        if (candidate != null && candidate.id != curTrack.id) {
                            runCatching {
                                preloadedNextDecoder = openDecoderFor(candidate)
                                preloadedNextTrack = candidate
                            }
                        }
                    }
                }

                val settings = dspSettings
                val bypassDsp = chunk.isDop || (settings.bitPerfectMode && !needsDspPipeline(settings))

                val outSamples: FloatArray
                val outFrames: Int
                val outRateHz: Int
                if (!bypassDsp && !chunk.isDop && activeRateHz > chunk.sampleRateHz) {
                    val (upBuf, upCount) = upsampler.process(
                        input = chunk.floatSamples,
                        inFrames = chunk.frames,
                        inRateHz = chunk.sampleRateHz,
                        outRateHz = activeRateHz,
                        outBuffer = upsampleBuffer
                    )
                    upsampleBuffer = upBuf
                    outSamples = upBuf
                    outFrames = upCount
                    outRateHz = activeRateHz
                } else {
                    outSamples = chunk.floatSamples
                    outFrames = chunk.frames
                    outRateHz = chunk.sampleRateHz
                }

                if (pendingFadeIn) {
                    pendingFadeIn = false
                    if (!bypassDsp && settings.antiPopRampEnabled) {
                        val rampFrames = (outRateHz * 0.005).toInt().coerceIn(32, 1024)
                        dsp.applyFadeInRamp(outSamples, outFrames, rampFrames)
                    }
                }

                dsp.processBlock(
                    samples = outSamples,
                    frames = outFrames,
                    sampleRateHz = outRateHz,
                    settings = settings,
                    bypassDsp = bypassDsp,
                    replayGainTrackDb = runningTrack?.replayGainTrackDb,
                    replayGainAlbumDb = runningTrack?.replayGainAlbumDb,
                    isBluetoothOutput = dacManager.dacInfo.value.isBluetoothConnected
                )

                writeChunkToTrack(chunk, outSamples, outFrames, bypassDsp, settings.ditherEnabled)

                // IMPORTANT: Always track SOURCE decoder frames so position & seek stay 100% accurate!
                framesPlayed += chunk.frames
                val posMs = (framesPlayed * 1000L) / decoder.sampleRateHz.coerceAtLeast(1)
                _positionMs.value = posMs

                val now = System.currentTimeMillis()
                if (now - lastMeterEmitMs >= 20L) {
                    lastMeterEmitMs = now
                    _meters.value = dsp.latestMeters
                    val ur = runCatching { activeTrack?.underrunCount ?: 0 }.getOrDefault(0)
                    if (ur != _signalPath.value.underrunCount) {
                        _signalPath.value = _signalPath.value.copy(underrunCount = ur)
                    }
                }
            }
        } finally {
            runCatching { decoder?.close() }
            clearPreloadedNext()
            releaseAudioTrack()
        }
    }

    private fun writeChunkToTrack(
        chunk: DecodedAudioChunk,
        samples: FloatArray,
        frames: Int,
        bypassDsp: Boolean,
        dither: Boolean
    ) {
        val track = activeTrack ?: return
        if (bypassDsp && chunk.rawIntPcm != null) {
            if ((activeEncoding == AudioFormat.ENCODING_PCM_24BIT_PACKED && chunk.rawIntBitDepth == 24) ||
                (activeEncoding == AudioFormat.ENCODING_PCM_16BIT && chunk.rawIntBitDepth == 16) ||
                (activeEncoding == AudioFormat.ENCODING_PCM_32BIT && chunk.rawIntBitDepth == 32)
            ) {
                track.write(chunk.rawIntPcm, 0, chunk.rawIntPcm.size)
                return
            }
        }

        val activeDitherMode = if (!dither || chunk.isDop) {
            com.auradac.player.audio.model.DitherMode.OFF
        } else {
            dspSettings.ditherMode
        }

        when (activeEncoding) {
            AudioFormat.ENCODING_PCM_FLOAT -> {
                track.write(samples, 0, frames * 2, AudioTrack.WRITE_BLOCKING)
            }
            AudioFormat.ENCODING_PCM_32BIT -> {
                val pcm32 = dsp.floatToPcm32(samples, frames, activeDitherMode)
                track.write(pcm32, 0, pcm32.size)
            }
            AudioFormat.ENCODING_PCM_24BIT_PACKED -> {
                val pcm24 = dsp.floatToPcm24(samples, frames, activeDitherMode)
                track.write(pcm24, 0, pcm24.size)
            }
            else -> {
                val pcm16 = dsp.floatToPcm16(samples, frames, activeDitherMode)
                track.write(pcm16, 0, pcm16.size)
            }
        }
    }

    private fun resolveTargetRate(sourceRateHz: Int, settings: DspSettings, isDop: Boolean): Int {
        if (isDop) return sourceRateHz.coerceIn(8000, 384000)
        if (settings.bitPerfectMode && !needsDspPipeline(settings)) {
            return sourceRateHz.coerceIn(8000, 384000)
        }
        val dacMax = dacManager.dacInfo.value.supportedSampleRates.maxOrNull() ?: 96000
        return when (settings.sampleRatePolicy) {
            SampleRatePolicy.NATIVE_MATCH -> {
                if (settings.hiResUpsampleEnabled && sourceRateHz in 8000..48000) {
                    val requested = when (settings.hiResUpsampleTargetHz) {
                        96000 -> 96000
                        192000 -> 192000
                        else -> sourceRateHz * 2 // Auto integer 2x: 44.1 -> 88.2, 48 -> 96 kHz
                    }
                    // On USB DAC, cap at DAC max; on internal phone mixer, cap at 192 kHz (fallback handles rejection)
                    val cap = if (dacManager.dacInfo.value.connected) dacMax.coerceAtLeast(96000) else 192000
                    minOf(requested, cap).coerceAtLeast(sourceRateHz)
                } else {
                    sourceRateHz
                }
            }
            SampleRatePolicy.INTEGER_2X -> {
                val doubled = sourceRateHz * 2
                if (doubled <= dacMax) doubled else sourceRateHz
            }
            SampleRatePolicy.MAX_DAC_RATE -> maxOf(sourceRateHz, dacMax).coerceAtMost(384000)
            else -> settings.sampleRatePolicy.fixedRateHz
        }.coerceIn(8000, 384000)
    }

    private fun resolvePreferredEncoding(sourceBits: Int, settings: DspSettings, isDop: Boolean, wantBitPerfect: Boolean): Int {
        if (isDop && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) return AudioFormat.ENCODING_PCM_24BIT_PACKED
        // In DSP mode (including Full Power / Spatial / EQ), 32-bit IEEE Float gives 152 dB dynamic range & zero quantization grit
        if (!wantBitPerfect && settings.bitDepthPreference != BitDepthPreference.PCM_16) {
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && settings.bitDepthPreference == BitDepthPreference.PCM_32_FLOAT) {
                AudioFormat.ENCODING_PCM_32BIT
            } else {
                AudioFormat.ENCODING_PCM_FLOAT
            }
        }
        return when (settings.bitDepthPreference) {
            BitDepthPreference.PCM_16 -> AudioFormat.ENCODING_PCM_16BIT
            BitDepthPreference.PCM_24 -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                AudioFormat.ENCODING_PCM_24BIT_PACKED
            } else {
                AudioFormat.ENCODING_PCM_FLOAT
            }
            BitDepthPreference.PCM_32_FLOAT -> if (wantBitPerfect && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                AudioFormat.ENCODING_PCM_32BIT
            } else {
                AudioFormat.ENCODING_PCM_FLOAT
            }
            BitDepthPreference.AUTO_NATIVE -> when {
                sourceBits >= 24 && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> AudioFormat.ENCODING_PCM_24BIT_PACKED
                sourceBits >= 24 -> AudioFormat.ENCODING_PCM_FLOAT
                !wantBitPerfect -> AudioFormat.ENCODING_PCM_FLOAT
                else -> AudioFormat.ENCODING_PCM_16BIT
            }
        }
    }

    private fun resolvePerformanceMode(settings: DspSettings): Int = when {
        settings.dacFullPowerEnabled -> AudioTrack.PERFORMANCE_MODE_LOW_LATENCY
        settings.performanceMode == com.auradac.player.audio.model.DacPerformanceMode.LOW_LATENCY -> AudioTrack.PERFORMANCE_MODE_LOW_LATENCY
        settings.performanceMode == com.auradac.player.audio.model.DacPerformanceMode.POWER_SAVING -> AudioTrack.PERFORMANCE_MODE_POWER_SAVING
        else -> AudioTrack.PERFORMANCE_MODE_NONE
    }

    private fun configureAudioTrack(
        sourceRateHz: Int,
        sourceBits: Int,
        isDop: Boolean,
        track: PlayableTrack?
    ) {
        releaseAudioTrack()
        dacManager.refreshDevices()

        val settings = dspSettings
        val wantBitPerfect = (settings.bitPerfectMode && !needsDspPipeline(settings)) || isDop
        val preferredUsb = dacManager.getPreferredUsbAudioDevice()

        var targetRate = resolveTargetRate(sourceRateHz, settings, isDop)
        var targetEncoding = resolvePreferredEncoding(sourceBits, settings, isDop, wantBitPerfect)
        var outputBits = when (targetEncoding) {
            AudioFormat.ENCODING_PCM_32BIT, AudioFormat.ENCODING_PCM_FLOAT -> 32
            AudioFormat.ENCODING_PCM_24BIT_PACKED -> 24
            else -> 16
        }
        var bitPerfectActive = false

        if (wantBitPerfect && preferredUsb != null) {
            val negotiated = dacManager.tryEngageBitPerfect(audioAttributes, targetRate, sourceBits)
            if (negotiated != null) {
                targetRate = negotiated.sampleRateHz
                targetEncoding = negotiated.encoding
                outputBits = negotiated.bitDepth
                bitPerfectActive = true
            }
        } else {
            dacManager.clearBitPerfectMixer()
        }

        val ratesToTry = listOf(targetRate, 96000, sourceRateHz.coerceIn(8000, 384000))
            .filter { it in 8000..384000 && (it <= targetRate || it == sourceRateHz) }
            .distinct()
        val encodingsToTry = listOf(
            targetEncoding,
            AudioFormat.ENCODING_PCM_FLOAT,
            AudioFormat.ENCODING_PCM_16BIT
        ).distinct()
        val desiredPerf = resolvePerformanceMode(settings)
        val perfModesToTry = listOf(desiredPerf, AudioTrack.PERFORMANCE_MODE_NONE).distinct()

        var builtTrack: AudioTrack? = null
        var finalRate = targetRate
        var finalEncoding = AudioFormat.ENCODING_PCM_16BIT
        var finalBits = 16
        var finalBufBytes = 16384
        val bufMultiplier = settings.bufferProfile.multiplier

        outer@ for (rateAttempt in ratesToTry) {
            for (enc in encodingsToTry) {
                val minBuf = AudioTrack.getMinBufferSize(rateAttempt, AudioFormat.CHANNEL_OUT_STEREO, enc)
                if (minBuf <= 0) continue
                val bufSize = maxOf(minBuf * bufMultiplier, 16384)
                for (pm in perfModesToTry) {
                    val attempt = runCatching {
                        val fmt = AudioFormat.Builder()
                            .setEncoding(enc)
                            .setSampleRate(rateAttempt)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                            .build()
                        AudioTrack.Builder()
                            .setAudioAttributes(audioAttributes)
                            .setAudioFormat(fmt)
                            .setBufferSizeInBytes(bufSize)
                            .setTransferMode(AudioTrack.MODE_STREAM)
                            .setPerformanceMode(pm)
                            .build()
                    }.getOrNull()

                    if (attempt != null && attempt.state == AudioTrack.STATE_INITIALIZED) {
                        builtTrack = attempt
                        finalRate = rateAttempt
                        finalEncoding = enc
                        finalBufBytes = bufSize
                        finalBits = when (enc) {
                            AudioFormat.ENCODING_PCM_32BIT, AudioFormat.ENCODING_PCM_FLOAT -> 32
                            AudioFormat.ENCODING_PCM_24BIT_PACKED -> 24
                            else -> 16
                        }
                        break@outer
                    } else {
                        runCatching { attempt?.release() }
                    }
                }
            }
        }

        if (builtTrack == null) {
            onError("AudioTrack could not initialize for $targetRate Hz")
            return
        }

        if (preferredUsb != null) {
            runCatching { builtTrack.preferredDevice = preferredUsb }
        }
        if (isPlayingFlag.get()) {
            builtTrack.play()
        }

        val bytesPerFrame = when (finalEncoding) {
            AudioFormat.ENCODING_PCM_32BIT, AudioFormat.ENCODING_PCM_FLOAT -> 8
            AudioFormat.ENCODING_PCM_24BIT_PACKED -> 6
            else -> 4
        }
        activeBufferLatencyMs = ((finalBufBytes.toDouble() / bytesPerFrame) * 1000.0 / finalRate.coerceAtLeast(1)).toInt()

        activeTrack = builtTrack
        activeRateHz = finalRate
        activeEncoding = finalEncoding
        activeOutputBits = finalBits
        activeIsBitPerfect = bitPerfectActive
        activeIsDop = isDop

        if (track != null) {
            updateSignalPath(track, finalRate, finalBits, bitPerfectActive, isDop)
        }
    }

    private fun updateSignalPath(
        track: PlayableTrack,
        outRate: Int,
        outBits: Int,
        isBitPerfect: Boolean,
        isDop: Boolean
    ) {
        val dac = dacManager.dacInfo.value
        val settings = dspSettings
        val dspActive = needsDspPipeline(settings) && !isDop
        val isUpsampled = !track.format.isDsd && !isBitPerfect && !isDop && outRate > track.sampleRateHz && track.sampleRateHz > 0
        val route = when {
            isBitPerfect && dac.connected -> OutputRouteMode.BIT_PERFECT
            dac.connected && settings.bitPerfectMode && !dspActive -> OutputRouteMode.DIRECT_USB
            dspActive -> OutputRouteMode.DSP_PIPELINE
            else -> OutputRouteMode.SYSTEM_AUDIO
        }
        val btUpscaleActive = !isBitPerfect && !isDop && when (settings.btUpscaleMode) {
            com.auradac.player.audio.model.BtUpscaleMode.OFF -> false
            com.auradac.player.audio.model.BtUpscaleMode.AUTO -> dac.isBluetoothConnected
            else -> true
        }
        val processing = when {
            isDop -> "DoP Native Pass-through (No DSP)"
            isBitPerfect -> "Bit-Perfect Bypass (No Resampling / No DSP)"
            dspActive -> buildString {
                if (btUpscaleActive) append("${settings.btUpscaleMode.badge} • ")
                if (isUpsampled) append("HI-RES UPSAMPLE • ")
                append(if (settings.dacFullPowerEnabled) "FULL POWER 64-bit " else "64-bit ")
                if (settings.deClipperEnabled) append("De-Clip + ")
                if (settings.enabled) append("EQ + ")
                if (settings.punchModeEnabled) append("Punch + ")
                if (settings.dynamicBassPercent > 0) append("DynBass + ")
                if (settings.exciterPercent > 0) append("Exciter + ")
                if (settings.detailRestorePercent > 0) append("Detail + ")
                if (settings.binauralFocusEnabled) append("Focus + ")
                if (settings.spatialMode == com.auradac.player.audio.model.SpatialAudioMode.SURROUND_5_1) append("5.1 + ")
                if (settings.spatialMode == com.auradac.player.audio.model.SpatialAudioMode.DOLBY_ATMOS) append("Atmos 3D* + ")
                if (settings.sibilanceGuardEnabled) append("De-Ess + ")
                if (settings.harmonicAirEnabled) append("Air + ")
                if (settings.volumeMode == VolumeControlMode.PRECISION_DSP) append("dB Vol + ")
                if (settings.softLimiterEnabled) append(if (settings.truePeakLimiterEnabled) "True-Peak" else "Soft-Limit")
                if (settings.ditherEnabled && settings.ditherMode != com.auradac.player.audio.model.DitherMode.OFF) {
                    append(" + ${settings.ditherMode.label}")
                }
            }
            track.format.isDsd -> "FIR Decimation (DSD → PCM)"
            else -> "Direct Float Path"
        }
        _signalPath.value = SignalPathInfo(
            sourceFormat = track.format.label,
            sourceRateHz = if (track.format.isDsd) track.dsdRateHz else track.sampleRateHz,
            sourceBitDepth = track.bitDepth,
            isDsd = track.format.isDsd,
            dsdRateLabel = formatDsdLabel(track.dsdRateHz),
            processingMode = processing,
            outputRoute = route,
            outputDeviceName = dac.activeAudioDeviceName,
            outputRateHz = outRate,
            outputBitDepth = outBits,
            bufferLatencyMs = activeBufferLatencyMs,
            underrunCount = runCatching { activeTrack?.underrunCount ?: 0 }.getOrDefault(0),
            isBitPerfectActive = isBitPerfect,
            isDopActive = isDop,
            isUsbDacConnected = dac.connected,
            isBluetoothConnected = dac.isBluetoothConnected,
            btUpscaleActive = btUpscaleActive,
            btUpscaleBadge = if (btUpscaleActive) settings.btUpscaleMode.badge else "",
            isResampled = !track.format.isDsd && track.sampleRateHz > 0 && outRate > 0 && outRate != track.sampleRateHz,
            antiClipActive = settings.softLimiterEnabled && !isBitPerfect && !isDop,
            isoSyncMode = dac.isoSyncMode,
            performanceModeLabel = if (settings.dacFullPowerEnabled) "Full Power" else settings.performanceMode.label
        )
    }

    private fun releaseAudioTrack() {
        val t = activeTrack
        activeTrack = null
        runCatching { t?.pause() }
        runCatching { t?.flush() }
        runCatching { t?.release() }
        dacManager.clearBitPerfectMixer()
    }
}

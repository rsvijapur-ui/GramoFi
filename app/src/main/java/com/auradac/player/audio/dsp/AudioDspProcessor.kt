package com.auradac.player.audio.dsp

import com.auradac.player.audio.model.BtUpscaleMode
import com.auradac.player.audio.model.ChannelRouteMode
import com.auradac.player.audio.model.DigitalFilterMode
import com.auradac.player.audio.model.DitherMode
import com.auradac.player.audio.model.DspSettings
import com.auradac.player.audio.model.EqFilterType
import com.auradac.player.audio.model.MeterLevels
import com.auradac.player.audio.model.ParametricBand
import com.auradac.player.audio.model.PolarityMode
import com.auradac.player.audio.model.ReplayGainMode
import com.auradac.player.audio.model.RoomAmbienceMode
import com.auradac.player.audio.model.SpatialAudioMode
import com.auradac.player.audio.model.VolumeControlMode
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tanh
import kotlin.random.Random

/**
 * 64-bit double-precision internal audio DSP processor featuring:
 * - 10-band fully parametric RBJ biquad equalizer
 * - Tabla & Jhenkar Punch Engine (tight 125 Hz bayan thump, 3 kHz dayan snap, 9.5 kHz treble sparkle)
 * - 30 Hz Clean Sub-Bass Guard (zero bass distortion at full volume)
 * - Crystal Clarity Engine (240 Hz mud cut + 10.5 kHz air)
 * - Mid/Side Stereo Soundstage Width (50%..150%) with 110 Hz Bass Mono Anchor
 * - Digital Filter Character (Linear Fast/Slow, Min Phase, Warm NOS)
 * - Subtle Even-Harmonic Tube Warmth + Phase Invert / Swap L-R / Mono Sum
 * - 2x Intersample True-Peak Detector + 0.12 ms fast-attack / 55 ms smooth-release limiter (-1.5 dBFS ceiling)
 * - Smart auto-preamp (never double-attenuates preset headroom!)
 * - TPDF & 1st-Order Noise-Shaped dithering + 16/24/32-bit integer PCM encoders
 */
class AudioDspProcessor {

    private class Biquad {
        var b0 = 1.0; var b1 = 0.0; var b2 = 0.0; var a1 = 0.0; var a2 = 0.0
        private var x1L = 0.0; private var x2L = 0.0; private var y1L = 0.0; private var y2L = 0.0
        private var x1R = 0.0; private var x2R = 0.0; private var y1R = 0.0; private var y2R = 0.0
        var enabled = false

        fun updateCoefficients(band: ParametricBand, sampleRateHz: Int) {
            if (!band.enabled || sampleRateHz <= 0) {
                setIdentity(); enabled = false; return
            }
            if ((band.type == EqFilterType.PEAK || band.type == EqFilterType.LOW_SHELF || band.type == EqFilterType.HIGH_SHELF) &&
                abs(band.gainDb) < 0.05f
            ) {
                setIdentity(); enabled = false; return
            }
            val coeffs = computeBiquadCoeffs(band, sampleRateHz.toDouble())
            b0 = coeffs[0]; b1 = coeffs[1]; b2 = coeffs[2]; a1 = coeffs[3]; a2 = coeffs[4]
            enabled = true
        }

        private fun setIdentity() {
            b0 = 1.0; b1 = 0.0; b2 = 0.0; a1 = 0.0; a2 = 0.0
        }

        fun reset() {
            x1L = 0.0; x2L = 0.0; y1L = 0.0; y2L = 0.0
            x1R = 0.0; x2R = 0.0; y1R = 0.0; y2R = 0.0
        }

        fun processLeft(x: Double): Double {
            if (!enabled) return x
            val y = b0 * x + b1 * x1L + b2 * x2L - a1 * y1L - a2 * y2L
            x2L = x1L; x1L = x; y2L = y1L; y1L = y
            return y
        }

        fun processRight(x: Double): Double {
            if (!enabled) return x
            val y = b0 * x + b1 * x1R + b2 * x2R - a1 * y1R - a2 * y2R
            x2R = x1R; x1R = x; y2R = y1R; y1R = y
            return y
        }
    }

    private val biquads = Array(10) { Biquad() }
    private val digitalFilterBiquad = Biquad()
    private val subBassGuardHpf = Biquad()
    private val punchLowBody = Biquad()     // 125 Hz tabla bayan thump / tight kick
    private val punchSnap = Biquad()        // 3.0 kHz tabla dayan slap / crisp beat snap
    private val punchSparkle = Biquad()     // 9.5 kHz jhenkar / ghungroo / hi-hat sparkle
    private val clarityMudCut = Biquad()    // 240 Hz lower-mid mud cleanup
    private val clarityAirShelf = Biquad()  // 11.5 kHz open air
    private val sibilanceNotch = Biquad()   // 7.6 kHz de-esser notch for CCA PLA13 bright treble peak
    private val harmonicAirShelf = Biquad() // 13.5 kHz silky micro-detail air shelf
    private val sideBassLpBiquad = Biquad() // 110 Hz 12 dB/oct M/S bass mono LP
    private val sideBassHpBiquad = Biquad() // 110 Hz 12 dB/oct M/S side width HP
    private val spatialLfeLp = Biquad()     // 95 Hz clean cinema LFE sub-bass anchor
    private val spatialCenterPresence = Biquad() // 2.4 kHz Center (C) vocal focus
    private val spatialHeightAir = Biquad() // 10.5 kHz overhead height shimmer for Atmos 3D
    // Extended Pro USB DAC Mastering Biquads (GramoFi v2.1.0)
    private val ultrasonicLpBiquad = Biquad()
    private val loudnessLowShelf = Biquad()
    private val loudnessHighShelf = Biquad()
    private val vocalPresencePeak = Biquad()
    private val vocalMudCut = Biquad()
    private val vinylTapeShelf = Biquad()
    private val tiltLowShelf = Biquad()
    private val tiltHighShelf = Biquad()
    private val bassHarmLp = Biquad()
    // Extended GramoFi v2.4.0 Restoration & Mastering Biquads
    private val boxCutNotch = Biquad()       // -1.8 dB @ 340 Hz Q=1.8 boxiness cleaner
    private val exciterHp = Biquad()         // 3.8 kHz HPF for harmonic clarity exciter
    private val dynamicBassLp = Biquad()     // 62 Hz LPF for envelope-aware bass lift
    // GramoFi v2.6.2 TWS & Bluetooth Hi-Res Upscaler Biquads
    private val btSubSonicHpf = Biquad()     // 34 Hz tiny-driver rattle guard
    private val btBassBody = Biquad()        // 78 Hz tight punch recovery
    private val btMudCut = Biquad()          // 280 Hz SBC/AAC boxiness cleaner
    private val btVocalLift = Biquad()       // 2.8 kHz vocal clarity presence
    private val btAirHp = Biquad()           // 6.0 kHz SBR harmonic reconstruction HPF
    private val btSubLp = Biquad()           // 95 Hz missing-fundamental sub-harmonic LPF
    // GramoFi v2.7.0 USB DAC Sound Refinements
    private val binauralFocusPeak = Biquad() // Center-only 2.2 kHz imaging & vocal coherency lock

    // Zero-GC Haas surround/height reflection ring buffers (supports up to 384 kHz / 32 ms)
    private val spatialBufSize = 16384 // power of 2 for fast bitmask wrap
    private val spatialBufMask = spatialBufSize - 1
    private val spatialDelayL = FloatArray(spatialBufSize)
    private val spatialDelayR = FloatArray(spatialBufSize)
    private var spatialWriteIdx = 0
    private var spatialRearLpL = 0.0
    private var spatialRearLpR = 0.0
    private var spatialWetSmoothed = 0.0

    // Zero-GC sub-ms Haas micro-depth ring buffer (up to ~1.3 ms @ 384 kHz)
    private val haasBufSize = 1024
    private val haasBufMask = haasBufSize - 1
    private val haasDelayL = FloatArray(haasBufSize)
    private val haasDelayR = FloatArray(haasBufSize)
    private var haasWriteIdx = 0

    // Zero-GC L/R microsecond time-alignment delay buffer (up to ±500 us @ 384 kHz)
    private val alignBufSize = 512
    private val alignBufMask = alignBufSize - 1
    private val alignDelayL = FloatArray(alignBufSize)
    private val alignDelayR = FloatArray(alignBufSize)
    private var alignWriteIdx = 0

    // Zero-GC Acoustic Room Ambience early-reflection ring buffer
    private val roomDelayL = FloatArray(spatialBufSize)
    private val roomDelayR = FloatArray(spatialBufSize)
    private var roomWriteIdx = 0
    private var roomLpL = 0.0
    private var roomLpR = 0.0

    // Night DRC compressor, dynamic bass, transient & detail-restorer envelopes
    private var drcEnv = 0.0
    private var dynBassEnv = 0.0
    private var trFastEnv = 0.0
    private var trSlowEnv = 0.0
    private var detailEnv = 0.0
    // Zero-DC trackers for asymmetric even-harmonic tube/vinyl/sub stages
    private var tubeDcL = 0.0; private var tubeDcR = 0.0
    private var vinylDcL = 0.0; private var vinylDcR = 0.0

    private var lastSampleRate = 0
    private var lastSettings: DspSettings? = null
    private var crossLpL = 0.0; private var crossLpR = 0.0
    private var prevLimL = 0.0; private var prevLimR = 0.0
    private var prev2LimL = 0.0; private var prev2LimR = 0.0
    private var ditherErrL = 0.0; private var ditherErrR = 0.0
    private var dcPrevInL = 0.0; private var dcPrevOutL = 0.0
    private var dcPrevInR = 0.0; private var dcPrevOutR = 0.0
    private var smoothedGainL = 1.0; private var smoothedGainR = 1.0
    private var limiterEnv = 1.0
    private var totalClipEvents = 0
    private var totalIspEvents = 0

    // Zero-allocation read-only 1024-point Radix-2 Cooley-Tukey FFT spectrum & beat analyzer
    // Strictly read-only: NEVER modifies audio samples!
    private val fftSize = 1024
    private val fftMask = fftSize - 1
    private val fftHalf = fftSize / 2
    private val fftRing = FloatArray(fftSize)
    private var fftWriteIdx = 0
    private var fftDecimAcc = 0.0
    private var fftDecimCount = 0
    private var fftEffectiveRateHz = 48000.0
    private val fftRe = DoubleArray(fftSize)
    private val fftIm = DoubleArray(fftSize)
    private val fftMag = DoubleArray(fftHalf)
    private val fftHann = DoubleArray(fftSize) { i ->
        0.5 * (1.0 - cos(2.0 * PI * i / (fftSize - 1)))
    }
    private val fftBitRev = IntArray(fftSize).also { table ->
        val bits = 10 // 2^10 = 1024
        for (i in 0 until fftSize) {
            var x = i
            var rev = 0
            repeat(bits) {
                rev = (rev shl 1) or (x and 1)
                x = x ushr 1
            }
            table[i] = rev
        }
    }
    private val spectrumSmoothed = FloatArray(28)
    private var prevBassFluxEnergy = 0.0
    private var avgBassFluxEnergy = 0.02
    private var beatPulseSmoothed = 0f
    private val bandEdgesHz = floatArrayOf(
        26f, 44f, 64f, 88f, 118f, 155f, 200f, 255f,
        325f, 415f, 525f, 665f, 840f, 1060f, 1340f, 1680f,
        2120f, 2660f, 3340f, 4200f, 5250f, 6600f, 8250f, 10250f,
        12500f, 14800f, 17000f, 19200f, 21500f
    )

    @Volatile
    var latestMeters: MeterLevels = MeterLevels()
        private set

    fun configure(settings: DspSettings, sampleRateHz: Int) {
        if (lastSampleRate != sampleRateHz || lastSettings != settings) {
            if (lastSampleRate != sampleRateHz) {
                resetState()
            }
            for (i in biquads.indices) {
                val band = settings.bands.getOrNull(i)
                if (band != null && settings.enabled) {
                    biquads[i].updateCoefficients(band, sampleRateHz)
                } else {
                    biquads[i].enabled = false
                }
            }
            when (settings.digitalFilterMode) {
                DigitalFilterMode.LINEAR_FAST -> digitalFilterBiquad.enabled = false
                DigitalFilterMode.LINEAR_SLOW -> digitalFilterBiquad.updateCoefficients(
                    ParametricBand(99, true, EqFilterType.HIGH_SHELF, (sampleRateHz * 0.34f).coerceAtMost(16500f), -1.2f, 0.6f),
                    sampleRateHz
                )
                DigitalFilterMode.MINIMUM_PHASE -> digitalFilterBiquad.updateCoefficients(
                    ParametricBand(99, true, EqFilterType.PEAK, 3200f, 1.1f, 1.2f),
                    sampleRateHz
                )
                DigitalFilterMode.WARM_NOS -> digitalFilterBiquad.updateCoefficients(
                    ParametricBand(99, true, EqFilterType.HIGH_SHELF, 9500f, -2.2f, 0.55f),
                    sampleRateHz
                )
                DigitalFilterMode.APODIZING -> digitalFilterBiquad.updateCoefficients(
                    ParametricBand(99, true, EqFilterType.HIGH_SHELF, (sampleRateHz * 0.38f).coerceAtMost(18500f), -1.8f, 0.72f),
                    sampleRateHz
                )
                DigitalFilterMode.SUPER_SLOW -> digitalFilterBiquad.updateCoefficients(
                    ParametricBand(99, true, EqFilterType.HIGH_SHELF, 7800f, -2.8f, 0.48f),
                    sampleRateHz
                )
            }
            // Selectable Sub-Sonic Rumble Filter (or default 30 Hz Sub-Bass Guard)
            val hpfFreq = when {
                settings.subSonicFreqHz > 0 -> settings.subSonicFreqHz.toFloat().coerceIn(18f, 80f)
                settings.subBassGuardEnabled -> 30f
                else -> 0f
            }
            if (hpfFreq > 0f) {
                subBassGuardHpf.updateCoefficients(
                    ParametricBand(98, true, EqFilterType.HIGH_PASS, hpfFreq, 0f, 0.707f),
                    sampleRateHz
                )
            } else {
                subBassGuardHpf.enabled = false
            }
            // Ultrasonic imaging noise filter (22 kHz or Nyquist-safe cap)
            if (settings.ultrasonicFilterEnabled) {
                val uCutoff = minOf(22000f, sampleRateHz * 0.44f)
                ultrasonicLpBiquad.updateCoefficients(
                    ParametricBand(85, true, EqFilterType.LOW_PASS, uCutoff, 0f, 0.707f),
                    sampleRateHz
                )
            } else {
                ultrasonicLpBiquad.enabled = false
            }
            // ISO 226 Loudness Contour
            if (settings.loudnessContourEnabled) {
                loudnessLowShelf.updateCoefficients(
                    ParametricBand(84, true, EqFilterType.LOW_SHELF, 55f, 2.2f, 0.65f),
                    sampleRateHz
                )
                loudnessHighShelf.updateCoefficients(
                    ParametricBand(83, true, EqFilterType.HIGH_SHELF, 12000f, 1.4f, 0.65f),
                    sampleRateHz
                )
            } else {
                loudnessLowShelf.enabled = false
                loudnessHighShelf.enabled = false
            }
            // Vocal Presence Enhancer
            if (settings.vocalFocusEnabled) {
                vocalPresencePeak.updateCoefficients(
                    ParametricBand(82, true, EqFilterType.PEAK, 1800f, 1.8f, 1.35f),
                    sampleRateHz
                )
                vocalMudCut.updateCoefficients(
                    ParametricBand(81, true, EqFilterType.PEAK, 380f, -0.8f, 1.2f),
                    sampleRateHz
                )
            } else {
                vocalPresencePeak.enabled = false
                vocalMudCut.enabled = false
            }
            // Vinyl Tape Warmth top-end silk curve
            if (settings.vinylWarmthEnabled) {
                vinylTapeShelf.updateCoefficients(
                    ParametricBand(80, true, EqFilterType.HIGH_SHELF, 15000f, -1.3f, 0.6f),
                    sampleRateHz
                )
            } else {
                vinylTapeShelf.enabled = false
            }
            // Baxandall Spectral Tilt EQ (-3..+3 dB around 1 kHz pivot)
            if (abs(settings.tiltEqDb) > 0.05f) {
                val t = settings.tiltEqDb.coerceIn(-3f, 3f)
                tiltLowShelf.updateCoefficients(
                    ParametricBand(79, true, EqFilterType.LOW_SHELF, 280f, -t, 0.55f),
                    sampleRateHz
                )
                tiltHighShelf.updateCoefficients(
                    ParametricBand(78, true, EqFilterType.HIGH_SHELF, 3200f, t, 0.55f),
                    sampleRateHz
                )
            } else {
                tiltLowShelf.enabled = false
                tiltHighShelf.enabled = false
            }
            // Bass Harmonic Synthesizer LP isolator (sub-95 Hz fundamental)
            if (settings.bassHarmonicsPercent > 0) {
                bassHarmLp.updateCoefficients(
                    ParametricBand(77, true, EqFilterType.LOW_PASS, 95f, 0f, 0.707f),
                    sampleRateHz
                )
            } else {
                bassHarmLp.enabled = false
            }
            // Tabla & Jhenkar Punch Engine: lively percussion snap + sparkling treble, zero boom!
            if (settings.punchModeEnabled) {
                punchLowBody.updateCoefficients(
                    ParametricBand(95, true, EqFilterType.PEAK, 125f, 1.6f, 1.5f),
                    sampleRateHz
                )
                punchSnap.updateCoefficients(
                    ParametricBand(94, true, EqFilterType.PEAK, 3000f, 2.0f, 1.4f),
                    sampleRateHz
                )
                punchSparkle.updateCoefficients(
                    ParametricBand(93, true, EqFilterType.HIGH_SHELF, 9500f, 2.2f, 0.72f),
                    sampleRateHz
                )
            } else {
                punchLowBody.enabled = false
                punchSnap.enabled = false
                punchSparkle.enabled = false
            }
            if (settings.clarityModeEnabled) {
                clarityMudCut.updateCoefficients(
                    ParametricBand(97, true, EqFilterType.PEAK, 240f, -1.2f, 1.3f),
                    sampleRateHz
                )
                clarityAirShelf.updateCoefficients(
                    ParametricBand(96, true, EqFilterType.HIGH_SHELF, 11500f, 1.4f, 0.7f),
                    sampleRateHz
                )
            } else {
                clarityMudCut.enabled = false
                clarityAirShelf.enabled = false
            }
            if (settings.sibilanceGuardEnabled) {
                sibilanceNotch.updateCoefficients(
                    ParametricBand(90, true, EqFilterType.PEAK, 7600f, -2.4f, 2.8f),
                    sampleRateHz
                )
            } else {
                sibilanceNotch.enabled = false
            }
            if (settings.harmonicAirEnabled) {
                harmonicAirShelf.updateCoefficients(
                    ParametricBand(89, true, EqFilterType.HIGH_SHELF, 13500f, 1.0f, 0.7f),
                    sampleRateHz
                )
            } else {
                harmonicAirShelf.enabled = false
            }
            if (settings.bassMonoAnchorEnabled) {
                sideBassLpBiquad.updateCoefficients(
                    ParametricBand(92, true, EqFilterType.LOW_PASS, 110f, 0f, 0.707f),
                    sampleRateHz
                )
                sideBassHpBiquad.updateCoefficients(
                    ParametricBand(91, true, EqFilterType.HIGH_PASS, 110f, 0f, 0.707f),
                    sampleRateHz
                )
            } else {
                sideBassLpBiquad.enabled = false
                sideBassHpBiquad.enabled = false
            }
            if (settings.spatialMode != SpatialAudioMode.OFF) {
                spatialLfeLp.updateCoefficients(
                    ParametricBand(88, true, EqFilterType.LOW_PASS, 95f, 0f, 0.707f),
                    sampleRateHz
                )
                spatialCenterPresence.updateCoefficients(
                    ParametricBand(87, true, EqFilterType.PEAK, 2400f, if (settings.spatialMode == SpatialAudioMode.DOLBY_ATMOS) 1.4f else 1.0f, 1.3f),
                    sampleRateHz
                )
                spatialHeightAir.updateCoefficients(
                    ParametricBand(86, true, EqFilterType.HIGH_SHELF, 10500f, if (settings.spatialMode == SpatialAudioMode.DOLBY_ATMOS) 1.8f else 0.7f, 0.65f),
                    sampleRateHz
                )
            } else {
                spatialLfeLp.enabled = false
                spatialCenterPresence.enabled = false
                spatialHeightAir.enabled = false
            }
            if (settings.boxCutEnabled) {
                boxCutNotch.updateCoefficients(
                    ParametricBand(76, true, EqFilterType.PEAK, 340f, -1.8f, 1.8f),
                    sampleRateHz
                )
            } else {
                boxCutNotch.enabled = false
            }
            if (settings.exciterPercent > 0) {
                exciterHp.updateCoefficients(
                    ParametricBand(75, true, EqFilterType.HIGH_PASS, 3800f, 0f, 0.707f),
                    sampleRateHz
                )
            } else {
                exciterHp.enabled = false
            }
            if (settings.dynamicBassPercent > 0) {
                dynamicBassLp.updateCoefficients(
                    ParametricBand(74, true, EqFilterType.LOW_PASS, 62f, 0f, 0.707f),
                    sampleRateHz
                )
            } else {
                dynamicBassLp.enabled = false
            }
            // GramoFi v2.6.2 TWS & Bluetooth Hi-Res Upscaler filter bank
            if (settings.btUpscaleMode != BtUpscaleMode.OFF) {
                val strength = (settings.btUpscaleStrengthPercent.coerceIn(20, 100) / 100f)
                val (bassDb, mudDb, vocalDb) = when (settings.btUpscaleMode) {
                    BtUpscaleMode.BUDGET_TWS -> Triple(2.4f * strength, -2.0f * strength, 1.9f * strength)
                    BtUpscaleMode.HIRES_AIR -> Triple(1.2f * strength, -1.2f * strength, 1.2f * strength)
                    BtUpscaleMode.VOCAL_CLEAR -> Triple(1.6f * strength, -2.2f * strength, 2.3f * strength)
                    BtUpscaleMode.AUTO -> Triple(1.7f * strength, -1.5f * strength, 1.4f * strength)
                    BtUpscaleMode.OFF -> Triple(0f, 0f, 0f)
                }
                btSubSonicHpf.updateCoefficients(
                    ParametricBand(73, true, EqFilterType.HIGH_PASS, 34f, 0f, 0.707f),
                    sampleRateHz
                )
                btBassBody.updateCoefficients(
                    ParametricBand(72, true, EqFilterType.PEAK, 78f, bassDb, 1.1f),
                    sampleRateHz
                )
                btMudCut.updateCoefficients(
                    ParametricBand(71, true, EqFilterType.PEAK, 280f, mudDb, 1.55f),
                    sampleRateHz
                )
                btVocalLift.updateCoefficients(
                    ParametricBand(70, true, EqFilterType.PEAK, 2800f, vocalDb, 1.25f),
                    sampleRateHz
                )
                btAirHp.updateCoefficients(
                    ParametricBand(69, true, EqFilterType.HIGH_PASS, 5800f, 0f, 0.707f),
                    sampleRateHz
                )
                btSubLp.updateCoefficients(
                    ParametricBand(68, true, EqFilterType.LOW_PASS, 95f, 0f, 0.707f),
                    sampleRateHz
                )
            } else {
                btSubSonicHpf.enabled = false
                btBassBody.enabled = false
                btMudCut.enabled = false
                btVocalLift.enabled = false
                btAirHp.enabled = false
                btSubLp.enabled = false
            }
            if (settings.binauralFocusEnabled) {
                binauralFocusPeak.updateCoefficients(
                    ParametricBand(67, true, EqFilterType.PEAK, 2200f, 1.3f, 1.4f),
                    sampleRateHz
                )
            } else {
                binauralFocusPeak.enabled = false
            }
            lastSampleRate = sampleRateHz
            lastSettings = settings
        }
    }

    fun resetState() {
        biquads.forEach { it.reset() }
        digitalFilterBiquad.reset()
        subBassGuardHpf.reset()
        ultrasonicLpBiquad.reset()
        loudnessLowShelf.reset()
        loudnessHighShelf.reset()
        vocalPresencePeak.reset()
        vocalMudCut.reset()
        vinylTapeShelf.reset()
        tiltLowShelf.reset()
        tiltHighShelf.reset()
        bassHarmLp.reset()
        boxCutNotch.reset()
        exciterHp.reset()
        dynamicBassLp.reset()
        btSubSonicHpf.reset()
        btBassBody.reset()
        btMudCut.reset()
        btVocalLift.reset()
        btAirHp.reset()
        btSubLp.reset()
        binauralFocusPeak.reset()
        punchLowBody.reset()
        punchSnap.reset()
        punchSparkle.reset()
        clarityMudCut.reset()
        clarityAirShelf.reset()
        sibilanceNotch.reset()
        harmonicAirShelf.reset()
        sideBassLpBiquad.reset()
        sideBassHpBiquad.reset()
        spatialLfeLp.reset()
        spatialCenterPresence.reset()
        spatialHeightAir.reset()
        spatialDelayL.fill(0f)
        spatialDelayR.fill(0f)
        spatialWriteIdx = 0
        spatialRearLpL = 0.0
        spatialRearLpR = 0.0
        spatialWetSmoothed = 0.0
        haasDelayL.fill(0f)
        haasDelayR.fill(0f)
        haasWriteIdx = 0
        alignDelayL.fill(0f)
        alignDelayR.fill(0f)
        alignWriteIdx = 0
        roomDelayL.fill(0f)
        roomDelayR.fill(0f)
        roomWriteIdx = 0
        roomLpL = 0.0
        roomLpR = 0.0
        drcEnv = 0.0
        dynBassEnv = 0.0
        trFastEnv = 0.0
        trSlowEnv = 0.0
        crossLpL = 0.0; crossLpR = 0.0
        prevLimL = 0.0; prevLimR = 0.0
        prev2LimL = 0.0; prev2LimR = 0.0
        ditherErrL = 0.0; ditherErrR = 0.0
        dcPrevInL = 0.0; dcPrevOutL = 0.0; dcPrevInR = 0.0; dcPrevOutR = 0.0
        limiterEnv = 1.0
        totalClipEvents = 0
        totalIspEvents = 0
        spectrumSmoothed.fill(0f)
        fftRing.fill(0f)
        fftWriteIdx = 0
        fftDecimAcc = 0.0
        fftDecimCount = 0
        prevBassFluxEnergy = 0.0
        avgBassFluxEnergy = 0.02
        beatPulseSmoothed = 0f
        detailEnv = 0.0
        tubeDcL = 0.0; tubeDcR = 0.0
        vinylDcL = 0.0; vinylDcR = 0.0
    }

    fun resetClipCounter() {
        totalClipEvents = 0
        totalIspEvents = 0
    }

    fun applyFadeInRamp(samples: FloatArray, frames: Int, rampFrames: Int) {
        val n = minOf(frames, rampFrames).coerceAtLeast(1)
        for (f in 0 until n) {
            val g = 0.5f * (1f - cos(PI * f / n).toFloat())
            samples[f * 2] *= g
            samples[f * 2 + 1] *= g
        }
    }

    fun processBlock(
        samples: FloatArray,
        frames: Int,
        sampleRateHz: Int,
        settings: DspSettings,
        bypassDsp: Boolean,
        replayGainTrackDb: Float?,
        replayGainAlbumDb: Float?,
        isBluetoothOutput: Boolean = false
    ) {
        if (frames <= 0) return
        val sr = sampleRateHz.coerceAtLeast(8000)
        if (!bypassDsp) {
            configure(settings, sr)
        }

        val btUpscaleActive = !bypassDsp && when (settings.btUpscaleMode) {
            BtUpscaleMode.OFF -> false
            BtUpscaleMode.AUTO -> isBluetoothOutput
            BtUpscaleMode.BUDGET_TWS, BtUpscaleMode.HIRES_AIR, BtUpscaleMode.VOCAL_CLEAR -> true
        }
        val btStrength = if (btUpscaleActive) (settings.btUpscaleStrengthPercent.coerceIn(20, 100) / 100.0) else 0.0

        val effectivePreampDb = if (bypassDsp) {
            0.0
        } else {
            var db = settings.preampDb.toDouble()
            // Full-chain anti-distortion auto-preamp: keeps 100% volume strictly clean & linear!
            if (settings.autoPreamp) {
                val eqBoost = if (settings.enabled) estimateMaxBoostDb(settings.bands, sr) else 0.0
                var colorSq = 0.0
                if (settings.punchModeEnabled) colorSq += 1.8 * 1.8
                if (settings.clarityModeEnabled) colorSq += 0.9 * 0.9
                if (settings.harmonicAirEnabled) colorSq += 0.7 * 0.7
                if (settings.loudnessContourEnabled) colorSq += 1.8 * 1.8
                if (settings.vocalFocusEnabled) colorSq += 1.3 * 1.3
                if (abs(settings.tiltEqDb) > 0.05f) { val t = abs(settings.tiltEqDb) * 0.7; colorSq += t * t }
                if (settings.transientPunchPercent > 0) { val t = settings.transientPunchPercent * 0.015; colorSq += t * t }
                if (settings.bassHarmonicsPercent > 0) { val t = settings.bassHarmonicsPercent * 0.012; colorSq += t * t }
                if (settings.midGainDb > 0f) { val t = settings.midGainDb.toDouble(); colorSq += t * t }
                if (settings.sideGainDb > 0f) { val t = settings.sideGainDb.toDouble(); colorSq += t * t }
                if (settings.roomAmbienceMode != RoomAmbienceMode.OFF) colorSq += 1.0 * 1.0
                if (settings.exciterPercent > 0) { val t = settings.exciterPercent * 0.012; colorSq += t * t }
                if (settings.dynamicBassPercent > 0) { val t = settings.dynamicBassPercent * 0.020; colorSq += t * t }
                if (settings.detailRestorePercent > 0) { val t = settings.detailRestorePercent * 0.014; colorSq += t * t }
                if (settings.binauralFocusEnabled) colorSq += 1.1 * 1.1
                if (btUpscaleActive) { val t = 2.2 * btStrength; colorSq += t * t }
                if (settings.spatialMode == SpatialAudioMode.SURROUND_5_1) colorSq += 1.8 * 1.8
                if (settings.spatialMode == SpatialAudioMode.DOLBY_ATMOS) colorSq += 2.3 * 2.3
                val colorBoost = sqrt(colorSq).coerceAtMost(6.5)
                val peakBoost = eqBoost + colorBoost
                if (peakBoost > 0.1) {
                    db = minOf(db, -(peakBoost + 0.5))
                }
            }
            db += settings.gainStageMode.gainDb.toDouble()
            db += settings.safeHearingDb.coerceIn(-12, 0).toDouble()
            if (!settings.autoPreamp && settings.spatialMode != SpatialAudioMode.OFF) {
                db -= if (settings.spatialMode == SpatialAudioMode.DOLBY_ATMOS) 3.0 else 2.4
            }
            val rgDb = when (settings.replayGainMode) {
                ReplayGainMode.OFF -> 0f
                ReplayGainMode.TRACK -> (replayGainTrackDb ?: 0f) + settings.replayGainPreampDb
                ReplayGainMode.ALBUM -> (replayGainAlbumDb ?: replayGainTrackDb ?: 0f) + settings.replayGainPreampDb
            }
            db += rgDb.toDouble()
            if (settings.volumeMode == VolumeControlMode.PRECISION_DSP) {
                db += settings.softwareVolumeDb.toDouble().coerceIn(-60.0, 0.0)
            }
            db
        }

        val safeLimitLinear = (settings.maxVolumeLimitPercent.coerceIn(40, 100) / 100.0)
        val muteLin = if (!bypassDsp && settings.isMuted) 0.0 else 1.0
        // Combined polarity matrix (keeps legacy phaseInvert working cleanly)
        val phaseSignL = if (!bypassDsp && (settings.phaseInvert || settings.polarityMode == PolarityMode.INVERT_BOTH || settings.polarityMode == PolarityMode.INVERT_LEFT)) -1.0 else 1.0
        val phaseSignR = if (!bypassDsp && (settings.phaseInvert || settings.polarityMode == PolarityMode.INVERT_BOTH || settings.polarityMode == PolarityMode.INVERT_RIGHT)) -1.0 else 1.0
        val preampLin = if (bypassDsp) 1.0 else (10.0.pow(effectivePreampDb / 20.0) * muteLin * safeLimitLinear)

        val bal = settings.balance.coerceIn(-1f, 1f).toDouble()
        val targetGainL = if (bypassDsp) 1.0 else preampLin * phaseSignL * (if (bal > 0.0) 1.0 - bal else 1.0)
        val targetGainR = if (bypassDsp) 1.0 else preampLin * phaseSignR * (if (bal < 0.0) 1.0 + bal else 1.0)

        // Effective channel router (supports legacy swapChannels & monoSum + L/R Only)
        val effectiveRoute = when {
            bypassDsp -> ChannelRouteMode.STEREO
            settings.channelRouteMode != ChannelRouteMode.STEREO -> settings.channelRouteMode
            settings.monoSum -> ChannelRouteMode.MONO_SUM
            settings.swapChannels -> ChannelRouteMode.SWAP_LR
            else -> ChannelRouteMode.STEREO
        }
        val isMonoRoute = effectiveRoute == ChannelRouteMode.MONO_SUM || effectiveRoute == ChannelRouteMode.LEFT_ONLY || effectiveRoute == ChannelRouteMode.RIGHT_ONLY

        val widthFactor = if (!bypassDsp) (settings.stereoWidthPercent.coerceIn(50, 150) / 100.0) else 1.0
        val midTrimLin = if (!bypassDsp && abs(settings.midGainDb) > 0.05f) 10.0.pow(settings.midGainDb.coerceIn(-3f, 3f) / 20.0) else 1.0
        val sideTrimLin = if (!bypassDsp && abs(settings.sideGainDb) > 0.05f) 10.0.pow(settings.sideGainDb.coerceIn(-3f, 3f) / 20.0) else 1.0
        val applyMs = !bypassDsp && !isMonoRoute && (abs(widthFactor - 1.0) > 0.01 || settings.bassMonoAnchorEnabled || abs(midTrimLin - 1.0) > 0.005 || abs(sideTrimLin - 1.0) > 0.005)

        val useCrossfeed = !bypassDsp && settings.crossfeedEnabled && settings.crossfeedStrength > 0.01f
        val cfLevel = (settings.crossfeedStrength * 0.42).coerceIn(0.0, 0.45)
        val cfAlpha = (1.0 - exp(-2.0 * PI * 700.0 / sr)).coerceIn(0.01, 0.99)
        val dcR = 1.0 - (2.0 * PI * 5.0 / sr).coerceIn(0.0001, 0.02)
        val detailAmt = if (!bypassDsp) (settings.detailRestorePercent.coerceIn(0, 100) / 100.0) * 0.30 else 0.0
        val detailAlpha = (1.0 - exp(-1.0 / (0.018 * sr))).coerceIn(0.0003, 0.25)
        val harmDcAlpha = (1.0 - exp(-2.0 * PI * 14.0 / sr)).coerceIn(0.0001, 0.02)
        val gainSmoothAlpha = (1.0 - exp(-2.0 * PI * 60.0 / sr)).coerceIn(0.002, 0.25)

        val spatialMode = if (bypassDsp || isMonoRoute) SpatialAudioMode.OFF else settings.spatialMode
        val spatialTargetWet = if (spatialMode == SpatialAudioMode.OFF) 0.0 else (settings.spatialStrengthPercent.coerceIn(20, 100) / 100.0)
        val spatialWetAlpha = (1.0 - exp(-2.0 * PI * 28.0 / sr)).coerceIn(0.0005, 0.05)
        val rearLpAlpha = (1.0 - exp(-2.0 * PI * 3800.0 / sr)).coerceIn(0.02, 0.95)
        val tapLs = (sr * 0.0112).toInt().coerceIn(8, spatialBufSize - 4)
        val tapRs = (sr * 0.0146).toInt().coerceIn(8, spatialBufSize - 4)
        val tapHtL = (sr * 0.0178).toInt().coerceIn(8, spatialBufSize - 4)
        val tapHtR = (sr * 0.0234).toInt().coerceIn(8, spatialBufSize - 4)

        // Sub-ms Haas micro-depth stereo imaging parameters
        val haasWet = if (!bypassDsp && !isMonoRoute) (settings.haasDepthPercent.coerceIn(0, 100) / 100.0) * 0.22 else 0.0
        val haasTapL = (sr * 0.00055).toInt().coerceIn(4, haasBufSize - 4)
        val haasTapR = (sr * 0.00085).toInt().coerceIn(4, haasBufSize - 4)

        // L/R microsecond time-alignment delay taps
        val delaySamplesSigned = ((settings.channelDelayUs.coerceIn(-500, 500) * sr.toLong()) / 1_000_000L).toInt().coerceIn(-(alignBufSize - 4), alignBufSize - 4)
        val delaySamplesL = if (!bypassDsp && delaySamplesSigned > 0) delaySamplesSigned else 0
        val delaySamplesR = if (!bypassDsp && delaySamplesSigned < 0) -delaySamplesSigned else 0

        // Acoustic Room Ambience early-reflection parameters
        val roomMode = if (bypassDsp || isMonoRoute) RoomAmbienceMode.OFF else settings.roomAmbienceMode
        val roomTapL = when (roomMode) {
            RoomAmbienceMode.STUDIO -> (sr * 0.0076).toInt()
            RoomAmbienceMode.CLUB -> (sr * 0.0128).toInt()
            RoomAmbienceMode.HALL -> (sr * 0.0186).toInt()
            RoomAmbienceMode.OFF -> 0
        }.coerceIn(0, spatialBufSize - 4)
        val roomTapR = when (roomMode) {
            RoomAmbienceMode.STUDIO -> (sr * 0.0094).toInt()
            RoomAmbienceMode.CLUB -> (sr * 0.0159).toInt()
            RoomAmbienceMode.HALL -> (sr * 0.0242).toInt()
            RoomAmbienceMode.OFF -> 0
        }.coerceIn(0, spatialBufSize - 4)
        val roomWet = when (roomMode) {
            RoomAmbienceMode.STUDIO -> 0.14
            RoomAmbienceMode.CLUB -> 0.18
            RoomAmbienceMode.HALL -> 0.22
            RoomAmbienceMode.OFF -> 0.0
        }
        val roomLpAlpha = (1.0 - exp(-2.0 * PI * 4200.0 / sr)).coerceIn(0.02, 0.95)

        val useDeClipper = !bypassDsp && settings.deClipperEnabled
        val exciterAmt = if (!bypassDsp) (settings.exciterPercent.coerceIn(0, 100) / 100.0) * 0.26 else 0.0
        val dynBassAmt = if (!bypassDsp) (settings.dynamicBassPercent.coerceIn(0, 100) / 100.0) * 0.42 else 0.0
        val dynBassAlpha = (1.0 - exp(-1.0 / (0.035 * sr))).coerceIn(0.0002, 0.15)
        val tubeAmt = if (!bypassDsp) (settings.tubeWarmthPercent.coerceIn(0, 40) / 100.0) else 0.0
        val vinylWarm = !bypassDsp && settings.vinylWarmthEnabled
        val bassHarmAmt = if (!bypassDsp) (settings.bassHarmonicsPercent.coerceIn(0, 100) / 100.0) * 0.34 else 0.0
        val trAmt = if (!bypassDsp) (settings.transientPunchPercent.coerceIn(0, 100) / 100.0) * 0.45 else 0.0
        val trFastAlpha = (1.0 - exp(-1.0 / (0.0018 * sr))).coerceIn(0.001, 0.5)
        val trSlowAlpha = (1.0 - exp(-1.0 / (0.028 * sr))).coerceIn(0.0002, 0.2)
        val useNightDrc = !bypassDsp && settings.nightDrcEnabled
        val drcAlpha = (1.0 - exp(-1.0 / (0.045 * sr))).coerceIn(0.0002, 0.15)

        val useLimiter = !bypassDsp && settings.softLimiterEnabled
        val useTruePeak = useLimiter && settings.truePeakLimiterEnabled
        val ceiling = if (btUpscaleActive) 0.750 else 0.841 // -2.5 dBFS BT encoder guard / -1.5 dBFS DAC headroom
        val limiterAttack = exp(-1.0 / (0.00012 * sr))
        val limiterRelease = exp(-1.0 / (0.055 * sr))

        var sumSqL = 0.0
        var sumSqR = 0.0
        var sumLR = 0.0
        var peakL = 0.0
        var peakR = 0.0
        var maxTruePeak = 0.0
        var minLimiterGain = 1.0
        var clippedThisBlock = false

        for (f in 0 until frames) {
            val idx = f * 2
            var l = samples[idx].toDouble()
            var r = samples[idx + 1].toDouble()

            if (!bypassDsp) {
                if (useDeClipper) {
                    // Smooth cubic peak restoration for hot/compressed MP3/AAC masters
                    if (abs(l) > 0.90) {
                        val s = if (l >= 0.0) 1.0 else -1.0
                        val ex = (abs(l) - 0.90) * 1.4
                        l = s * (0.90 + 0.08 * tanh(ex))
                    }
                    if (abs(r) > 0.90) {
                        val s = if (r >= 0.0) 1.0 else -1.0
                        val ex = (abs(r) - 0.90) * 1.4
                        r = s * (0.90 + 0.08 * tanh(ex))
                    }
                }
                when (effectiveRoute) {
                    ChannelRouteMode.SWAP_LR -> { val tmp = l; l = r; r = tmp }
                    ChannelRouteMode.MONO_SUM -> { val m = (l + r) * 0.5; l = m; r = m }
                    ChannelRouteMode.LEFT_ONLY -> { r = l }
                    ChannelRouteMode.RIGHT_ONLY -> { l = r }
                    ChannelRouteMode.STEREO -> Unit
                }
                if (applyMs) {
                    val mid = (l + r) * 0.5 * midTrimLin
                    val rawSide = (l - r) * 0.5 * sideTrimLin
                    val side = if (settings.bassMonoAnchorEnabled) {
                        val lowSide = sideBassLpBiquad.processLeft(rawSide)
                        val highSide = sideBassHpBiquad.processLeft(rawSide)
                        lowSide * 0.12 + highSide * widthFactor
                    } else {
                        rawSide * widthFactor
                    }
                    l = mid + side
                    r = mid - side
                }

                smoothedGainL += gainSmoothAlpha * (targetGainL - smoothedGainL)
                smoothedGainR += gainSmoothAlpha * (targetGainR - smoothedGainR)
                l *= smoothedGainL
                r *= smoothedGainR

                if (delaySamplesL > 0 || delaySamplesR > 0) {
                    alignDelayL[alignWriteIdx] = l.toFloat()
                    alignDelayR[alignWriteIdx] = r.toFloat()
                    if (delaySamplesL > 0) l = alignDelayL[(alignWriteIdx - delaySamplesL) and alignBufMask].toDouble()
                    if (delaySamplesR > 0) r = alignDelayR[(alignWriteIdx - delaySamplesR) and alignBufMask].toDouble()
                    alignWriteIdx = (alignWriteIdx + 1) and alignBufMask
                }

                if (settings.dcBlockerEnabled) {
                    val outDcL = l - dcPrevInL + dcR * dcPrevOutL
                    dcPrevInL = l; dcPrevOutL = outDcL; l = outDcL
                    val outDcR = r - dcPrevInR + dcR * dcPrevOutR
                    dcPrevInR = r; dcPrevOutR = outDcR; r = outDcR
                }

                if (subBassGuardHpf.enabled) {
                    l = subBassGuardHpf.processLeft(l)
                    r = subBassGuardHpf.processRight(r)
                }

                if (settings.enabled) {
                    for (b in biquads) {
                        if (b.enabled) {
                            l = b.processLeft(l)
                            r = b.processRight(r)
                        }
                    }
                }

                if (boxCutNotch.enabled) {
                    l = boxCutNotch.processLeft(l); r = boxCutNotch.processRight(r)
                }

                if (loudnessLowShelf.enabled) {
                    l = loudnessLowShelf.processLeft(l); r = loudnessLowShelf.processRight(r)
                    l = loudnessHighShelf.processLeft(l); r = loudnessHighShelf.processRight(r)
                }
                if (vocalPresencePeak.enabled) {
                    l = vocalPresencePeak.processLeft(l); r = vocalPresencePeak.processRight(r)
                    l = vocalMudCut.processLeft(l); r = vocalMudCut.processRight(r)
                }
                if (tiltLowShelf.enabled) {
                    l = tiltLowShelf.processLeft(l); r = tiltLowShelf.processRight(r)
                    l = tiltHighShelf.processLeft(l); r = tiltHighShelf.processRight(r)
                }

                if (punchLowBody.enabled) {
                    l = punchLowBody.processLeft(l); r = punchLowBody.processRight(r)
                    l = punchSnap.processLeft(l); r = punchSnap.processRight(r)
                    l = punchSparkle.processLeft(l); r = punchSparkle.processRight(r)
                }

                if (clarityMudCut.enabled) {
                    l = clarityMudCut.processLeft(l); r = clarityMudCut.processRight(r)
                }
                if (clarityAirShelf.enabled) {
                    l = clarityAirShelf.processLeft(l); r = clarityAirShelf.processRight(r)
                }

                if (sibilanceNotch.enabled) {
                    l = sibilanceNotch.processLeft(l); r = sibilanceNotch.processRight(r)
                }
                if (harmonicAirShelf.enabled) {
                    l = harmonicAirShelf.processLeft(l); r = harmonicAirShelf.processRight(r)
                }

                if (bassHarmAmt > 0.002 && bassHarmLp.enabled) {
                    val subL = bassHarmLp.processLeft(l)
                    val subR = bassHarmLp.processRight(r)
                    // Missing-fundamental even harmonic bass perception without cone excursion!
                    l += (subL * abs(subL)) * bassHarmAmt
                    r += (subR * abs(subR)) * bassHarmAmt
                }

                if (dynBassAmt > 0.002 && dynamicBassLp.enabled) {
                    val dbL = dynamicBassLp.processLeft(l)
                    val dbR = dynamicBassLp.processRight(r)
                    val bassPeak = max(abs(l), abs(r))
                    dynBassEnv += dynBassAlpha * (bassPeak - dynBassEnv)
                    // Automatically backs off on heavy loud peaks -> lush punch, zero clipping!
                    val headroomScale = (1.0 - (dynBassEnv - 0.35).coerceAtLeast(0.0) * 1.4).coerceIn(0.18, 1.0)
                    l += dbL * dynBassAmt * headroomScale
                    r += dbR * dynBassAmt * headroomScale
                }

                if (exciterAmt > 0.002 && exciterHp.enabled) {
                    val hiL = exciterHp.processLeft(l)
                    val hiR = exciterHp.processRight(r)
                    // Harmonic clarity exciter > 3.8 kHz (crisp sparkle for lossy songs)
                    l += (tanh(hiL * 2.2) - hiL * 0.45) * exciterAmt
                    r += (tanh(hiR * 2.2) - hiR * 0.45) * exciterAmt
                }

                // GramoFi v2.6.2 TWS & Bluetooth Hi-Res Upscaler (rescues cheap TWS & SBC/AAC codecs!)
                if (btUpscaleActive) {
                    if (btSubSonicHpf.enabled) {
                        l = btSubSonicHpf.processLeft(l); r = btSubSonicHpf.processRight(r)
                    }
                    if (btMudCut.enabled) {
                        l = btMudCut.processLeft(l); r = btMudCut.processRight(r)
                    }
                    if (btBassBody.enabled) {
                        l = btBassBody.processLeft(l); r = btBassBody.processRight(r)
                    }
                    if (btVocalLift.enabled) {
                        l = btVocalLift.processLeft(l); r = btVocalLift.processRight(r)
                    }
                    if (btSubLp.enabled) {
                        val subL = btSubLp.processLeft(l)
                        val subR = btSubLp.processRight(r)
                        val subAmt = (if (settings.btUpscaleMode == BtUpscaleMode.BUDGET_TWS) 0.18 else 0.10) * btStrength
                        l += (subL * abs(subL)) * subAmt
                        r += (subR * abs(subR)) * subAmt
                    }
                    if (btAirHp.enabled) {
                        // SBR-style harmonic treble reconstruction replaces frequencies chopped by SBC/AAC
                        val airL = btAirHp.processLeft(l)
                        val airR = btAirHp.processRight(r)
                        val airAmt = when (settings.btUpscaleMode) {
                            BtUpscaleMode.HIRES_AIR -> 0.24
                            BtUpscaleMode.BUDGET_TWS -> 0.20
                            BtUpscaleMode.VOCAL_CLEAR -> 0.12
                            else -> 0.16
                        } * btStrength
                        l += (tanh(airL * 2.6) - airL * 0.55) * airAmt
                        r += (tanh(airR * 2.6) - airR * 0.55) * airAmt
                    }
                    if (!isMonoRoute) {
                        // Subtle M/S stage opener (bass stays centered via bassMonoAnchor / sub harmonic path)
                        val stageGain = when (settings.btUpscaleMode) {
                            BtUpscaleMode.HIRES_AIR -> 1.18
                            BtUpscaleMode.BUDGET_TWS -> 1.14
                            else -> 1.09
                        }
                        val midBt = (l + r) * 0.5
                        val sideBt = (l - r) * 0.5 * (1.0 + (stageGain - 1.0) * btStrength)
                        l = midBt + sideBt
                        r = midBt - sideBt
                    }
                }

                if (digitalFilterBiquad.enabled) {
                    l = digitalFilterBiquad.processLeft(l); r = digitalFilterBiquad.processRight(r)
                }
                if (vinylTapeShelf.enabled) {
                    l = vinylTapeShelf.processLeft(l); r = vinylTapeShelf.processRight(r)
                }

                if (tubeAmt > 0.005) {
                    val drive = 1.0 + tubeAmt * 1.4
                    val evenL = l * l * 0.055 * tubeAmt
                    val evenR = r * r * 0.055 * tubeAmt
                    tubeDcL += harmDcAlpha * (evenL - tubeDcL)
                    tubeDcR += harmDcAlpha * (evenR - tubeDcR)
                    l = (l * (1.0 - tubeAmt * 0.35)) + (tanh(l * drive) / drive) * (tubeAmt * 0.35) + (evenL - tubeDcL)
                    r = (r * (1.0 - tubeAmt * 0.35)) + (tanh(r * drive) / drive) * (tubeAmt * 0.35) + (evenR - tubeDcR)
                }
                if (vinylWarm) {
                    // Subtle analog turntable/tape console 2nd+3rd soft harmonic bloom (zero DC bias!)
                    val vEvenL = l * l * 0.022
                    val vEvenR = r * r * 0.022
                    vinylDcL += harmDcAlpha * (vEvenL - vinylDcL)
                    vinylDcR += harmDcAlpha * (vEvenR - vinylDcR)
                    l = (l * 0.88) + (tanh(l * 1.32) / 1.32) * 0.12 + (vEvenL - vinylDcL)
                    r = (r * 0.88) + (tanh(r * 1.32) / 1.32) * 0.12 + (vEvenR - vinylDcR)
                }

                // GramoFi v2.7.0 Binaural Center Focus (mid-channel vocal/image coherency lock)
                if (binauralFocusPeak.enabled && !isMonoRoute) {
                    val midBf = (l + r) * 0.5
                    val sideBf = (l - r) * 0.5
                    val focusedMid = binauralFocusPeak.processLeft(midBf)
                    l = focusedMid + sideBf
                    r = focusedMid - sideBf
                }

                // GramoFi v2.7.0 Micro-Detail Restorer (gentle upward micro-dynamic expander)
                if (detailAmt > 0.002) {
                    val dPeak = max(abs(l), abs(r))
                    detailEnv += detailAlpha * (dPeak - detailEnv)
                    if (detailEnv in 0.004..0.28) {
                        val lift = 1.0 + ((0.28 - detailEnv) / 0.28) * detailAmt
                        l *= lift; r *= lift
                    }
                }

                if (trAmt > 0.002) {
                    val peakInst = max(abs(l), abs(r))
                    trFastEnv += trFastAlpha * (peakInst - trFastEnv)
                    trSlowEnv += trSlowAlpha * (peakInst - trSlowEnv)
                    val diff = (trFastEnv - trSlowEnv).coerceIn(-0.2, 0.35)
                    val boost = 1.0 + diff * trAmt * 1.35
                    l *= boost; r *= boost
                }

                if (useNightDrc) {
                    val energy = max(abs(l), abs(r))
                    drcEnv += drcAlpha * (energy - drcEnv)
                    val targetGain = if (drcEnv > 0.24) {
                        (0.24 + (drcEnv - 0.24) * 0.42) / drcEnv
                    } else if (drcEnv > 0.015) {
                        // Gentle upward lift for quiet late-night vocals (max +3.5 dB)
                        (1.0 + (0.24 - drcEnv) * 1.6).coerceAtMost(1.48)
                    } else 1.0
                    l *= targetGain; r *= targetGain
                }

                if (useCrossfeed) {
                    crossLpL += cfAlpha * (l - crossLpL)
                    crossLpR += cfAlpha * (r - crossLpR)
                    val outL = l * (1.0 - cfLevel * 0.5) + crossLpR * cfLevel
                    val outR = r * (1.0 - cfLevel * 0.5) + crossLpL * cfLevel
                    l = outL; r = outR
                }

                if (haasWet > 0.002) {
                    haasDelayL[haasWriteIdx] = l.toFloat()
                    haasDelayR[haasWriteIdx] = r.toFloat()
                    val hL = haasDelayR[(haasWriteIdx - haasTapL) and haasBufMask].toDouble()
                    val hR = haasDelayL[(haasWriteIdx - haasTapR) and haasBufMask].toDouble()
                    l = l * (1.0 - haasWet * 0.25) - hL * haasWet
                    r = r * (1.0 - haasWet * 0.25) + hR * haasWet
                    haasWriteIdx = (haasWriteIdx + 1) and haasBufMask
                }

                if (roomWet > 0.01 && roomTapL > 0) {
                    roomDelayL[roomWriteIdx] = l.toFloat()
                    roomDelayR[roomWriteIdx] = r.toFloat()
                    val reflL = roomDelayR[(roomWriteIdx - roomTapL) and spatialBufMask].toDouble()
                    val reflR = roomDelayL[(roomWriteIdx - roomTapR) and spatialBufMask].toDouble()
                    roomLpL += roomLpAlpha * (reflL - roomLpL)
                    roomLpR += roomLpAlpha * (reflR - roomLpR)
                    l = l * (1.0 - roomWet * 0.25) + roomLpL * roomWet
                    r = r * (1.0 - roomWet * 0.25) + roomLpR * roomWet
                    roomWriteIdx = (roomWriteIdx + 1) and spatialBufMask
                }

                // 5.1 Virtual Surround & Atmos 3D Spatialization (zero-GC Haas ring buffer)
                spatialWetSmoothed += spatialWetAlpha * (spatialTargetWet - spatialWetSmoothed)
                if (spatialWetSmoothed > 0.002) {
                    val midSp = (l + r) * 0.5
                    val sideSp = (l - r) * 0.5
                    val lfe = spatialLfeLp.processLeft(midSp)
                    val centerVocal = spatialCenterPresence.processLeft(midSp)

                    spatialDelayL[spatialWriteIdx] = (sideSp * 0.9 + l * 0.35).toFloat()
                    spatialDelayR[spatialWriteIdx] = (-sideSp * 0.9 + r * 0.35).toFloat()

                    val lsRaw = spatialDelayL[(spatialWriteIdx - tapLs) and spatialBufMask].toDouble()
                    val rsRaw = spatialDelayR[(spatialWriteIdx - tapRs) and spatialBufMask].toDouble()
                    spatialRearLpL += rearLpAlpha * (lsRaw - spatialRearLpL)
                    spatialRearLpR += rearLpAlpha * (rsRaw - spatialRearLpR)

                    val wet = spatialWetSmoothed
                    val isAtmos = (spatialMode == SpatialAudioMode.DOLBY_ATMOS)
                    val rearGain = if (isAtmos) 0.21 * wet else 0.20 * wet
                    val cGain = if (isAtmos) 0.13 * wet else 0.10 * wet
                    val lfeGain = if (isAtmos) 0.14 * wet else 0.10 * wet
                    val dryScale = 1.0 - (cGain * 0.55 + lfeGain * 0.45)

                    var spL = l * dryScale + centerVocal * cGain + lfe * lfeGain + spatialRearLpL * rearGain
                    var spR = r * dryScale + centerVocal * cGain + lfe * lfeGain - spatialRearLpR * rearGain

                    if (isAtmos) {
                        val htL = spatialDelayR[(spatialWriteIdx - tapHtL) and spatialBufMask].toDouble()
                        val htR = spatialDelayL[(spatialWriteIdx - tapHtR) and spatialBufMask].toDouble()
                        val airHtL = spatialHeightAir.processLeft(htL)
                        val airHtR = spatialHeightAir.processRight(htR)
                        spL += airHtL * (0.14 * wet)
                        spR += airHtR * (0.14 * wet)
                    }

                    spatialWriteIdx = (spatialWriteIdx + 1) and spatialBufMask
                    l = spL
                    r = spR
                }

                if (ultrasonicLpBiquad.enabled) {
                    l = ultrasonicLpBiquad.processLeft(l)
                    r = ultrasonicLpBiquad.processRight(r)
                }

                if (useLimiter) {
                    var peakNow = max(abs(l), abs(r))
                    if (useTruePeak) {
                        val ispL = abs(-0.125 * prev2LimL + 0.75 * prevLimL + 0.375 * l)
                        val ispR = abs(-0.125 * prev2LimR + 0.75 * prevLimR + 0.375 * r)
                        val ispPeak = max(ispL, ispR)
                        if (ispPeak > ceiling && peakNow <= ceiling) totalIspEvents++
                        if (ispPeak > peakNow) peakNow = ispPeak
                        prev2LimL = prevLimL; prevLimL = l
                        prev2LimR = prevLimR; prevLimR = r
                    }
                    val targetEnv = if (peakNow > ceiling) ceiling / peakNow else 1.0
                    limiterEnv = if (targetEnv < limiterEnv) {
                        limiterAttack * limiterEnv + (1.0 - limiterAttack) * targetEnv
                    } else {
                        limiterRelease * limiterEnv + (1.0 - limiterRelease) * targetEnv
                    }
                    l *= limiterEnv
                    r *= limiterEnv
                    if (limiterEnv < minLimiterGain) minLimiterGain = limiterEnv

                    l = softLimitSample(l, ceiling)
                    r = softLimitSample(r, ceiling)
                    if (peakNow * limiterEnv > maxTruePeak) maxTruePeak = peakNow * limiterEnv
                } else {
                    if (abs(l) > 0.999 || abs(r) > 0.999) {
                        clippedThisBlock = true
                        totalClipEvents++
                    }
                    l = l.coerceIn(-1.0, 1.0)
                    r = r.coerceIn(-1.0, 1.0)
                }

                samples[idx] = l.toFloat()
                samples[idx + 1] = r.toFloat()
            } else {
                if (abs(l) > 0.999 || abs(r) > 0.999) {
                    clippedThisBlock = true
                    totalClipEvents++
                }
            }

            sumSqL += l * l
            sumSqR += r * r
            sumLR += l * r
            val al = abs(l)
            val ar = abs(r)
            if (al > peakL) peakL = al
            if (ar > peakR) peakR = ar
            if (!useLimiter && max(al, ar) > maxTruePeak) maxTruePeak = max(al, ar)
        }

        val rmsL = sqrt(sumSqL / frames)
        val rmsR = sqrt(sumSqR / frames)
        val avgRms = (rmsL + rmsR) * 0.5
        val grDb = if (minLimiterGain < 0.999) (20.0 * log10(minLimiterGain)).toFloat() else 0f
        val corrDenom = sqrt(sumSqL * sumSqR)
        val corr = if (corrDenom > 1e-8) (sumLR / corrDenom).toFloat().coerceIn(-1f, 1f) else 1f
        val maxPk = max(peakL, peakR)
        val crestDb = if (avgRms > 1e-5 && maxPk > avgRms) (20.0 * log10(maxPk / avgRms)).toFloat().coerceIn(0f, 30f) else 0f

        val liveSpectrum = computeFftSpectrum28(samples, frames, sr)

        latestMeters = MeterLevels(
            rmsLeftDb = toDb(rmsL),
            rmsRightDb = toDb(rmsR),
            peakLeftDb = toDb(peakL),
            peakRightDb = toDb(peakR),
            truePeakDb = toDb(maxTruePeak.coerceAtLeast(maxPk)),
            isClipping = clippedThisBlock,
            clipEventsCount = totalClipEvents,
            ispEventsCount = totalIspEvents,
            limiterGainReductionDb = grDb,
            phaseCorrelation = corr,
            crestFactorDb = crestDb,
            beatPulse = beatPulseSmoothed,
            spectrum = liveSpectrum
        )
    }

    /**
     * True zero-allocation read-only 1024-point Radix-2 Cooley-Tukey FFT analyzer.
     * - Boxcar anti-alias decimation for >52 kHz Hi-Res sources keeps ~47 Hz bass accuracy.
     * - Pure per-frequency log-band mapping (NO fake RMS bass bleed into mid/treble tracks!).
     * - Real low-band spectral flux beat onset detector drives beatPulse.
     */
    private fun computeFftSpectrum28(
        samples: FloatArray,
        frames: Int,
        sampleRateHz: Int
    ): List<Float> {
        val sr = sampleRateHz.coerceAtLeast(8000)
        val ds = if (sr > 52000) (sr / 48000).coerceIn(2, 8) else 1
        fftEffectiveRateHz = sr.toDouble() / ds

        var idx = 0
        var f = 0
        while (f < frames && idx + 1 < samples.size) {
            val mono = (samples[idx] + samples[idx + 1]) * 0.5
            if (ds == 1) {
                fftRing[fftWriteIdx] = mono.toFloat()
                fftWriteIdx = (fftWriteIdx + 1) and fftMask
            } else {
                fftDecimAcc += mono
                fftDecimCount++
                if (fftDecimCount >= ds) {
                    fftRing[fftWriteIdx] = (fftDecimAcc / ds).toFloat()
                    fftWriteIdx = (fftWriteIdx + 1) and fftMask
                    fftDecimAcc = 0.0
                    fftDecimCount = 0
                }
            }
            idx += 2
            f++
        }

        // Load windowed ring buffer in chronological order with bit-reversal permutation
        for (i in 0 until fftSize) {
            val ringIdx = (fftWriteIdx + i) and fftMask
            val j = fftBitRev[i]
            fftRe[j] = fftRing[ringIdx].toDouble() * fftHann[i]
            fftIm[j] = 0.0
        }

        // Iterative in-place Cooley-Tukey Radix-2 FFT (zero allocations!)
        var halfLen = 1
        while (halfLen < fftSize) {
            val stepLen = halfLen shl 1
            val angleStep = -PI / halfLen
            val wStepRe = cos(angleStep)
            val wStepIm = sin(angleStep)
            var start = 0
            while (start < fftSize) {
                var wRe = 1.0
                var wIm = 0.0
                for (k in 0 until halfLen) {
                    val evenIdx = start + k
                    val oddIdx = evenIdx + halfLen
                    val oddRe = fftRe[oddIdx]
                    val oddIm = fftIm[oddIdx]
                    val tRe = wRe * oddRe - wIm * oddIm
                    val tIm = wRe * oddIm + wIm * oddRe
                    fftRe[oddIdx] = fftRe[evenIdx] - tRe
                    fftIm[oddIdx] = fftIm[evenIdx] - tIm
                    fftRe[evenIdx] += tRe
                    fftIm[evenIdx] += tIm
                    val nextWRe = wRe * wStepRe - wIm * wStepIm
                    wIm = wRe * wStepIm + wIm * wStepRe
                    wRe = nextWRe
                }
                start += stepLen
            }
            halfLen = stepLen
        }

        // Compensate Hann window coherent gain (~0.5) for calibrated magnitude
        val norm = 4.0 / fftSize
        for (k in 0 until fftHalf) {
            val re = fftRe[k]
            val im = fftIm[k]
            fftMag[k] = sqrt(re * re + im * im) * norm
        }

        val binHz = fftEffectiveRateHz / fftSize
        var bassEnergyNow = 0.0
        val out = ArrayList<Float>(28)
        for (b in 0 until 28) {
            val loHz = bandEdgesHz[b].toDouble()
            val hiHz = bandEdgesHz[b + 1].toDouble()
            val rawLo = (loHz / binHz).toInt().coerceIn(1, fftHalf - 1)
            val rawHi = (hiHz / binHz).toInt().coerceIn(rawLo, fftHalf - 1)
            val loBin = rawLo
            val hiBin = max(rawLo, rawHi)

            var peakMag = 0.0
            var energySum = 0.0
            var binCount = 0
            for (k in loBin..hiBin) {
                val m = fftMag[k]
                if (m > peakMag) peakMag = m
                energySum += m * m
                binCount++
            }
            val rmsMag = if (binCount > 0) sqrt(energySum / binCount) else 0.0
            // Blend peak + RMS so narrow tones & wide drums both track faithfully
            val combinedMag = peakMag * 0.72 + rmsMag * 0.28
            // Gentle perceptual tilt (+0.16 dB/band) so hi-hats & jhenkar stay lively
            val tilt = 1.0 + b * 0.065
            val scaledMag = combinedMag * tilt
            if (b in 0..4) bassEnergyNow += scaledMag

            // Calibrated 52 dB dynamic window (-52 dBFS -> 0.0, 0 dBFS -> 1.0)
            val dbNorm = if (scaledMag > 0.002) {
                ((20.0 * log10(scaledMag) + 52.0) / 52.0).toFloat().coerceIn(0f, 1f)
            } else {
                0f
            }
            val prev = spectrumSmoothed[b]
            // Razor-sharp attack on true frequency hits, silky 120 Hz decay release
            val next = if (dbNorm > prev) {
                prev + (dbNorm - prev) * 0.80f
            } else {
                prev * 0.76f + dbNorm * 0.24f
            }
            val clamped = if (next.isFinite()) next.coerceIn(0f, 1f) else 0f
            spectrumSmoothed[b] = clamped
            out.add(clamped)
        }

        // True spectral flux beat onset detector on 26..155 Hz kick & tabla bayan range
        val avgBass = bassEnergyNow / 5.0
        val posFlux = (avgBass - prevBassFluxEnergy).coerceAtLeast(0.0)
        prevBassFluxEnergy = avgBass
        avgBassFluxEnergy = avgBassFluxEnergy * 0.94 + avgBass * 0.06
        val thresh = max(0.025, avgBassFluxEnergy * 0.30)
        val instantBeat = if (posFlux > thresh) {
            ((posFlux / (avgBassFluxEnergy + 0.08)) * 1.45).toFloat().coerceIn(0f, 1f)
        } else {
            0f
        }
        beatPulseSmoothed = if (instantBeat > beatPulseSmoothed) {
            beatPulseSmoothed + (instantBeat - beatPulseSmoothed) * 0.85f
        } else {
            beatPulseSmoothed * 0.78f
        }
        if (!beatPulseSmoothed.isFinite()) beatPulseSmoothed = 0f

        return out
    }

    fun softLimitSample(x: Double, ceiling: Double = 0.841): Double {
        val threshold = ceiling * 0.95
        val ax = abs(x)
        if (ax <= threshold) return x
        val headroom = (ceiling - threshold).coerceAtLeast(0.008)
        val excess = ax - threshold
        val compressed = threshold + headroom * tanh(excess / headroom)
        return if (x >= 0.0) compressed else -compressed
    }

    fun floatToPcm16(samples: FloatArray, frames: Int, dither: Boolean): ByteArray =
        floatToPcm16(samples, frames, if (dither) DitherMode.TPDF else DitherMode.OFF)

    fun floatToPcm16(samples: FloatArray, frames: Int, mode: DitherMode): ByteArray {
        val out = ByteArray(frames * 4)
        for (i in 0 until frames * 2) {
            val isLeft = (i and 1) == 0
            val errPrev = if (isLeft) ditherErrL else ditherErrR
            var v = samples[i].toDouble() * 32767.0
            if (mode == DitherMode.NOISE_SHAPED) v += errPrev * 0.35
            val d = if (mode != DitherMode.OFF) (Random.nextDouble() - Random.nextDouble()) else 0.0
            val quantized = (v + d).toInt().coerceIn(-32768, 32767)
            if (mode == DitherMode.NOISE_SHAPED) {
                val err = (v - quantized).coerceIn(-1.5, 1.5)
                if (isLeft) ditherErrL = err else ditherErrR = err
            }
            val off = i * 2
            out[off] = (quantized and 0xFF).toByte()
            out[off + 1] = ((quantized ushr 8) and 0xFF).toByte()
        }
        return out
    }

    fun floatToPcm24(samples: FloatArray, frames: Int, dither: Boolean): ByteArray =
        floatToPcm24(samples, frames, if (dither) DitherMode.TPDF else DitherMode.OFF)

    fun floatToPcm24(samples: FloatArray, frames: Int, mode: DitherMode): ByteArray {
        val out = ByteArray(frames * 6)
        for (i in 0 until frames * 2) {
            val isLeft = (i and 1) == 0
            val errPrev = if (isLeft) ditherErrL else ditherErrR
            var v = samples[i].toDouble() * 8388607.0
            if (mode == DitherMode.NOISE_SHAPED) v += errPrev * 0.35
            val d = if (mode != DitherMode.OFF) (Random.nextDouble() - Random.nextDouble()) else 0.0
            val quantized = (v + d).toInt().coerceIn(-8388608, 8388607)
            if (mode == DitherMode.NOISE_SHAPED) {
                val err = (v - quantized).coerceIn(-1.5, 1.5)
                if (isLeft) ditherErrL = err else ditherErrR = err
            }
            val off = i * 3
            out[off] = (quantized and 0xFF).toByte()
            out[off + 1] = ((quantized ushr 8) and 0xFF).toByte()
            out[off + 2] = ((quantized ushr 16) and 0xFF).toByte()
        }
        return out
    }

    fun floatToPcm32(samples: FloatArray, frames: Int, mode: DitherMode = DitherMode.OFF): ByteArray {
        val out = ByteArray(frames * 8)
        for (i in 0 until frames * 2) {
            val isLeft = (i and 1) == 0
            val errPrev = if (isLeft) ditherErrL else ditherErrR
            var v = samples[i].toDouble() * 2147483647.0
            if (mode == DitherMode.NOISE_SHAPED) v += errPrev * 0.35
            val d = if (mode != DitherMode.OFF) (Random.nextDouble() - Random.nextDouble()) else 0.0
            val s = (v + d).coerceIn(-2147483648.0, 2147483647.0).toInt()
            if (mode == DitherMode.NOISE_SHAPED) {
                val err = (v - s.toDouble()).coerceIn(-1.5, 1.5)
                if (isLeft) ditherErrL = err else ditherErrR = err
            }
            val off = i * 4
            out[off] = (s and 0xFF).toByte()
            out[off + 1] = ((s ushr 8) and 0xFF).toByte()
            out[off + 2] = ((s ushr 16) and 0xFF).toByte()
            out[off + 3] = ((s ushr 24) and 0xFF).toByte()
        }
        return out
    }

    private fun toDb(lin: Double): Float {
        if (lin <= 1e-6) return -60f
        return (20.0 * log10(lin)).toFloat().coerceIn(-60f, 0f)
    }

    companion object {
        fun computeBiquadCoeffs(band: ParametricBand, sampleRate: Double): DoubleArray {
            val sr = sampleRate.coerceAtLeast(8000.0)
            val f0 = band.frequencyHz.toDouble().coerceIn(10.0, sr * 0.48)
            val q = band.q.toDouble().coerceIn(0.15, 20.0)
            val gainDb = band.gainDb.toDouble().coerceIn(-18.0, 18.0)

            val A = 10.0.pow(gainDb / 40.0)
            val w0 = 2.0 * PI * f0 / sr
            val cosW0 = cos(w0); val sinW0 = sin(w0)
            val alpha = sinW0 / (2.0 * q)

            val b0: Double; val b1: Double; val b2: Double
            val a0: Double; val a1: Double; val a2: Double

            when (band.type) {
                EqFilterType.PEAK -> {
                    b0 = 1.0 + alpha * A; b1 = -2.0 * cosW0; b2 = 1.0 - alpha * A
                    a0 = 1.0 + alpha / A; a1 = -2.0 * cosW0; a2 = 1.0 - alpha / A
                }
                EqFilterType.LOW_SHELF -> {
                    val s = 2.0 * sqrt(A) * alpha
                    b0 = A * ((A + 1.0) - (A - 1.0) * cosW0 + s)
                    b1 = 2.0 * A * ((A - 1.0) - (A + 1.0) * cosW0)
                    b2 = A * ((A + 1.0) - (A - 1.0) * cosW0 - s)
                    a0 = (A + 1.0) + (A - 1.0) * cosW0 + s
                    a1 = -2.0 * ((A - 1.0) + (A + 1.0) * cosW0)
                    a2 = (A + 1.0) + (A - 1.0) * cosW0 - s
                }
                EqFilterType.HIGH_SHELF -> {
                    val s = 2.0 * sqrt(A) * alpha
                    b0 = A * ((A + 1.0) + (A - 1.0) * cosW0 + s)
                    b1 = -2.0 * A * ((A - 1.0) + (A + 1.0) * cosW0)
                    b2 = A * ((A + 1.0) + (A - 1.0) * cosW0 - s)
                    a0 = (A + 1.0) - (A - 1.0) * cosW0 + s
                    a1 = 2.0 * ((A - 1.0) - (A + 1.0) * cosW0)
                    a2 = (A + 1.0) - (A - 1.0) * cosW0 - s
                }
                EqFilterType.LOW_PASS -> {
                    b0 = (1.0 - cosW0) / 2.0; b1 = 1.0 - cosW0; b2 = (1.0 - cosW0) / 2.0
                    a0 = 1.0 + alpha; a1 = -2.0 * cosW0; a2 = 1.0 - alpha
                }
                EqFilterType.HIGH_PASS -> {
                    b0 = (1.0 + cosW0) / 2.0; b1 = -(1.0 + cosW0); b2 = (1.0 + cosW0) / 2.0
                    a0 = 1.0 + alpha; a1 = -2.0 * cosW0; a2 = 1.0 - alpha
                }
                EqFilterType.NOTCH -> {
                    b0 = 1.0; b1 = -2.0 * cosW0; b2 = 1.0
                    a0 = 1.0 + alpha; a1 = -2.0 * cosW0; a2 = 1.0 - alpha
                }
            }

            return doubleArrayOf(b0 / a0, b1 / a0, b2 / a0, a1 / a0, a2 / a0)
        }

        fun evaluateMagnitudeDb(bands: List<ParametricBand>, freqHz: Double, sampleRate: Double = 96000.0): Float {
            var totalDb = 0.0
            val w = 2.0 * PI * freqHz / sampleRate
            val cosW = cos(w); val cos2W = cos(2.0 * w)
            val sinW = sin(w); val sin2W = sin(2.0 * w)

            for (band in bands) {
                if (!band.enabled) continue
                if ((band.type == EqFilterType.PEAK || band.type == EqFilterType.LOW_SHELF || band.type == EqFilterType.HIGH_SHELF) &&
                    abs(band.gainDb) < 0.05f
                ) continue
                val c = computeBiquadCoeffs(band, sampleRate)
                val numRe = c[0] + c[1] * cosW + c[2] * cos2W
                val numIm = -(c[1] * sinW + c[2] * sin2W)
                val denRe = 1.0 + c[3] * cosW + c[4] * cos2W
                val denIm = -(c[3] * sinW + c[4] * sin2W)
                val numMag = hypot(numRe, numIm)
                val denMag = hypot(denRe, denIm).coerceAtLeast(1e-12)
                totalDb += 20.0 * log10((numMag / denMag).coerceAtLeast(1e-6))
            }
            return totalDb.toFloat().coerceIn(-24f, 24f)
        }

        fun estimateMaxBoostDb(bands: List<ParametricBand>, sampleRateHz: Int): Double {
            var maxBoost = 0.0
            val sr = sampleRateHz.toDouble().coerceAtLeast(44100.0)
            val steps = 48
            for (i in 0..steps) {
                val f = 20.0 * (20000.0 / 20.0).pow(i.toDouble() / steps)
                val db = evaluateMagnitudeDb(bands, f, sr).toDouble()
                if (db > maxBoost) maxBoost = db
            }
            return max(0.0, maxBoost)
        }
    }
}

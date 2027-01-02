package com.auradac.player.audio.model

enum class AudioFormatType(val label: String, val isLossless: Boolean) {
    FLAC("FLAC", true),
    WAV("WAV", true),
    ALAC("ALAC", true),
    AIFF("AIFF", true),
    DSF("DSD (DSF)", true),
    DFF("DSD (DFF)", true),
    MP3("MP3", false),
    AAC("AAC", false),
    OGG("OGG", false),
    OPUS("OPUS", false),
    UNKNOWN("AUDIO", false);

    val isDsd: Boolean get() = this == DSF || this == DFF

    companion object {
        fun fromExtension(ext: String): AudioFormatType = when (ext.lowercase()) {
            "flac" -> FLAC
            "wav", "wave", "rf64" -> WAV
            "alac" -> ALAC
            "aif", "aiff", "aifc" -> AIFF
            "dsf" -> DSF
            "dff" -> DFF
            "mp3" -> MP3
            "aac", "m4a" -> AAC
            "ogg", "oga" -> OGG
            "opus" -> OPUS
            else -> UNKNOWN
        }
    }
}

enum class ReplayGainMode(val label: String) {
    OFF("Off"),
    TRACK("Track"),
    ALBUM("Album")
}

enum class OutputRouteMode(val label: String) {
    BIT_PERFECT("Bit-Perfect"),
    DIRECT_USB("Direct Hi-Res"),
    DSP_PIPELINE("DSP Pipeline"),
    SYSTEM_AUDIO("System Audio")
}

enum class DacBufferProfile(val label: String, val multiplier: Int, val description: String) {
    LOW_LATENCY("Low", 2, "Snappy response (2x min buffer)"),
    BALANCED("Balanced", 4, "Clean everyday playback (4x min buffer)"),
    SAFE_ANTI_DROP("Safe", 6, "Zero crackle on Hi-Res/DSD (6x min buffer)"),
    ULTRA_STABLE("Ultra", 8, "Maximum dropout protection (8x min buffer)")
}

enum class SampleRatePolicy(val label: String, val fixedRateHz: Int = 0) {
    NATIVE_MATCH("Native (Auto)", 0),
    INTEGER_2X("2× Oversample", -2),
    MAX_DAC_RATE("Max DAC Rate", -1),
    HZ_48000("48 kHz", 48000),
    HZ_96000("96 kHz", 96000),
    HZ_192000("192 kHz", 192000)
}

enum class DacPerformanceMode(val label: String, val description: String) {
    BALANCED("Standard", "Best stability for Hi-Res & USB DAC streaming"),
    LOW_LATENCY("Low Latency", "Faster AudioTrack scheduling for snappy response"),
    POWER_SAVING("Eco", "Lower CPU wake-ups for longest battery playback")
}

enum class DitherMode(val label: String, val description: String) {
    OFF("Off", "Truncate without dither (best only for 32-bit Float)"),
    TPDF("TPDF", "Classic triangular PDF dither for clean low-level detail"),
    NOISE_SHAPED("Noise-Shaped", "Pushes quantization noise into ultrasonic range")
}

enum class BitDepthPreference(val label: String, val bits: Int = 0) {
    AUTO_NATIVE("Auto", 0),
    PCM_16("16-bit", 16),
    PCM_24("24-bit", 24),
    PCM_32_FLOAT("32-bit/Float", 32)
}

enum class VolumeControlMode(val label: String) {
    SYSTEM("System"),
    PRECISION_DSP("64-bit dB")
}

enum class DigitalFilterMode(val label: String, val description: String) {
    LINEAR_FAST("Linear Fast", "Transparent reference response (zero tilt)"),
    LINEAR_SLOW("Linear Slow", "Gentle air roll-off for smoother cymbals"),
    MINIMUM_PHASE("Min Phase", "Tighter transient punch, reduced pre-ringing"),
    WARM_NOS("Warm NOS", "Analog Non-Oversampling relaxed treble curve"),
    APODIZING("Apodizing", "Suppresses steep pre-ringing on hot studio masters"),
    SUPER_SLOW("Super Slow", "Ultra-relaxed vintage R-2R analog top-end")
}

enum class PolarityMode(val label: String) {
    NORMAL("Normal"),
    INVERT_BOTH("Both 180°"),
    INVERT_LEFT("L 180°"),
    INVERT_RIGHT("R 180°")
}

enum class ChannelRouteMode(val label: String) {
    STEREO("Stereo"),
    SWAP_LR("Swap L↔R"),
    MONO_SUM("Mono"),
    LEFT_ONLY("L Only"),
    RIGHT_ONLY("R Only")
}

enum class RoomAmbienceMode(val label: String, val description: String) {
    OFF("Off", "Direct dry signal with no room reflections"),
    STUDIO("Studio", "Tight near-field acoustic booth (8 ms reflections)"),
    HALL("Hall", "Warm concert hall sense of space (19 ms)"),
    CLUB("Club", "Intimate punchy live venue ambience (13 ms)")
}

enum class ResampleQuality(val label: String, val description: String) {
    STANDARD("Standard", "Low CPU usage for long battery playback"),
    HIGH("High (64-bit)", "Precision double-precision filtering"),
    STUDIO("Studio Ultra", "Maximum headroom + ultrasonic imaging guard")
}

enum class SpatialAudioMode(val label: String, val badge: String, val description: String) {
    OFF("Off", "STEREO", "Pure stereo / bit-perfect playback"),
    SURROUND_5_1("5.1 Surround", "5.1 DSP", "Binaural 5.1 virtualization (Front L/R, Center vocal, LFE sub, Ls/Rs rear)"),
    DOLBY_ATMOS("Atmos 3D Spatial", "ATMOS 3D*", "Cinema 3D overhead height reflections, deep LFE & wide object dome (*DSP virtualization)")
}

enum class BtUpscaleMode(val label: String, val badge: String, val description: String) {
    OFF("Off", "OFF", "No Bluetooth harmonic upscaling"),
    AUTO("Auto BT", "BT AUTO", "Auto-enhances whenever any Bluetooth headphones, neckband or TWS connects"),
    BUDGET_TWS("Budget TWS", "TWS PRO", "Maximum rescue for cheap TWS: tight bass, clear vocals, crisp air & anti-clip"),
    HIRES_AIR("Hi-Res Air", "BT AIR", "SBR harmonic treble recovery & wide stage for AAC/aptX/LDAC TWS"),
    VOCAL_CLEAR("Vocal & Bass", "BT V+", "De-mudded codec boxiness, crisp vocal focus & controlled bass punch")
}

enum class GainStageMode(val label: String, val gainDb: Float, val description: String) {
    SENSITIVE_IEM("IEM (-6 dB)", -6f, "Ultra-low noise floor for sensitive BA/dynamic IEMs"),
    PLANAR_IEM("Planar (-2.5 dB)", -2.5f, "Extra zero-distortion headroom for Planar Magnetic IEMs"),
    STANDARD("Standard (0 dB)", 0f, "Pure unity reference level"),
    CCA_PLA13_DRIVE("PLA13 Clean (0 dB)", 0.0f, "Pure zero-distortion unity drive tuned for CCA PLA13 13.2mm planar IEM"),
    HIGH_IMPEDANCE("High-Z (+2 dB)", 2f, "Guarded extra drive for 150–300Ω cans (anti-clip protected)")
}

enum class EqFilterType(val label: String, val shortLabel: String) {
    PEAK("Peaking", "PK"),
    LOW_SHELF("Low Shelf", "LS"),
    HIGH_SHELF("High Shelf", "HS"),
    LOW_PASS("Low Pass", "LP"),
    HIGH_PASS("High Pass", "HP"),
    NOTCH("Notch", "NT")
}

data class ParametricBand(
    val index: Int,
    val enabled: Boolean = true,
    val type: EqFilterType = EqFilterType.PEAK,
    val frequencyHz: Float,
    val gainDb: Float = 0f,
    val q: Float = 1.41f
)

data class EqPreset(
    val name: String,
    val isBuiltIn: Boolean = true,
    val preampDb: Float = 0f,
    val bands: List<ParametricBand>
)

data class DacDeviceProfile(
    val vidPid: String,
    val name: String,
    val bitPerfectMode: Boolean,
    val dopEnabled: Boolean,
    val bufferProfile: DacBufferProfile,
    val gainStageMode: GainStageMode,
    val digitalFilterMode: DigitalFilterMode = DigitalFilterMode.LINEAR_FAST,
    val punchModeEnabled: Boolean = false,
    val clarityModeEnabled: Boolean = false,
    val stereoWidthPercent: Int = 100,
    val ditherMode: DitherMode = DitherMode.TPDF,
    val performanceMode: DacPerformanceMode = DacPerformanceMode.BALANCED
)

data class DspSettings(
    val enabled: Boolean = false,
    val bitPerfectMode: Boolean = true,
    val dopEnabled: Boolean = true,
    val dsdTargetSampleRate: Int = 88200,
    val dsdGainDb: Float = 3f,
    val ditherEnabled: Boolean = true,
    val ditherMode: DitherMode = DitherMode.TPDF,
    val preampDb: Float = 0f,
    val autoPreamp: Boolean = true,
    val softLimiterEnabled: Boolean = true,
    val truePeakLimiterEnabled: Boolean = true,
    val subBassGuardEnabled: Boolean = true,
    val punchModeEnabled: Boolean = false, // Tabla snap & Jhenkar sparkle enhancer
    val clarityModeEnabled: Boolean = false,
    val stereoWidthPercent: Int = 100, // 50..150% Mid/Side soundstage width
    val bassMonoAnchorEnabled: Boolean = true, // Keeps <110 Hz centered during stereo widening
    val dcBlockerEnabled: Boolean = true,
    val antiPopRampEnabled: Boolean = true,
    val balance: Float = 0f,
    val crossfeedEnabled: Boolean = false,
    val crossfeedStrength: Float = 0.35f,
    // Premium DAC & Mastering Controls
    val digitalFilterMode: DigitalFilterMode = DigitalFilterMode.LINEAR_FAST,
    val gainStageMode: GainStageMode = GainStageMode.STANDARD,
    val tubeWarmthPercent: Int = 0, // 0..40% even-harmonic analog warmth
    val sibilanceGuardEnabled: Boolean = false, // 7.6 kHz notch to tame sharp planar treble peaks (CCA PLA13)
    val harmonicAirEnabled: Boolean = false, // 13.5 kHz airy micro-detail shelf
    val dacFullPowerEnabled: Boolean = false, // Full-potential DAC output drive + 32-bit/max clean headroom
    val spatialMode: SpatialAudioMode = SpatialAudioMode.OFF,
    val spatialStrengthPercent: Int = 75, // 20..100% spatial ambience mix
    val phaseInvert: Boolean = false,
    val swapChannels: Boolean = false,
    val monoSum: Boolean = false,
    // Extended Pro USB DAC & Mastering DSP Suite (GramoFi v2.1.0)
    val subSonicFreqHz: Int = 0,               // 0=use subBassGuard, 20/30/40/50 Hz precision HPF
    val ultrasonicFilterEnabled: Boolean = false, // 22 kHz low-pass imaging noise guard
    val loudnessContourEnabled: Boolean = false,  // ISO 226 dynamic warmth contour
    val nightDrcEnabled: Boolean = false,         // Gentle night RMS dynamics leveler
    val vocalFocusEnabled: Boolean = false,       // +1.8 dB @ 1.8 kHz vocal presence
    val vinylWarmthEnabled: Boolean = false,      // Analog turntable console warmth + tape sheen
    val tiltEqDb: Float = 0f,                     // -3..+3 dB Baxandall spectral tilt EQ
    val transientPunchPercent: Int = 0,           // 0..100% micro-dynamic attack enhancer
    val bassHarmonicsPercent: Int = 0,            // 0..100% psychoacoustic missing-fundamental bass
    val roomAmbienceMode: RoomAmbienceMode = RoomAmbienceMode.OFF,
    val midGainDb: Float = 0f,                    // -3..+3 dB M/S center trim
    val sideGainDb: Float = 0f,                   // -3..+3 dB M/S side width trim
    val channelDelayUs: Int = 0,                  // -500..+500 us L/R time alignment
    val polarityMode: PolarityMode = PolarityMode.NORMAL,
    val channelRouteMode: ChannelRouteMode = ChannelRouteMode.STEREO,
    val lowJitterPllEnabled: Boolean = true,      // Steady clock-lock buffer discipline
    val resampleQuality: ResampleQuality = ResampleQuality.HIGH,
    val peakHoldEnabled: Boolean = true,          // Analog meter peak hold display
    // Hi-Res Upsampling & Extra Pro DAC Mastering (GramoFi v2.4.0)
    val hiResUpsampleEnabled: Boolean = true,     // Converts 44.1/48 kHz songs to 88.2/96/192 kHz Hi-Res float
    val hiResUpsampleTargetHz: Int = 0,           // 0 = Auto integer 2x (44.1->88.2, 48->96), or 96000 / 192000
    val deClipperEnabled: Boolean = true,         // Smooth cubic peak restoration for hot MP3/AAC tracks
    val exciterPercent: Int = 0,                  // 0..100% >3.8 kHz harmonic clarity exciter
    val haasDepthPercent: Int = 0,                // 0..100% sub-ms stereo micro-depth imaging
    val boxCutEnabled: Boolean = false,           // -1.8 dB @ 340 Hz Q=1.8 low-mid mud/boxiness cleaner
    val dynamicBassPercent: Int = 0,              // 0..100% envelope-aware distortion-free bass lift
    val safeHearingDb: Int = 0,                   // 0, -3, -6 dB gentle IEM fatigue ceiling
    val usbHighPriorityEnabled: Boolean = true,   // Strict URGENT_AUDIO USB thread priority
    val rememberPerDacProfile: Boolean = true,
    // Screen-off OLED Gesture Mode
    val autoScreenOffGesture: Boolean = true,
    // Apple-inspired Liquid Glass Appearance (GramoFi v2.5.0 / v2.7.0)
    val glassClarityPercent: Int = 45,          // 10=Crystal Clear, 45=Liquid Balanced, 100=Tinted Frosted
    val liquidRefractionEnabled: Boolean = true, // Live curved rim caustics & specular meniscus highlights
    val glassTintTheme: Int = 0,                // 0=Adaptive Sapphire, 1=Crystal Silver, 2=Emerald, 3=Amethyst
    val displayGlassMode: Int = 0,              // 0=Adaptive Blur, 1=Dark Blur, 2=AMOLED True-Black Glass
    // TWS & Bluetooth Hi-Res Upscaler (GramoFi v2.6.2)
    val btUpscaleMode: BtUpscaleMode = BtUpscaleMode.AUTO,
    val btUpscaleStrengthPercent: Int = 80,     // 20..100% harmonic reconstruction intensity
    // New USB DAC Sound Refinements (GramoFi v2.7.0)
    val detailRestorePercent: Int = 0,          // 0..100% micro-dynamic pluck/tabla transient restorer
    val binauralFocusEnabled: Boolean = false,  // Center-only 2.2 kHz vocal/image coherency lock
    val replayGainMode: ReplayGainMode = ReplayGainMode.OFF,
    val replayGainPreampDb: Float = 0f,
    val crossfadeSeconds: Float = 0f,
    val gaplessEnabled: Boolean = true,
    val bufferProfile: DacBufferProfile = DacBufferProfile.SAFE_ANTI_DROP,
    val performanceMode: DacPerformanceMode = DacPerformanceMode.BALANCED,
    val sampleRatePolicy: SampleRatePolicy = SampleRatePolicy.NATIVE_MATCH,
    val bitDepthPreference: BitDepthPreference = BitDepthPreference.AUTO_NATIVE,
    val autoPauseOnDacUnplug: Boolean = true,
    val autoResumeOnDacPlug: Boolean = false,
    val volumeMode: VolumeControlMode = VolumeControlMode.SYSTEM,
    val softwareVolumeDb: Float = 0f,
    val maxVolumeLimitPercent: Int = 100,
    val isMuted: Boolean = false,
    val activePresetName: String = "Flat",
    val bands: List<ParametricBand> = defaultEqBands()
)

fun defaultEqBands(): List<ParametricBand> = listOf(
    ParametricBand(0, true, EqFilterType.LOW_SHELF, 32f, 0f, 0.71f),
    ParametricBand(1, true, EqFilterType.PEAK, 64f, 0f, 1.41f),
    ParametricBand(2, true, EqFilterType.PEAK, 125f, 0f, 1.41f),
    ParametricBand(3, true, EqFilterType.PEAK, 250f, 0f, 1.41f),
    ParametricBand(4, true, EqFilterType.PEAK, 500f, 0f, 1.41f),
    ParametricBand(5, true, EqFilterType.PEAK, 1000f, 0f, 1.41f),
    ParametricBand(6, true, EqFilterType.PEAK, 2000f, 0f, 1.41f),
    ParametricBand(7, true, EqFilterType.PEAK, 4000f, 0f, 1.41f),
    ParametricBand(8, true, EqFilterType.PEAK, 8000f, 0f, 1.41f),
    ParametricBand(9, true, EqFilterType.HIGH_SHELF, 16000f, 0f, 0.71f)
)

data class SignalPathInfo(
    val sourceFormat: String = "—",
    val sourceRateHz: Int = 0,
    val sourceBitDepth: Int = 0,
    val isDsd: Boolean = false,
    val dsdRateLabel: String = "",
    val processingMode: String = "Idle",
    val outputRoute: OutputRouteMode = OutputRouteMode.SYSTEM_AUDIO,
    val outputDeviceName: String = "Internal Speaker",
    val outputRateHz: Int = 0,
    val outputBitDepth: Int = 0,
    val bufferLatencyMs: Int = 0,
    val bufferHealthPercent: Int = 100,
    val underrunCount: Int = 0,
    val isBitPerfectActive: Boolean = false,
    val isDopActive: Boolean = false,
    val isUsbDacConnected: Boolean = false,
    val isBluetoothConnected: Boolean = false,
    val btUpscaleActive: Boolean = false,
    val btUpscaleBadge: String = "",
    val isResampled: Boolean = false,
    val antiClipActive: Boolean = true,
    val isoSyncMode: String = "—",
    val performanceModeLabel: String = "Standard"
)

data class MeterLevels(
    val rmsLeftDb: Float = -60f,
    val rmsRightDb: Float = -60f,
    val peakLeftDb: Float = -60f,
    val peakRightDb: Float = -60f,
    val truePeakDb: Float = -60f,
    val isClipping: Boolean = false,
    val clipEventsCount: Int = 0,
    val ispEventsCount: Int = 0,
    val limiterGainReductionDb: Float = 0f,
    val phaseCorrelation: Float = 1f,
    val crestFactorDb: Float = 0f,
    val beatPulse: Float = 0f,
    val spectrum: List<Float> = List(28) { 0f }
)

data class TrackMetadata(
    val title: String? = null,
    val artist: String? = null,
    val album: String? = null,
    val albumArtist: String? = null,
    val trackNumber: Int = 0,
    val discNumber: Int = 1,
    val year: Int = 0,
    val genre: String? = null,
    val composer: String? = null,
    val format: AudioFormatType = AudioFormatType.UNKNOWN,
    val sampleRateHz: Int = 0,
    val bitDepth: Int = 0,
    val channels: Int = 2,
    val bitrateKbps: Int = 0,
    val durationMs: Long = 0L,
    val dsdRateHz: Int = 0,
    val replayGainTrackDb: Float? = null,
    val replayGainAlbumDb: Float? = null,
    val replayGainTrackPeak: Float? = null,
    val replayGainAlbumPeak: Float? = null,
    val artworkBytes: ByteArray? = null,
    val artworkMimeType: String? = null
) {
    val isHiRes: Boolean
        get() = format.isDsd || (format.isLossless && (sampleRateHz > 48000 || bitDepth > 16))
}

fun formatSampleRate(rateHz: Int): String = when {
    rateHz <= 0 -> "—"
    rateHz >= 1_000_000 -> {
        val mhz = rateHz / 1_000_000.0
        String.format(java.util.Locale.US, "%.2f MHz", mhz)
    }
    rateHz % 1000 == 0 -> "${rateHz / 1000} kHz"
    else -> String.format(java.util.Locale.US, "%.1f kHz", rateHz / 1000.0)
}

fun formatDsdLabel(dsdRateHz: Int): String = when {
    dsdRateHz >= 20_000_000 -> "DSD512"
    dsdRateHz >= 10_000_000 -> "DSD256"
    dsdRateHz >= 5_000_000 -> "DSD128"
    dsdRateHz >= 2_500_000 -> "DSD64"
    dsdRateHz > 0 -> "DSD"
    else -> ""
}

fun formatDuration(ms: Long): String {
    if (ms <= 0L) return "0:00"
    val totalSec = ms / 1000L
    val hours = totalSec / 3600L
    val mins = (totalSec % 3600L) / 60L
    val secs = totalSec % 60L
    return if (hours > 0) {
        String.format(java.util.Locale.US, "%d:%02d:%02d", hours, mins, secs)
    } else {
        String.format(java.util.Locale.US, "%d:%02d", mins, secs)
    }
}

fun formatShortBadge(format: AudioFormatType, sampleRateHz: Int, bitDepth: Int, dsdRateHz: Int): String {
    if (format.isDsd && dsdRateHz > 0) return formatDsdLabel(dsdRateHz)
    val rateStr = when {
        sampleRateHz >= 1000 -> if (sampleRateHz % 1000 == 0) "${sampleRateHz / 1000}" else String.format(java.util.Locale.US, "%.1f", sampleRateHz / 1000.0)
        else -> ""
    }
    return when {
        bitDepth > 0 && rateStr.isNotEmpty() -> "$bitDepth/$rateStr"
        else -> format.label
    }
}

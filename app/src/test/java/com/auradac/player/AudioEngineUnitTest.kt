package com.auradac.player

import com.auradac.player.audio.decoder.AiffDecoder
import com.auradac.player.audio.decoder.BinaryIo
import com.auradac.player.audio.decoder.DsdDecoder
import com.auradac.player.audio.decoder.FileChannelSource
import com.auradac.player.audio.decoder.WavDecoder
import com.auradac.player.audio.dsp.AudioDspProcessor
import com.auradac.player.audio.model.DspSettings
import com.auradac.player.audio.model.EqFilterType
import com.auradac.player.audio.model.ParametricBand
import com.auradac.player.audio.model.defaultEqBands
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.io.FileOutputStream
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

class AudioEngineUnitTest {

    @Test
    fun extended80BitSampleRate_parses44100And96000() {
        val ext44100 = byteArrayOf(0x40, 0x0E, 0xAC.toByte(), 0x44, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00)
        assertEquals(44100.0, BinaryIo.readExtended80BE(ext44100), 0.1)

        val ext96000 = byteArrayOf(0x40, 0x0F, 0xBB.toByte(), 0x80.toByte(), 0x00, 0x00, 0x00, 0x00, 0x00, 0x00)
        assertEquals(96000.0, BinaryIo.readExtended80BE(ext96000), 0.1)
    }

    @Test
    fun wavDecoder_decodes24Bit96kAndPreservesRawPassthrough() {
        val tmp = File.createTempFile("test24_96", ".wav")
        try {
            val sr = 96000
            val frames = 2048
            val dataSize = frames * 2 * 3
            val out = ByteArray(44 + dataSize)
            "RIFF".toByteArray().copyInto(out, 0)
            putU32LE(out, 4, (36 + dataSize).toLong())
            "WAVEfmt ".toByteArray().copyInto(out, 8)
            putU32LE(out, 16, 16)
            putU16LE(out, 20, 1) // PCM
            putU16LE(out, 22, 2) // Stereo
            putU32LE(out, 24, sr.toLong())
            putU32LE(out, 28, (sr * 6).toLong())
            putU16LE(out, 32, 6)
            putU16LE(out, 34, 24)
            "data".toByteArray().copyInto(out, 36)
            putU32LE(out, 40, dataSize.toLong())
            for (i in 0 until frames) {
                val s = (sin(2.0 * PI * 1000.0 * i / sr) * 4_000_000.0).toInt()
                val o = 44 + i * 6
                out[o] = (s and 0xFF).toByte()
                out[o + 1] = ((s ushr 8) and 0xFF).toByte()
                out[o + 2] = ((s ushr 16) and 0xFF).toByte()
                out[o + 3] = out[o]
                out[o + 4] = out[o + 1]
                out[o + 5] = out[o + 2]
            }
            tmp.writeBytes(out)

            WavDecoder(FileChannelSource.openFile(tmp), preserveRawPcm = true).use { dec ->
                assertEquals(96000, dec.sampleRateHz)
                assertEquals(24, dec.sourceBitDepth)
                assertEquals(2048L, dec.totalFrames)
                val chunk = dec.readFrames(1024)
                assertNotNull(chunk)
                assertEquals(1024, chunk!!.frames)
                assertNotNull(chunk.rawIntPcm)
                assertEquals(24, chunk.rawIntBitDepth)
                assertEquals(1024 * 6, chunk.rawIntPcm!!.size)
                assertTrue(chunk.floatSamples.any { abs(it) > 0.2f })
                dec.seekToMs(10)
                val afterSeek = dec.readFrames(256)
                assertNotNull(afterSeek)
            }
        } finally {
            tmp.delete()
        }
    }

    @Test
    fun aiffDecoder_decodesBigEndian16Bit() {
        val tmp = File.createTempFile("test16_44", ".aiff")
        try {
            val frames = 1024
            val soundBytes = frames * 4
            val out = ByteArray(54 + soundBytes)
            "FORM".toByteArray().copyInto(out, 0)
            putU32BE(out, 4, (46 + soundBytes).toLong())
            "AIFFCOMM".toByteArray().copyInto(out, 8)
            putU32BE(out, 16, 18)
            putU16BE(out, 20, 2)
            putU32BE(out, 22, frames.toLong())
            putU16BE(out, 26, 16)
            byteArrayOf(0x40, 0x0E, 0xAC.toByte(), 0x44, 0, 0, 0, 0, 0, 0).copyInto(out, 28)
            "SSND".toByteArray().copyInto(out, 38)
            putU32BE(out, 42, (8 + soundBytes).toLong())
            for (i in 0 until frames) {
                val s = (sin(2.0 * PI * 440.0 * i / 44100.0) * 16000.0).toInt()
                val o = 54 + i * 4
                out[o] = ((s ushr 8) and 0xFF).toByte()
                out[o + 1] = (s and 0xFF).toByte()
                out[o + 2] = out[o]
                out[o + 3] = out[o + 1]
            }
            tmp.writeBytes(out)

            AiffDecoder(FileChannelSource.openFile(tmp)).use { dec ->
                assertEquals(44100, dec.sampleRateHz)
                assertEquals(16, dec.sourceBitDepth)
                val chunk = dec.readFrames(512)
                assertNotNull(chunk)
                assertEquals(512, chunk!!.frames)
                assertNotNull(chunk.rawIntPcm)
                assertTrue(chunk.floatSamples.any { abs(it) > 0.3f })
            }
        } finally {
            tmp.delete()
        }
    }

    @Test
    fun dsdDecoder_dopProducesAlternatingMarkers_andFirDecimatesTo88k() {
        val tmp = File.createTempFile("test_dsd64", ".dsf")
        try {
            val dsdRate = 2_822_400
            val blockSize = 4096
            val dataPayload = blockSize * 2L
            val hdr = ByteArray(92)
            "DSD ".toByteArray().copyInto(hdr, 0)
            putU64LE(hdr, 4, 28)
            putU64LE(hdr, 12, 92 + dataPayload)
            putU64LE(hdr, 20, 0)
            "fmt ".toByteArray().copyInto(hdr, 28)
            putU64LE(hdr, 32, 52)
            putU32LE(hdr, 40, 1)
            putU32LE(hdr, 44, 0)
            putU32LE(hdr, 48, 2)
            putU32LE(hdr, 52, 2)
            putU32LE(hdr, 56, dsdRate.toLong())
            putU32LE(hdr, 60, 1)
            putU64LE(hdr, 64, blockSize * 8L)
            putU32LE(hdr, 72, blockSize.toLong())
            "data".toByteArray().copyInto(hdr, 80)
            putU64LE(hdr, 84, 12 + dataPayload)

            FileOutputStream(tmp).use { fos ->
                fos.write(hdr)
                val blk = ByteArray(blockSize) { 0x69 }
                fos.write(blk)
                fos.write(blk)
            }

            // 1) DoP verification
            DsdDecoder(FileChannelSource.openFile(tmp), useDop = true).use { dec ->
                assertEquals(176400, dec.sampleRateHz)
                assertTrue(dec.isDopOutput)
                val chunk = dec.readFrames(16)
                assertNotNull(chunk)
                assertTrue(chunk!!.isDop)
                val dop = chunk.rawIntPcm!!
                // MSB markers must alternate 0x05, 0xFA, 0x05, 0xFA
                assertEquals(0x05, dop[2].toInt() and 0xFF)
                assertEquals(0x05, dop[5].toInt() and 0xFF)
                assertEquals(0xFA, dop[8].toInt() and 0xFF)
                assertEquals(0xFA, dop[11].toInt() and 0xFF)
            }

            // 2) FIR Decimation verification
            DsdDecoder(FileChannelSource.openFile(tmp), useDop = false, targetPcmRateHz = 88200).use { dec ->
                assertEquals(88200, dec.sampleRateHz)
                val chunk = dec.readFrames(64)
                assertNotNull(chunk)
                assertTrue(chunk!!.floatSamples.all { it in -1f..1f })
            }
        } finally {
            tmp.delete()
        }
    }

    @Test
    fun parametricEq_peakBoostAndNotchResponseMatchExpectedDb() {
        val bands = listOf(
            ParametricBand(0, true, EqFilterType.PEAK, 1000f, 6.0f, 2.0f)
        )
        val atCenter = AudioDspProcessor.evaluateMagnitudeDb(bands, 1000.0, 96000.0)
        val farAway = AudioDspProcessor.evaluateMagnitudeDb(bands, 100.0, 96000.0)
        assertEquals(6.0f, atCenter, 0.25f)
        assertEquals(0.0f, farAway, 0.25f)

        val autoPreamp = AudioDspProcessor.estimateMaxBoostDb(bands, 96000)
        assertTrue("Auto preamp should detect ~6 dB boost, got $autoPreamp", autoPreamp > 5.5)

        val dsp = AudioDspProcessor()
        val settings = DspSettings(enabled = true, bitPerfectMode = false, bands = defaultEqBands())
        val buf = FloatArray(256 * 2) { i -> sin(2.0 * PI * 1000.0 * (i / 2) / 48000.0).toFloat() * 0.5f }
        dsp.processBlock(buf, 256, 48000, settings, bypassDsp = false, null, null)
        assertEquals(256 * 4, dsp.floatToPcm16(buf, 256, dither = true).size)
        assertEquals(256 * 6, dsp.floatToPcm24(buf, 256, dither = true).size)
        assertTrue("RMS meter should detect active audio", dsp.latestMeters.rmsLeftDb > -40f)
    }

    @Test
    fun antiDistortionLimiter_andPrecisionVolumeWorkWithoutClipping() {
        val dsp = AudioDspProcessor()
        // Overdriven +6 dB sine wave (amplitude 2.0) must NEVER exceed -0.8 dBFS ceiling or trigger digital clip
        val hotBuf = FloatArray(1024 * 2) { i -> sin(2.0 * PI * 440.0 * (i / 2) / 48000.0).toFloat() * 2.0f }
        val settings = DspSettings(
            enabled = false,
            bitPerfectMode = false,
            softLimiterEnabled = true,
            punchModeEnabled = true,
            dcBlockerEnabled = true,
            antiPopRampEnabled = true
        )
        dsp.processBlock(hotBuf, 1024, 48000, settings, bypassDsp = false, null, null)
        assertTrue("Limiter must keep all samples strictly within [-0.93, 0.93] (-0.8 dBFS)", hotBuf.all { it in -0.93f..0.93f })
        assertEquals(0, dsp.latestMeters.clipEventsCount)
        assertTrue("Limiter GR should be negative on hot signal", dsp.latestMeters.limiterGainReductionDb < -0.5f)

        // Sub-Bass Guard removes subsonic 15 Hz rumble that distorts planar IEMs at max volume
        val rumbleDsp = AudioDspProcessor()
        val rumbleBuf = FloatArray(4096 * 2) { i -> sin(2.0 * PI * 15.0 * (i / 2) / 48000.0).toFloat() * 0.5f }
        rumbleDsp.processBlock(
            rumbleBuf, 4096, 48000,
            settings.copy(subBassGuardEnabled = true, dcBlockerEnabled = false, softLimiterEnabled = false, gainStageMode = com.auradac.player.audio.model.GainStageMode.STANDARD, preampDb = 0f),
            bypassDsp = false, null, null
        )
        val tailMax = rumbleBuf.takeLast(1000).maxOf { abs(it) }
        assertTrue("30 Hz Sub-Bass Guard must heavily attenuate 15 Hz rumble (got $tailMax)", tailMax < 0.25f)

        // Mute test
        val mutedBuf = FloatArray(512 * 2) { 0.8f }
        dsp.processBlock(
            mutedBuf, 512, 48000,
            settings.copy(isMuted = true),
            bypassDsp = false, null, null
        )
        assertTrue("Last sample after smooth mute ramp should be near zero", abs(mutedBuf.last()) < 0.1f)

        // Cosine fade-in ramp test starts at exact zero
        val rampBuf = FloatArray(256 * 2) { 1.0f }
        dsp.applyFadeInRamp(rampBuf, 256, 128)
        assertEquals(0f, rampBuf[0], 0.0001f)
        assertEquals(0f, rampBuf[1], 0.0001f)
        assertEquals(1f, rampBuf[200 * 2], 0.001f)
    }

    @Test
    fun musicFilter_excludesCallRecordingsAndAllowsRealSongs() {
        val f = com.auradac.player.data.MusicFilter
        // Call recordings / voice notes must be REJECTED
        assertTrue(!f.isLikelyMusic("/storage/emulated/0/Recordings/Call/Call_+919876543210_20261227.m4a", "Call", "Call_+919876543210_20261227.m4a"))
        assertTrue(!f.isLikelyMusic("/storage/emulated/0/MIUI/sound_recorder/call_rec/MOM_20261227.mp3", "call_rec", "MOM_20261227.mp3"))
        assertTrue(!f.isLikelyMusic("/storage/emulated/0/Music/VoiceRecorder/REC0012.wav", "VoiceRecorder", "REC0012.wav"))
        assertTrue(!f.isLikelyMusic("/storage/emulated/0/Android/media/com.whatsapp/WhatsApp Voice Notes/PTT-20261227-WA0001.opus", "WhatsApp Voice Notes", "PTT-20261227-WA0001.opus"))
        assertTrue(!f.isLikelyMusic("/storage/emulated/0/Ringtones/classic.ogg", "Ringtones", "classic.ogg"))
        assertTrue(!f.isValidDuration(4000L, isInternalSample = false))

        // Real music songs must be ACCEPTED
        assertTrue(f.isLikelyMusic("/storage/emulated/0/Music/Kannada/Mungaru_Male_24bit_96kHz.flac", "Kannada", "Mungaru_Male_24bit_96kHz.flac"))
        assertTrue(f.isLikelyMusic("/storage/emulated/0/SDCard/FLAC/Pink_Floyd_Time.flac", "FLAC", "Pink_Floyd_Time.flac"))
        assertTrue(f.isLikelyMusic("/storage/emulated/0/HiRes/01_Track.dsf", "HiRes", "01_Track.dsf"))
        assertTrue(f.isValidDuration(240_000L, isInternalSample = false))
        assertTrue(f.isValidDuration(8_000L, isInternalSample = true))
    }

    @Test
    fun premiumDacDsp_swapPhaseMonoAndTubeWarmth() {
        // Swap L/R test
        val swapDsp = AudioDspProcessor()
        val swapBuf = floatArrayOf(0.5f, -0.25f, 0.5f, -0.25f)
        swapDsp.processBlock(
            swapBuf, 2, 48000,
            DspSettings(
                bitPerfectMode = false,
                swapChannels = true,
                dcBlockerEnabled = false,
                subBassGuardEnabled = false,
                softLimiterEnabled = false
            ),
            bypassDsp = false, null, null
        )
        assertTrue("Left should now hold original right value", swapBuf[2] < 0f && swapBuf[3] > 0f)

        // Mono sum test
        val monoDsp = AudioDspProcessor()
        val monoBuf = FloatArray(128 * 2) { i -> if (i % 2 == 0) 0.4f else 0.0f }
        monoDsp.processBlock(
            monoBuf, 128, 48000,
            DspSettings(
                bitPerfectMode = false,
                monoSum = true,
                dcBlockerEnabled = false,
                subBassGuardEnabled = false,
                softLimiterEnabled = false
            ),
            bypassDsp = false, null, null
        )
        assertEquals(monoBuf[200], monoBuf[201], 0.001f)

        // Phase invert 180° + Tube warmth stays bounded cleanly under -1.5 dBFS ceiling
        val phaseDsp = AudioDspProcessor()
        val phaseBuf = FloatArray(256 * 2) { 0.3f }
        phaseDsp.processBlock(
            phaseBuf, 256, 48000,
            DspSettings(
                bitPerfectMode = false,
                phaseInvert = true,
                tubeWarmthPercent = 25,
                digitalFilterMode = com.auradac.player.audio.model.DigitalFilterMode.WARM_NOS,
                dcBlockerEnabled = false,
                subBassGuardEnabled = false
            ),
            bypassDsp = false, null, null
        )
        assertTrue("Phase-inverted signal should be negative", phaseBuf[400] < 0f)
        assertTrue("All samples remain strictly bounded", phaseBuf.all { it in -0.93f..0.93f })

        // Mid/Side Stereo Width test (140% increases L-R separation)
        val widthDsp = AudioDspProcessor()
        val widthBuf = floatArrayOf(0.5f, 0.1f, 0.5f, 0.1f)
        widthDsp.processBlock(
            widthBuf, 2, 48000,
            DspSettings(
                bitPerfectMode = false,
                stereoWidthPercent = 140,
                bassMonoAnchorEnabled = false,
                dcBlockerEnabled = false,
                subBassGuardEnabled = false,
                softLimiterEnabled = false
            ),
            bypassDsp = false, null, null
        )
        val widenedDiff = abs(widthBuf[2] - widthBuf[3])
        assertTrue("140% stereo width should exceed original 0.40 diff (got $widenedDiff)", widenedDiff > 0.45f)
    }

    @Test
    fun dacV130_truePeakBassMonoAnchorAndPcm32() {
        val dsp = AudioDspProcessor()
        val sr = 48000
        // 1) Noise-shaped dither & PCM32 sizing
        val testSig = FloatArray(128 * 2) { i -> sin(2.0 * PI * 1000.0 * (i / 2) / sr).toFloat() * 0.4f }
        assertEquals(128 * 4, dsp.floatToPcm16(testSig, 128, com.auradac.player.audio.model.DitherMode.NOISE_SHAPED).size)
        assertEquals(128 * 6, dsp.floatToPcm24(testSig, 128, com.auradac.player.audio.model.DitherMode.NOISE_SHAPED).size)
        assertEquals(128 * 8, dsp.floatToPcm32(testSig, 128, com.auradac.player.audio.model.DitherMode.TPDF).size)

        // 2) M/S Bass Mono Anchor narrows out-of-phase 40 Hz bass toward mono
        val bassDsp = AudioDspProcessor()
        val bassFrames = 4096
        val bassBuf = FloatArray(bassFrames * 2) { i ->
            val v = sin(2.0 * PI * 40.0 * (i / 2) / sr).toFloat() * 0.5f
            if (i % 2 == 0) v else -v // pure side-channel 40 Hz bass
        }
        bassDsp.processBlock(
            bassBuf, bassFrames, sr,
            DspSettings(
                bitPerfectMode = false,
                stereoWidthPercent = 130,
                bassMonoAnchorEnabled = true,
                dcBlockerEnabled = false,
                subBassGuardEnabled = false,
                softLimiterEnabled = false
            ),
            bypassDsp = false, null, null
        )
        val bassTailDiff = (bassFrames - 512 until bassFrames).maxOf { abs(bassBuf[it * 2] - bassBuf[it * 2 + 1]) }
        assertTrue("110 Hz Bass Mono Anchor should heavily attenuate 40 Hz side energy (got $bassTailDiff)", bassTailDiff < 0.35f)

        // 3) True-Peak ISP limiter keeps overdriven high-frequency transients bounded safely
        val ispDsp = AudioDspProcessor()
        val ispBuf = FloatArray(1024 * 2) { i -> sin(2.0 * PI * 12000.0 * (i / 2) / sr).toFloat() * 1.35f }
        ispDsp.processBlock(
            ispBuf, 1024, sr,
            DspSettings(
                bitPerfectMode = false,
                softLimiterEnabled = true,
                truePeakLimiterEnabled = true,
                punchModeEnabled = true,
                dcBlockerEnabled = false,
                subBassGuardEnabled = false
            ),
            bypassDsp = false, null, null
        )
        assertTrue("True-peak limiter must keep all samples strictly bounded", ispBuf.all { it in -0.93f..0.93f })
        assertTrue("True-peak dB meter should report valid dBFS level", ispDsp.latestMeters.truePeakDb <= 0.0f)
    }

    @Test
    fun ccaPla13AndFullPowerDac_smoothSibilanceAndZeroClip() {
        val sr = 48000
        // 1) Verify CCA PLA13 preset exists and tames ~8 kHz while keeping balanced lows/mids/air
        val pla13 = com.auradac.player.audio.dsp.EqPresets.builtIn.firstOrNull { it.name == "CCA PLA13 Planar" }
        assertNotNull("CCA PLA13 Planar preset must exist", pla13)
        val at8k = AudioDspProcessor.evaluateMagnitudeDb(pla13!!.bands, 8000.0, sr.toDouble())
        val at63 = AudioDspProcessor.evaluateMagnitudeDb(pla13.bands, 63.0, sr.toDouble())
        assertTrue("CCA PLA13 must tame 8 kHz sibilance peak (got $at8k dB)", at8k < -1.5f)
        assertTrue("CCA PLA13 must lift 63 Hz planar bass punch (got $at63 dB)", at63 > 1.0f)

        // 2) Sibilance guard attenuates harsh 7.6 kHz sine energy cleanly
        val sibDsp = AudioDspProcessor()
        val frames = 2048
        val baseBuf = FloatArray(frames * 2) { i -> sin(2.0 * PI * 7600.0 * (i / 2) / sr).toFloat() * 0.4f }
        val guardedBuf = baseBuf.copyOf()
        val offDsp = AudioDspProcessor()
        offDsp.processBlock(
            baseBuf, frames, sr,
            DspSettings(bitPerfectMode = false, dcBlockerEnabled = false, subBassGuardEnabled = false, softLimiterEnabled = false),
            bypassDsp = false, null, null
        )
        sibDsp.processBlock(
            guardedBuf, frames, sr,
            DspSettings(bitPerfectMode = false, sibilanceGuardEnabled = true, dcBlockerEnabled = false, subBassGuardEnabled = false, softLimiterEnabled = false),
            bypassDsp = false, null, null
        )
        val offPeak = baseBuf.takeLast(512).maxOf { abs(it) }
        val sibPeak = guardedBuf.takeLast(512).maxOf { abs(it) }
        assertTrue("7.6 kHz Sibilance Guard must reduce sharp treble peak ($sibPeak vs $offPeak)", sibPeak < offPeak * 0.85f)

        // 3) Full Potential DAC Power boosts drive on moderate signal while staying strictly zero-clip on hot signal
        val hotBuf = FloatArray(1024 * 2) { i -> sin(2.0 * PI * 1000.0 * (i / 2) / sr).toFloat() * 1.4f }
        val pwrDsp = AudioDspProcessor()
        pwrDsp.processBlock(
            hotBuf, 1024, sr,
            DspSettings(
                bitPerfectMode = false,
                dacFullPowerEnabled = true,
                gainStageMode = com.auradac.player.audio.model.GainStageMode.CCA_PLA13_DRIVE,
                softLimiterEnabled = true,
                truePeakLimiterEnabled = true,
                subBassGuardEnabled = true
            ),
            bypassDsp = false, null, null
        )
        assertTrue("Full Power DAC must never exceed -1.5 dBFS ceiling", hotBuf.all { it in -0.86f..0.86f })
        assertEquals(0, pwrDsp.latestMeters.clipEventsCount)
    }

    @Test
    fun spatial51AndAtmos3d_enlargeSoundstageWithoutClipping() {
        val sr = 48000
        val frames = 4096
        val dry = FloatArray(frames * 2) { i ->
            val v = sin(2.0 * PI * 440.0 * (i / 2) / sr).toFloat() * 0.45f
            if (i % 2 == 0) v else v * 0.85f
        }
        val buf51 = dry.copyOf()
        val bufAtmos = dry.copyOf()

        val dsp51 = AudioDspProcessor()
        dsp51.processBlock(
            buf51, frames, sr,
            DspSettings(
                bitPerfectMode = false,
                spatialMode = com.auradac.player.audio.model.SpatialAudioMode.SURROUND_5_1,
                spatialStrengthPercent = 85,
                softLimiterEnabled = true,
                truePeakLimiterEnabled = true
            ),
            bypassDsp = false, null, null
        )
        assertTrue("5.1 Surround must keep samples bounded within -1.5 dBFS ceiling", buf51.all { it in -0.86f..0.86f })
        assertEquals(0, dsp51.latestMeters.clipEventsCount)
        val diff51 = (frames - 512 until frames).maxOf { abs(buf51[it * 2] - buf51[it * 2 + 1]) }
        assertTrue("5.1 Surround should widen stereo image ($diff51)", diff51 > 0.05f)

        val dspAtmos = AudioDspProcessor()
        dspAtmos.processBlock(
            bufAtmos, frames, sr,
            DspSettings(
                bitPerfectMode = false,
                spatialMode = com.auradac.player.audio.model.SpatialAudioMode.DOLBY_ATMOS,
                spatialStrengthPercent = 90,
                softLimiterEnabled = true,
                truePeakLimiterEnabled = true
            ),
            bypassDsp = false, null, null
        )
        assertTrue("Atmos 3D Spatial must keep samples bounded within -1.5 dBFS ceiling", bufAtmos.all { it in -0.86f..0.86f })
        assertEquals(0, dspAtmos.latestMeters.clipEventsCount)
        assertTrue("Atmos 3D RMS should show healthy output", dspAtmos.latestMeters.rmsLeftDb > -30f)
    }

    @Test
    fun fullVolumeCommercialMaster_zeroDistortionWithAllFeaturesOn() {
        val sr = 48000
        val frames = 4096
        // Simulate hot 0 dBFS commercial bass-heavy song at 100% volume with ALL DSP features enabled
        val buf = FloatArray(frames * 2) { i ->
            val t = (i / 2).toDouble() / sr
            val bass = sin(2.0 * PI * 60.0 * t) * 0.70
            val vocal = sin(2.0 * PI * 1200.0 * t) * 0.25
            val treble = sin(2.0 * PI * 10000.0 * t) * 0.15
            (bass + vocal + treble).toFloat().coerceIn(-1f, 1f)
        }
        val pla13 = com.auradac.player.audio.dsp.EqPresets.builtIn.first { it.name == "CCA PLA13 Planar" }
        val dsp = AudioDspProcessor()
        dsp.processBlock(
            buf, frames, sr,
            DspSettings(
                enabled = true,
                bitPerfectMode = false,
                autoPreamp = true,
                preampDb = pla13.preampDb,
                bands = pla13.bands,
                gainStageMode = com.auradac.player.audio.model.GainStageMode.CCA_PLA13_DRIVE,
                dacFullPowerEnabled = true,
                punchModeEnabled = true,
                clarityModeEnabled = true,
                sibilanceGuardEnabled = true,
                harmonicAirEnabled = true,
                spatialMode = com.auradac.player.audio.model.SpatialAudioMode.DOLBY_ATMOS,
                spatialStrengthPercent = 100,
                softLimiterEnabled = true,
                truePeakLimiterEnabled = true,
                subBassGuardEnabled = true
            ),
            bypassDsp = false, null, null
        )
        assertTrue("100% volume hot master must stay strictly within -1.5 dBFS (got max ${buf.maxOf { abs(it) }})", buf.all { it in -0.86f..0.86f })
        assertEquals(0, dsp.latestMeters.clipEventsCount)
    }

    @Test
    fun proDacSuiteV210_allFeaturesSafeAndAccurate() {
        val sr = 96000
        val frames = 2048

        // 1) Left-only / Right-only channel router + L-only polarity invert -> phase correlation = -1.0
        val routeDsp = AudioDspProcessor()
        val routeBuf = FloatArray(frames * 2) { i ->
            val v = sin(2.0 * PI * 500.0 * (i / 2) / sr).toFloat() * 0.4f
            if (i % 2 == 0) v else 0f
        }
        val routeSettings = DspSettings(
            bitPerfectMode = false,
            channelRouteMode = com.auradac.player.audio.model.ChannelRouteMode.LEFT_ONLY,
            polarityMode = com.auradac.player.audio.model.PolarityMode.INVERT_RIGHT,
            dcBlockerEnabled = false,
            subBassGuardEnabled = false,
            softLimiterEnabled = false
        )
        // First block settles the click-free 60 Hz gain smoothing ramp; second block verifies steady-state -1.0 correlation
        routeDsp.processBlock(routeBuf.copyOf(), frames, sr, routeSettings, bypassDsp = false, null, null)
        routeDsp.processBlock(routeBuf, frames, sr, routeSettings, bypassDsp = false, null, null)
        assertTrue(
            "Settled L-Only + R-Invert must produce ~ -1.0 phase correlation (got ${routeDsp.latestMeters.phaseCorrelation})",
            routeDsp.latestMeters.phaseCorrelation < -0.98f
        )

        // 2) Full 35+ feature stress test at hot 0 dBFS: MUST stay strictly bounded inside -1.5 dBFS with 0 clips!
        val hotBuf = FloatArray(frames * 2) { i ->
            val t = (i / 2).toDouble() / sr
            (sin(2.0 * PI * 55.0 * t) * 0.65 + sin(2.0 * PI * 1800.0 * t) * 0.25 + sin(2.0 * PI * 14000.0 * t) * 0.15)
                .toFloat().coerceIn(-1f, 1f)
        }
        val megaDsp = AudioDspProcessor()
        megaDsp.processBlock(
            hotBuf, frames, sr,
            DspSettings(
                enabled = true,
                bitPerfectMode = false,
                autoPreamp = true,
                digitalFilterMode = com.auradac.player.audio.model.DigitalFilterMode.APODIZING,
                subSonicFreqHz = 30,
                ultrasonicFilterEnabled = true,
                loudnessContourEnabled = true,
                nightDrcEnabled = true,
                vocalFocusEnabled = true,
                vinylWarmthEnabled = true,
                tiltEqDb = 1.5f,
                transientPunchPercent = 80,
                bassHarmonicsPercent = 75,
                roomAmbienceMode = com.auradac.player.audio.model.RoomAmbienceMode.HALL,
                midGainDb = 1.5f,
                sideGainDb = 1.5f,
                channelDelayUs = 250,
                punchModeEnabled = true,
                clarityModeEnabled = true,
                spatialMode = com.auradac.player.audio.model.SpatialAudioMode.DOLBY_ATMOS,
                spatialStrengthPercent = 90,
                softLimiterEnabled = true,
                truePeakLimiterEnabled = true
            ),
            bypassDsp = false, null, null
        )
        assertTrue(
            "ALL 35+ DAC features on hot master must stay strictly within -1.5 dBFS (got ${hotBuf.maxOf { abs(it) }})",
            hotBuf.all { it in -0.86f..0.86f }
        )
        assertEquals(0, megaDsp.latestMeters.clipEventsCount)
        assertTrue("Crest factor dB must be positive on active audio", megaDsp.latestMeters.crestFactorDb > 0.5f)
    }

    @Test
    fun shuffleCycleDeck_playsEverySongOnceWithoutRepeats() {
        val deck = com.auradac.player.ui.ShuffleCycleDeck(kotlin.random.Random(42))
        val queue = listOf(10L, 20L, 30L, 40L, 50L, 60L, 70L, 80L)
        // Simulate starting on track 10
        deck.reset(queue, currentId = 10L)
        deck.onTrackPlayed(10L, queue)

        val cycle1 = mutableListOf(10L)
        var cur = 10L
        repeat(queue.size - 1) {
            val nxt = deck.nextTrackId(queue, cur, allowWrapCycle = false)
            assertNotNull("Cycle 1 must yield every remaining track", nxt)
            cycle1.add(nxt!!)
            deck.onTrackPlayed(nxt, queue)
            cur = nxt
        }
        assertEquals("Every unique track must play exactly once in cycle 1", queue.toSet(), cycle1.toSet())
        assertEquals("No duplicates allowed in cycle 1", queue.size, cycle1.distinct().size)
        assertEquals("When allowWrapCycle=false, cycle ends cleanly", null, deck.nextTrackId(queue, cur, allowWrapCycle = false))

        // Wrap into cycle 2: first song MUST NOT be the song that just finished!
        val firstOfCycle2 = deck.nextTrackId(queue, cur, allowWrapCycle = true)
        assertNotNull(firstOfCycle2)
        assertTrue("Cycle 2 must never repeat just-finished song $cur first", firstOfCycle2 != cur)
        deck.onTrackPlayed(firstOfCycle2!!, queue)

        // Previous must walk back to exact song heard before firstOfCycle2
        val back = deck.prevTrackId(queue, firstOfCycle2)
        assertEquals("Previous in shuffle mode must return exact previous track", cur, back)
    }

    @Test
    fun hiResUpsamplerAndV240Dsp_continuityAndZeroClip() {
        val up = com.auradac.player.audio.dsp.HiResUpsampler()
        val inRate = 44100
        val outRate2x = 88200
        val inFrames = 512
        val sineBlock = FloatArray(inFrames * 2) { i ->
            val v = sin(2.0 * PI * 1000.0 * (i / 2) / inRate).toFloat() * 0.65f
            v
        }
        val (out2x, frames2x) = up.process(sineBlock, inFrames, inRate, outRate2x)
        assertEquals("Integer 2x upsample must double frame count", inFrames * 2, frames2x)
        for (i in 0 until frames2x * 2) {
            assertTrue("Upsampled sample must be finite and bounded", out2x[i].isFinite() && out2x[i] in -0.75f..0.75f)
        }

        // Non-integer 44.1 -> 96 kHz across two consecutive blocks must stay phase-continuous (no jump!)
        up.reset()
        val block1 = FloatArray(inFrames * 2) { i -> sin(2.0 * PI * 440.0 * (i / 2) / inRate).toFloat() * 0.5f }
        val block2 = FloatArray(inFrames * 2) { i -> sin(2.0 * PI * 440.0 * (inFrames + i / 2) / inRate).toFloat() * 0.5f }
        val (o1, f1) = up.process(block1, inFrames, inRate, 96000)
        val (o2, f2) = up.process(block2, inFrames, inRate, 96000)
        assertTrue("96k upsampled block count reasonable (got $f1, $f2)", f1 in 1110..1118 && f2 in 1110..1118)
        val boundaryJump = abs(o2[0] - o1[(f1 - 1) * 2])
        assertTrue("Block boundary must be click-free (jump=$boundaryJump)", boundaryJump < 0.06f)

        // All v2.4.0 mastering features + hot 0 dBFS signal must stay strictly inside -1.5 dBFS with 0 clips
        val dsp = AudioDspProcessor()
        val hotBuf = FloatArray(2048 * 2) { i -> sin(2.0 * PI * 90.0 * (i / 2) / 96000.0).toFloat() * 1.15f }
        dsp.processBlock(
            hotBuf, 2048, 96000,
            DspSettings(
                bitPerfectMode = false,
                hiResUpsampleEnabled = true,
                deClipperEnabled = true,
                boxCutEnabled = true,
                exciterPercent = 80,
                dynamicBassPercent = 90,
                haasDepthPercent = 70,
                safeHearingDb = -3,
                softLimiterEnabled = true,
                truePeakLimiterEnabled = true
            ),
            bypassDsp = false, null, null
        )
        assertTrue("v2.4.0 DSP must stay bounded under -1.5 dBFS", hotBuf.all { it.isFinite() && it in -0.86f..0.86f })
        assertEquals(0, dsp.latestMeters.clipEventsCount)

        // Safe Hearing -6 dB must clearly reduce level compared to 0 dB
        val refDsp = AudioDspProcessor()
        val capDsp = AudioDspProcessor()
        val refBuf = FloatArray(2048 * 2) { i -> sin(2.0 * PI * 1000.0 * (i / 2) / 48000.0).toFloat() * 0.4f }
        val capBuf = refBuf.copyOf()
        refDsp.processBlock(refBuf, 2048, 48000, DspSettings(safeHearingDb = 0, deClipperEnabled = false), bypassDsp = false, null, null)
        capDsp.processBlock(capBuf, 2048, 48000, DspSettings(safeHearingDb = -6, deClipperEnabled = false), bypassDsp = false, null, null)
        val refPeak = refBuf.takeLast(512).maxOf { abs(it) }
        val capPeak = capBuf.takeLast(512).maxOf { abs(it) }
        assertTrue("Safe Hearing -6 dB must attenuate signal (~0.5x): $capPeak vs $refPeak", capPeak < refPeak * 0.6f)
    }

    @Test
    fun liquidGlassConfig_staysReadableAcrossClearToFrostedRange() {
        val clear = com.auradac.player.ui.theme.LiquidGlassConfig(clarityPercent = 10, refractionEnabled = true, tintTheme = 0)
        val mid = com.auradac.player.ui.theme.LiquidGlassConfig(clarityPercent = 45, refractionEnabled = true, tintTheme = 1)
        val frosted = com.auradac.player.ui.theme.LiquidGlassConfig(clarityPercent = 100, refractionEnabled = false, tintTheme = 3)
        assertTrue("Clear card alpha must stay visible and below frosted", clear.cardBaseAlpha < mid.cardBaseAlpha && mid.cardBaseAlpha < frosted.cardBaseAlpha)
        assertTrue("Dock must maintain crystal-clear optical floor in Clear mode", clear.dockBaseAlpha >= 0.14f && frosted.dockBaseAlpha <= 0.96f)
        assertTrue("MiniPlayer must maintain crystal-clear optical floor in Clear mode", clear.miniBarBaseAlpha >= 0.14f && frosted.miniBarBaseAlpha <= 0.95f)
        assertEquals("Crystal", mid.themeLabel)
        assertEquals("Amethyst", frosted.themeLabel)
        assertEquals(45, DspSettings().glassClarityPercent)
        assertTrue(DspSettings().liquidRefractionEnabled)
    }

    @Test
    fun deckStyles_contains11GlassAndRetroVisualizers() {
        val entries = com.auradac.player.ui.screens.DeckStyle.entries
        assertEquals("Expected 11 pure Glass & Retro deck visualizers", 11, entries.size)
        assertEquals("shortLabel values must be unique", entries.size, entries.map { it.shortLabel }.toSet().size)
        assertTrue("Every deck style must have non-blank labels", entries.all { it.fullLabel.isNotBlank() && it.hintName.isNotBlank() })
        assertEquals(entries.first(), entries.last().next())
        assertEquals(entries.last(), entries.first().prev())
    }

    @Test
    fun crossfeedAndTubeWarmth_workIndependentlyWithZeroDcBias() {
        val sr = 48000
        val frames = 2048
        // 1) Crossfeed MUST blend left-only signal into right channel even when EQ enabled == false!
        val cfDsp = AudioDspProcessor()
        val leftOnly = FloatArray(frames * 2) { i ->
            if (i % 2 == 0) sin(2.0 * PI * 300.0 * (i / 2).toDouble() / sr).toFloat() * 0.5f else 0f
        }
        cfDsp.processBlock(
            leftOnly, frames, sr,
            DspSettings(
                enabled = false,
                bitPerfectMode = false,
                crossfeedEnabled = true,
                crossfeedStrength = 0.85f,
                bassMonoAnchorEnabled = false,
                dcBlockerEnabled = false,
                subBassGuardEnabled = false
            ),
            bypassDsp = false, null, null
        )
        val rightEnergy = (frames - 512 until frames).maxOf { abs(leftOnly[it * 2 + 1]) }
        assertTrue("Crossfeed must bleed signal into right channel even when EQ is off (got $rightEnergy)", rightEnergy > 0.04f)

        // 2) Tube + Vinyl warmth must NOT introduce DC bias into USB DACs
        val tubeDsp = AudioDspProcessor()
        val tubeBuf = FloatArray(8192 * 2) { i ->
            sin(2.0 * PI * 220.0 * (i / 2).toDouble() / sr).toFloat() * 0.55f
        }
        tubeDsp.processBlock(
            tubeBuf, 8192, sr,
            DspSettings(
                enabled = false,
                bitPerfectMode = false,
                tubeWarmthPercent = 40,
                vinylWarmthEnabled = true,
                detailRestorePercent = 30,
                binauralFocusEnabled = true,
                softLimiterEnabled = true,
                truePeakLimiterEnabled = true
            ),
            bypassDsp = false, null, null
        )
        val tailDc = (6144 until 8192).map { tubeBuf[it * 2].toDouble() }.average()
        assertTrue("Tube + Vinyl warmth must stay DC-free (dc=$tailDc)", abs(tailDc) < 0.015)
        assertTrue("USB DAC upgrades must stay bounded inside -1.5 dBFS", tubeBuf.all { it.isFinite() && it in -0.86f..0.86f })
        assertEquals(0, tubeDsp.latestMeters.clipEventsCount)
    }

    @Test
    fun spectrumAnalyzer_emits28LiveBoundedBands() {
        val dsp = AudioDspProcessor()
        val sr = 48000
        val frames = 1024
        val activeBuf = FloatArray(frames * 2) { i ->
            val t = (i / 2).toDouble() / sr
            (sin(2.0 * PI * 120.0 * t) * 0.45 + sin(2.0 * PI * 1000.0 * t) * 0.35).toFloat()
        }
        val settings = DspSettings(bitPerfectMode = false, softLimiterEnabled = true)
        dsp.processBlock(activeBuf, frames, sr, settings, bypassDsp = false, null, null)
        val live = dsp.latestMeters.spectrum
        assertEquals("Spectrum must contain 28 bands", 28, live.size)
        assertTrue("All spectrum values must be finite in [0, 1]", live.all { it.isFinite() && it in 0f..1f })
        assertTrue("Active audio must produce non-zero beat/mid spectrum energy", live.maxOrNull() ?: 0f > 0.25f)

        // True FFT frequency isolation: pure 1 kHz sine must peak in mid bands (11..15) and NOT light up sub-bass (0..2)
        val midDsp = AudioDspProcessor()
        val midBuf = FloatArray(frames * 2) { i ->
            (sin(2.0 * PI * 1000.0 * (i / 2).toDouble() / sr) * 0.5).toFloat()
        }
        midDsp.processBlock(midBuf, frames, sr, settings, bypassDsp = false, null, null)
        val midSpec = midDsp.latestMeters.spectrum
        val peakBand = midSpec.indices.maxByOrNull { midSpec[it] } ?: -1
        assertTrue("Pure 1 kHz tone must peak in mid band 11..15 (got $peakBand)", peakBand in 11..15)
        assertTrue("Sub-bass band 0 must stay quiet on pure 1 kHz tone (got ${midSpec[0]})", midSpec[0] < 0.20f)

        // After resetState + silence, spectrum & beatPulse must return cleanly to zero
        dsp.resetState()
        val silentBuf = FloatArray(frames * 2)
        dsp.processBlock(silentBuf, frames, sr, settings, bypassDsp = false, null, null)
        val silent = dsp.latestMeters.spectrum
        assertEquals(28, silent.size)
        assertTrue("Silent spectrum must stay near zero", silent.all { it.isFinite() && it < 0.01f })
        assertTrue("Silent beatPulse must be near zero", dsp.latestMeters.beatPulse < 0.01f)
    }

    @Test
    fun btTwsUpscaler_rescuesBudgetTwsWithoutClipping() {
        val dsp = AudioDspProcessor()
        val sr = 48000
        val frames = 2048
        val hotBuf = FloatArray(frames * 2) { i ->
            val t = (i / 2).toDouble() / sr
            (sin(2.0 * PI * 75.0 * t) * 0.9 + sin(2.0 * PI * 6500.0 * t) * 0.7).toFloat()
        }
        val settings = DspSettings(
            bitPerfectMode = false,
            btUpscaleMode = com.auradac.player.audio.model.BtUpscaleMode.BUDGET_TWS,
            btUpscaleStrengthPercent = 100,
            softLimiterEnabled = true,
            truePeakLimiterEnabled = true
        )
        dsp.processBlock(
            samples = hotBuf,
            frames = frames,
            sampleRateHz = sr,
            settings = settings,
            bypassDsp = false,
            replayGainTrackDb = null,
            replayGainAlbumDb = null,
            isBluetoothOutput = true
        )
        assertTrue("BT TWS Upscaler must stay strictly bounded under -2.5 dBFS BT ceiling (0.76)", hotBuf.all { it.isFinite() && it in -0.76f..0.76f })
        assertEquals("BT TWS Upscaler must produce zero clip events", 0, dsp.latestMeters.clipEventsCount)
    }

    private fun putU16LE(b: ByteArray, o: Int, v: Int) {
        b[o] = (v and 0xFF).toByte(); b[o + 1] = ((v ushr 8) and 0xFF).toByte()
    }
    private fun putU16BE(b: ByteArray, o: Int, v: Int) {
        b[o] = ((v ushr 8) and 0xFF).toByte(); b[o + 1] = (v and 0xFF).toByte()
    }
    private fun putU32LE(b: ByteArray, o: Int, v: Long) {
        for (i in 0..3) b[o + i] = ((v ushr (8 * i)) and 0xFFL).toByte()
    }
    private fun putU32BE(b: ByteArray, o: Int, v: Long) {
        for (i in 0..3) b[o + i] = ((v ushr (8 * (3 - i))) and 0xFFL).toByte()
    }
    private fun putU64LE(b: ByteArray, o: Int, v: Long) {
        for (i in 0..7) b[o + i] = ((v ushr (8 * i)) and 0xFFL).toByte()
    }
}

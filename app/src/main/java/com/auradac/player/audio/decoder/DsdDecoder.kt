package com.auradac.player.audio.decoder

import com.auradac.player.audio.decoder.BinaryIo.readAscii
import com.auradac.player.audio.decoder.BinaryIo.readU16BE
import com.auradac.player.audio.decoder.BinaryIo.readU32BE
import com.auradac.player.audio.decoder.BinaryIo.readU32LE
import com.auradac.player.audio.decoder.BinaryIo.readU64BE
import com.auradac.player.audio.decoder.BinaryIo.readU64LE
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin

/**
 * Pure-Kotlin DSD (DSF & DFF/DSDIFF) decoder supporting DSD64 / DSD128 / DSD256.
 * Supports:
 * 1) DoP (DSD over PCM) v1.1 output packing alternating 0x05 / 0xFA markers into 24-bit PCM frames
 *    at (dsdRate / 16), e.g., DSD64 -> 176.4 kHz DoP.
 * 2) Real windowed-sinc FIR low-pass decimation filter (256-entry byte LUT) converting 1-bit DSD
 *    streams directly to stereo float PCM at 88.2 kHz or 176.4 kHz with configurable DSD gain boost.
 */
class DsdDecoder(
    private val source: RandomAccessSource,
    private val useDop: Boolean = false,
    private val targetPcmRateHz: Int = 88200,
    private val dsdGainDb: Float = 3f
) : HiResAudioDecoder {

    private enum class Container { DSF, DFF }

    private var container: Container = Container.DSF
    var dsdRateHz: Int = 2_822_400
        private set
    private var dsdChannels: Int = 2
    private var bitsPerSampleInBlock: Int = 1 // 1 = LSB first (standard DSF), 8 = MSB first
    private var blockSizePerChannel: Int = 4096
    private var dataOffset: Long = 0L
    private var dataSize: Long = 0L
    private var totalDsdSamplesPerChannel: Long = 0L
    private var dsdBytesRead: Long = 0L

    override var sampleRateHz: Int = 88200
        private set
    override var sourceBitDepth: Int = 1
        private set
    override var channels: Int = 2
        private set
    override var totalFrames: Long = 0L
        private set
    override val durationMs: Long
        get() = if (dsdRateHz > 0) (totalDsdSamplesPerChannel * 1000L) / dsdRateHz else 0L
    override val isDopOutput: Boolean
        get() = useDop
    override val formatLabel: String
        get() = when {
            dsdRateHz >= 10_000_000 -> "DSD256"
            dsdRateHz >= 5_000_000 -> "DSD128"
            else -> "DSD64"
        }

    // DoP state
    private var dopMarkerToggle: Boolean = false
    private val dsdGainLinear: Float = 10.0.pow((dsdGainDb / 20.0)).toFloat()

    // Decimation state (fast byte-indexed FIR LUT for 1-bit delta-sigma -> PCM)
    private var bytesPerPcmFrame: Int = 4 // DSD64 (2.8224MHz) / 88.2kHz = 32 bits = 4 bytes
    private val firNumBytes = 8 // 64-tap windowed-sinc FIR filter (8 bytes * 8 bits = 64 taps)
    private val firLut = Array(firNumBytes) { FloatArray(256) }
    private val ringL = IntArray(firNumBytes)
    private val ringR = IntArray(firNumBytes)
    private var ringIdx = 0

    // DSF block cache
    private var dsfBlockLeft = ByteArray(0)
    private var dsfBlockRight = ByteArray(0)
    private var dsfBlockPos = 0
    private var dsfBlockValid = 0

    init {
        parseHeaders()
        val decimationRatio = (dsdRateHz / targetPcmRateHz).coerceIn(16, 256)
        // Round to multiple of 8 bits so we step cleanly on byte boundaries
        bytesPerPcmFrame = (decimationRatio / 8).coerceIn(2, 32)
        sampleRateHz = if (useDop) {
            dsdRateHz / 16
        } else {
            dsdRateHz / (bytesPerPcmFrame * 8)
        }
        totalFrames = if (useDop) {
            totalDsdSamplesPerChannel / 16L
        } else {
            totalDsdSamplesPerChannel / (bytesPerPcmFrame * 8L)
        }
        sourceBitDepth = if (useDop) 24 else 1
        if (container == Container.DSF) {
            dsfBlockLeft = ByteArray(blockSizePerChannel)
            dsfBlockRight = ByteArray(blockSizePerChannel)
        }
        if (!useDop) {
            buildFirLut()
        }
        source.position = dataOffset
    }

    private fun parseHeaders() {
        source.position = 0L
        val magic = source.readBytes(4) ?: throw IllegalArgumentException("Empty DSD file")
        when (readAscii(magic, 0, 4)) {
            "DSD " -> {
                container = Container.DSF
                parseDsf()
            }
            "FRM8" -> {
                container = Container.DFF
                parseDff()
            }
            else -> throw IllegalArgumentException("Unsupported DSD magic: ${readAscii(magic, 0, 4)}")
        }
    }

    private fun parseDsf() {
        source.position = 0L
        val dsdChunk = source.readBytes(28) ?: throw IllegalArgumentException("Truncated DSF header")
        // 'DSD ' (4), chunkSize (8), totalFileSize (8), metadataOffset (8)
        val fmtChunk = source.readBytes(52) ?: throw IllegalArgumentException("Truncated DSF fmt chunk")
        if (readAscii(fmtChunk, 0, 4) != "fmt ") {
            throw IllegalArgumentException("Missing DSF fmt chunk")
        }
        val fmtSize = readU64LE(fmtChunk, 4)
        dsdChannels = readU32LE(fmtChunk, 24).toInt().coerceIn(1, 6)
        dsdRateHz = readU32LE(fmtChunk, 28).toInt().coerceAtLeast(2_822_400)
        bitsPerSampleInBlock = readU32LE(fmtChunk, 32).toInt()
        totalDsdSamplesPerChannel = readU64LE(fmtChunk, 36)
        blockSizePerChannel = readU32LE(fmtChunk, 44).toInt().coerceIn(256, 65536)

        val dataChunkPos = 28L + fmtSize
        source.position = dataChunkPos
        val dataHeader = source.readBytes(12) ?: throw IllegalArgumentException("Missing DSF data chunk")
        if (readAscii(dataHeader, 0, 4) != "data") {
            throw IllegalArgumentException("Invalid DSF data chunk")
        }
        val chunkSize = readU64LE(dataHeader, 4)
        dataOffset = dataChunkPos + 12L
        dataSize = (chunkSize - 12L).coerceAtMost(source.length - dataOffset)
    }

    private fun parseDff() {
        source.position = 0L
        val frm8 = source.readBytes(16) ?: throw IllegalArgumentException("Truncated DFF header")
        if (readAscii(frm8, 12, 4) != "DSD ") {
            throw IllegalArgumentException("Not a valid DSDIFF file")
        }
        val totalEnd = (12L + readU64BE(frm8, 4)).coerceAtMost(source.length)
        var pos = 16L
        var foundData = false

        while (pos + 12L <= totalEnd) {
            source.position = pos
            val hdr = source.readBytes(12) ?: break
            val id = readAscii(hdr, 0, 4)
            val size = readU64BE(hdr, 4)
            val bodyStart = pos + 12L

            when (id) {
                "PROP" -> {
                    val propType = source.readBytes(4)
                    if (propType != null && readAscii(propType, 0, 4) == "SND ") {
                        parseDffProp(bodyStart + 4L, (bodyStart + size).coerceAtMost(totalEnd))
                    }
                }
                "DSD " -> {
                    dataOffset = bodyStart
                    dataSize = size.coerceAtMost(totalEnd - bodyStart)
                    totalDsdSamplesPerChannel = if (dsdChannels > 0) (dataSize * 8L) / dsdChannels else 0L
                    foundData = true
                    break
                }
            }
            pos = bodyStart + size + (size and 1L)
        }
        if (!foundData) {
            throw IllegalArgumentException("Missing DFF DSD data chunk")
        }
        bitsPerSampleInBlock = 8 // DSDIFF is always MSB-first
    }

    private fun parseDffProp(start: Long, end: Long) {
        var pos = start
        while (pos + 12L <= end) {
            source.position = pos
            val hdr = source.readBytes(12) ?: break
            val id = readAscii(hdr, 0, 4)
            val size = readU64BE(hdr, 4)
            val bodyStart = pos + 12L
            when (id) {
                "FS  " -> {
                    val b = source.readBytes(4)
                    if (b != null) dsdRateHz = readU32BE(b, 0).toInt().coerceAtLeast(2_822_400)
                }
                "CHNL" -> {
                    val b = source.readBytes(2)
                    if (b != null) dsdChannels = readU16BE(b, 0).coerceIn(1, 6)
                }
            }
            pos = bodyStart + size + (size and 1L)
        }
    }

    /**
     * Builds a 64-tap Blackman-windowed sinc FIR low-pass lookup table.
     * Each entry firLut[byteIdx][byteVal] stores the exact sum of the 8 bipolar (+1/-1)
     * delta-sigma bit contributions for that byte position.
     */
    private fun buildFirLut() {
        val totalTaps = firNumBytes * 8
        val cutoffRatio = (0.42 / (bytesPerPcmFrame * 8.0)).coerceIn(0.005, 0.25)
        val taps = DoubleArray(totalTaps)
        val mid = (totalTaps - 1) / 2.0
        var sum = 0.0
        for (i in 0 until totalTaps) {
            val n = i - mid
            val sinc = if (n == 0.0) 2.0 * cutoffRatio else sin(2.0 * PI * cutoffRatio * n) / (PI * n)
            val window = 0.42 - 0.5 * cos(2.0 * PI * i / (totalTaps - 1)) +
                0.08 * cos(4.0 * PI * i / (totalTaps - 1))
            val coeff = sinc * window
            taps[i] = coeff
            sum += coeff
        }
        val norm = if (sum != 0.0) 1.0 / sum else 1.0
        for (b in 0 until firNumBytes) {
            val baseTap = b * 8
            for (v in 0..255) {
                var acc = 0.0
                for (bit in 0 until 8) {
                    val isOne = ((v ushr (7 - bit)) and 1) == 1
                    val bipolar = if (isOne) 1.0 else -1.0
                    acc += bipolar * taps[baseTap + bit] * norm
                }
                firLut[b][v] = acc.toFloat()
            }
        }
    }

    private fun reverseBits(b: Int): Int {
        var x = b and 0xFF
        x = ((x and 0x55) shl 1) or ((x and 0xAA) ushr 1)
        x = ((x and 0x33) shl 2) or ((x and 0xCC) ushr 2)
        x = ((x and 0x0F) shl 4) or ((x and 0xF0) ushr 4)
        return x
    }

    /**
     * Reads one byte per channel (L, R) normalized to MSB-first bit ordering.
     */
    private fun readNextStereoDsdBytes(outPair: IntArray): Boolean {
        if (dsdBytesRead >= dataSize / dsdChannels.coerceAtLeast(1)) return false
        return when (container) {
            Container.DSF -> {
                if (dsfBlockPos >= dsfBlockValid) {
                    if (!fillDsfBlock()) return false
                }
                var l = dsfBlockLeft[dsfBlockPos].toInt() and 0xFF
                var r = if (dsdChannels >= 2) dsfBlockRight[dsfBlockPos].toInt() and 0xFF else l
                if (bitsPerSampleInBlock == 1) {
                    // DSF stores bits LSB-first; normalize to MSB-first for DoP and FIR
                    l = reverseBits(l)
                    r = reverseBits(r)
                }
                dsfBlockPos++
                dsdBytesRead++
                outPair[0] = l
                outPair[1] = r
                true
            }
            Container.DFF -> {
                val frame = ByteArray(dsdChannels)
                if (!source.readFully(frame)) return false
                val l = frame[0].toInt() and 0xFF
                val r = if (dsdChannels >= 2) frame[1].toInt() and 0xFF else l
                dsdBytesRead++
                outPair[0] = l
                outPair[1] = r
                true
            }
        }
    }

    private fun fillDsfBlock(): Boolean {
        val remaining = source.length - source.position
        val fullBlockBytes = blockSizePerChannel * dsdChannels
        if (remaining < dsdChannels) return false
        val gotL = source.read(dsfBlockLeft, 0, blockSizePerChannel)
        if (gotL <= 0) return false
        if (dsdChannels >= 2) {
            val gotR = source.read(dsfBlockRight, 0, blockSizePerChannel)
            if (gotR <= 0) {
                dsfBlockLeft.copyInto(dsfBlockRight, 0, 0, gotL)
            }
            // Skip any extra channels beyond stereo
            if (dsdChannels > 2 && fullBlockBytes > 0) {
                source.position += (blockSizePerChannel.toLong() * (dsdChannels - 2))
            }
        } else {
            dsfBlockLeft.copyInto(dsfBlockRight, 0, 0, gotL)
        }
        dsfBlockValid = gotL
        dsfBlockPos = 0
        return true
    }

    override fun readFrames(maxFrames: Int): DecodedAudioChunk? {
        val pair = IntArray(2)
        if (useDop) {
            // DoP v1.1: 24-bit packed LE PCM -> [LSB=dsdByte1, MID=dsdByte0, MSB=marker(0x05/0xFA)]
            val dopBytes = ByteArray(maxFrames * 2 * 3)
            val previewFloat = FloatArray(maxFrames * 2) // silent preview so meters stay safe
            val b0 = IntArray(2)
            val b1 = IntArray(2)
            var produced = 0
            while (produced < maxFrames) {
                if (!readNextStereoDsdBytes(b0)) break
                if (!readNextStereoDsdBytes(b1)) break
                val marker = if (dopMarkerToggle) 0xFA else 0x05
                dopMarkerToggle = !dopMarkerToggle

                val off = produced * 6
                // Left channel 24-bit LE
                dopBytes[off] = b1[0].toByte()
                dopBytes[off + 1] = b0[0].toByte()
                dopBytes[off + 2] = marker.toByte()
                // Right channel 24-bit LE
                dopBytes[off + 3] = b1[1].toByte()
                dopBytes[off + 4] = b0[1].toByte()
                dopBytes[off + 5] = marker.toByte()
                produced++
            }
            if (produced == 0) return null
            val trimmedBytes = if (produced == maxFrames) dopBytes else dopBytes.copyOf(produced * 6)
            val trimmedFloat = if (produced == maxFrames) previewFloat else previewFloat.copyOf(produced * 2)
            return DecodedAudioChunk(
                frames = produced,
                sampleRateHz = sampleRateHz,
                channels = 2,
                sourceBitDepth = 24,
                floatSamples = trimmedFloat,
                rawIntPcm = trimmedBytes,
                rawIntBitDepth = 24,
                isDop = true
            )
        } else {
            val outFloat = FloatArray(maxFrames * 2)
            var produced = 0
            while (produced < maxFrames) {
                var eof = false
                for (k in 0 until bytesPerPcmFrame) {
                    if (!readNextStereoDsdBytes(pair)) {
                        eof = true
                        break
                    }
                    ringL[ringIdx] = pair[0]
                    ringR[ringIdx] = pair[1]
                    ringIdx = (ringIdx + 1) % firNumBytes
                }
                if (eof) break
                var accL = 0f
                var accR = 0f
                var idx = ringIdx
                for (b in 0 until firNumBytes) {
                    accL += firLut[b][ringL[idx]]
                    accR += firLut[b][ringR[idx]]
                    idx = (idx + 1) % firNumBytes
                }
                outFloat[produced * 2] = (accL * dsdGainLinear).coerceIn(-1f, 1f)
                outFloat[produced * 2 + 1] = (accR * dsdGainLinear).coerceIn(-1f, 1f)
                produced++
            }
            if (produced == 0) return null
            return DecodedAudioChunk(
                frames = produced,
                sampleRateHz = sampleRateHz,
                channels = 2,
                sourceBitDepth = 1,
                floatSamples = if (produced == maxFrames) outFloat else outFloat.copyOf(produced * 2),
                rawIntPcm = null,
                rawIntBitDepth = 0,
                isDop = false
            )
        }
    }

    override fun seekToMs(positionMs: Long) {
        val ratio = if (durationMs > 0) positionMs.coerceIn(0L, durationMs).toDouble() / durationMs.toDouble() else 0.0
        val totalBytesPerCh = dataSize / dsdChannels.coerceAtLeast(1)
        val targetBytePerCh = (ratio * totalBytesPerCh).toLong().coerceIn(0L, totalBytesPerCh)

        if (container == Container.DSF) {
            val blockIdx = targetBytePerCh / blockSizePerChannel
            val offsetInBlock = (targetBytePerCh % blockSizePerChannel).toInt()
            source.position = dataOffset + blockIdx * blockSizePerChannel * dsdChannels
            dsfBlockValid = 0
            dsfBlockPos = 0
            fillDsfBlock()
            dsfBlockPos = offsetInBlock.coerceAtMost(dsfBlockValid)
        } else {
            // Align to even byte boundary for DoP safety
            val aligned = targetBytePerCh and 1L.inv()
            source.position = dataOffset + aligned * dsdChannels
        }
        dsdBytesRead = targetBytePerCh
        ringL.fill(0x69) // DSD silence pattern
        ringR.fill(0x69)
    }

    override fun close() {
        source.close()
    }
}

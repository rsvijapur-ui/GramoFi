package com.auradac.player.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/**
 * Generates real Hi-Res reference test tracks locally so users can immediately verify:
 * 1) 24-bit / 96 kHz WAV Hi-Res decoding & bit-perfect USB DAC output
 * 2) 16-bit / 44.1 kHz AIFF big-endian decoding & gapless playback
 * 3) DSD64 (2.8224 MHz) DSF delta-sigma decoding (DoP or FIR decimation)
 */
object HiResSampleGenerator {

    suspend fun generateTestPack(context: Context): File = withContext(Dispatchers.IO) {
        val dir = File(context.filesDir, "HiResSamples").apply { mkdirs() }
        writeWav24Bit96k(File(dir, "01_Reference_Chord_24bit_96kHz.wav"), durationSec = 10)
        writeAiff16Bit44k(File(dir, "02_Warm_Harmonic_Sweep_AIFF.aiff"), durationSec = 8)
        writeDsfDsd64(File(dir, "03_DeltaSigma_Reference_DSD64.dsf"), durationSec = 4)
        dir
    }

    private fun writeWav24Bit96k(file: File, durationSec: Int) {
        val sr = 96000
        val ch = 2
        val totalFrames = sr * durationSec
        val bps = 3
        val dataSize = totalFrames * ch * bps
        val header = ByteArray(44)

        writeAscii(header, 0, "RIFF")
        writeU32LE(header, 4, (36 + dataSize).toLong())
        writeAscii(header, 8, "WAVE")
        writeAscii(header, 12, "fmt ")
        writeU32LE(header, 16, 16L)
        writeU16LE(header, 20, 1) // PCM
        writeU16LE(header, 22, ch)
        writeU32LE(header, 24, sr.toLong())
        writeU32LE(header, 28, (sr * ch * bps).toLong())
        writeU16LE(header, 32, ch * bps)
        writeU16LE(header, 34, 24)
        writeAscii(header, 36, "data")
        writeU32LE(header, 40, dataSize.toLong())

        FileOutputStream(file).use { out ->
            out.write(header)
            val chunkFrames = 2048
            val buf = ByteArray(chunkFrames * ch * bps)
            var frame = 0
            while (frame < totalFrames) {
                val n = minOf(chunkFrames, totalFrames - frame)
                for (i in 0 until n) {
                    val f = frame + i
                    val t = f.toDouble() / sr
                    val env = fadeEnvelope(t, durationSec.toDouble())
                    // Lush stereo harmonic chord (A major 9th spread)
                    val l = (0.28 * sin(2 * PI * 220.0 * t) +
                        0.18 * sin(2 * PI * 277.18 * t) +
                        0.16 * sin(2 * PI * 329.63 * t) +
                        0.12 * sin(2 * PI * 493.88 * t) +
                        0.06 * sin(2 * PI * 880.0 * t) * (0.5 + 0.5 * sin(2 * PI * 0.5 * t))) * env
                    val r = (0.28 * sin(2 * PI * 220.0 * t) +
                        0.18 * sin(2 * PI * 277.18 * t + 0.15) +
                        0.16 * sin(2 * PI * 329.63 * t + 0.30) +
                        0.12 * sin(2 * PI * 415.30 * t) +
                        0.06 * sin(2 * PI * 659.25 * t) * (0.5 + 0.5 * sin(2 * PI * 0.4 * t))) * env

                    val il = (l.coerceIn(-1.0, 1.0) * 8388607.0).toInt()
                    val ir = (r.coerceIn(-1.0, 1.0) * 8388607.0).toInt()
                    val o = i * 6
                    buf[o] = (il and 0xFF).toByte()
                    buf[o + 1] = ((il ushr 8) and 0xFF).toByte()
                    buf[o + 2] = ((il ushr 16) and 0xFF).toByte()
                    buf[o + 3] = (ir and 0xFF).toByte()
                    buf[o + 4] = ((ir ushr 8) and 0xFF).toByte()
                    buf[o + 5] = ((ir ushr 16) and 0xFF).toByte()
                }
                out.write(buf, 0, n * 6)
                frame += n
            }
        }
    }

    private fun writeAiff16Bit44k(file: File, durationSec: Int) {
        val sr = 44100
        val ch = 2
        val totalFrames = sr * durationSec
        val soundBytes = totalFrames * ch * 2
        val commSize = 18
        val ssndSize = 8 + soundBytes
        val formSize = 4 + (8 + commSize) + (8 + ssndSize)

        val header = ByteArray(54)
        writeAscii(header, 0, "FORM")
        writeU32BE(header, 4, formSize.toLong())
        writeAscii(header, 8, "AIFF")
        writeAscii(header, 12, "COMM")
        writeU32BE(header, 16, commSize.toLong())
        writeU16BE(header, 20, ch)
        writeU32BE(header, 22, totalFrames.toLong())
        writeU16BE(header, 26, 16)
        // 80-bit IEEE extended representation of 44100.0
        val ext44100 = byteArrayOf(0x40, 0x0E, 0xAC.toByte(), 0x44, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00)
        ext44100.copyInto(header, 28)
        writeAscii(header, 38, "SSND")
        writeU32BE(header, 42, ssndSize.toLong())
        writeU32BE(header, 46, 0L)
        writeU32BE(header, 50, 0L)

        FileOutputStream(file).use { out ->
            out.write(header)
            val buf = ByteArray(2048 * 4)
            var frame = 0
            var phase = 0.0
            while (frame < totalFrames) {
                val n = minOf(2048, totalFrames - frame)
                for (i in 0 until n) {
                    val f = frame + i
                    val t = f.toDouble() / sr
                    val env = fadeEnvelope(t, durationSec.toDouble())
                    // Smooth log-sweep from 80 Hz -> 4000 Hz + harmonic reference
                    val freq = 80.0 * exp(kotlin.math.ln(4000.0 / 80.0) * (t / durationSec))
                    phase += 2.0 * PI * freq / sr
                    val l = (0.35 * sin(phase) + 0.15 * sin(2.0 * PI * 196.0 * t)) * env
                    val r = (0.35 * sin(phase + 0.4) + 0.15 * sin(2.0 * PI * 293.66 * t)) * env
                    val il = (l.coerceIn(-1.0, 1.0) * 32767.0).toInt()
                    val ir = (r.coerceIn(-1.0, 1.0) * 32767.0).toInt()
                    val o = i * 4
                    buf[o] = ((il ushr 8) and 0xFF).toByte()
                    buf[o + 1] = (il and 0xFF).toByte()
                    buf[o + 2] = ((ir ushr 8) and 0xFF).toByte()
                    buf[o + 3] = (ir and 0xFF).toByte()
                }
                out.write(buf, 0, n * 4)
                frame += n
            }
        }
    }

    /**
     * Writes a genuine 1st/2nd-order sigma-delta modulated DSD64 (.dsf) stereo reference file.
     */
    private fun writeDsfDsd64(file: File, durationSec: Int) {
        val dsdRate = 2_822_400
        val blockSize = 4096 // bytes per channel per block
        val rawBytesPerCh = (dsdRate * durationSec) / 8
        val numBlocks = rawBytesPerCh / blockSize
        val totalSamples = numBlocks.toLong() * blockSize * 8L
        val dataPayload = numBlocks.toLong() * blockSize * 2L
        val dataChunkSize = 12L + dataPayload
        val totalFileSize = 28L + 52L + dataChunkSize

        val hdr = ByteArray(92)
        // DSD chunk (28 bytes)
        writeAscii(hdr, 0, "DSD ")
        writeU64LE(hdr, 4, 28L)
        writeU64LE(hdr, 12, totalFileSize)
        writeU64LE(hdr, 20, 0L) // no metadata offset
        // fmt chunk (52 bytes)
        writeAscii(hdr, 28, "fmt ")
        writeU64LE(hdr, 32, 52L)
        writeU32LE(hdr, 40, 1L) // format version
        writeU32LE(hdr, 44, 0L) // DSD raw
        writeU32LE(hdr, 48, 2L) // stereo
        writeU32LE(hdr, 52, 2L) // 2 channels
        writeU32LE(hdr, 56, dsdRate.toLong())
        writeU32LE(hdr, 60, 1L) // LSB-first
        writeU64LE(hdr, 64, totalSamples)
        writeU32LE(hdr, 72, blockSize.toLong())
        writeU32LE(hdr, 76, 0L)
        // data chunk header (12 bytes)
        writeAscii(hdr, 80, "data")
        writeU64LE(hdr, 84, dataChunkSize)

        FileOutputStream(file).use { out ->
            out.write(hdr)
            var int1L = 0.0; var int2L = 0.0
            var int1R = 0.0; var int2R = 0.0
            val blockL = ByteArray(blockSize)
            val blockR = ByteArray(blockSize)
            var sampleIdx = 0L
            val wL = 2.0 * PI * 440.0 / dsdRate
            val wR = 2.0 * PI * 554.37 / dsdRate

            for (b in 0 until numBlocks) {
                for (byteIdx in 0 until blockSize) {
                    var bL = 0
                    var bR = 0
                    for (bit in 0 until 8) {
                        val inL = 0.42 * sin(wL * sampleIdx)
                        val inR = 0.42 * sin(wR * sampleIdx)
                        val qL = if (int2L >= 0.0) 1.0 else -1.0
                        val qR = if (int2R >= 0.0) 1.0 else -1.0
                        int1L += (inL - qL) * 0.5
                        int2L += (int1L - qL) * 0.5
                        int1R += (inR - qR) * 0.5
                        int2R += (int1R - qR) * 0.5
                        // LSB-first packing per DSF specification
                        if (qL > 0.0) bL = bL or (1 shl bit)
                        if (qR > 0.0) bR = bR or (1 shl bit)
                        sampleIdx++
                    }
                    blockL[byteIdx] = bL.toByte()
                    blockR[byteIdx] = bR.toByte()
                }
                out.write(blockL)
                out.write(blockR)
            }
        }
    }

    private fun fadeEnvelope(t: Double, total: Double): Double {
        val fadeIn = (t / 0.25).coerceIn(0.0, 1.0)
        val fadeOut = ((total - t) / 0.35).coerceIn(0.0, 1.0)
        return fadeIn * fadeOut
    }

    private fun writeAscii(b: ByteArray, o: Int, s: String) {
        s.toByteArray(Charsets.ISO_8859_1).copyInto(b, o)
    }

    private fun writeU16LE(b: ByteArray, o: Int, v: Int) {
        b[o] = (v and 0xFF).toByte()
        b[o + 1] = ((v ushr 8) and 0xFF).toByte()
    }

    private fun writeU16BE(b: ByteArray, o: Int, v: Int) {
        b[o] = ((v ushr 8) and 0xFF).toByte()
        b[o + 1] = (v and 0xFF).toByte()
    }

    private fun writeU32LE(b: ByteArray, o: Int, v: Long) {
        b[o] = (v and 0xFF).toByte()
        b[o + 1] = ((v ushr 8) and 0xFF).toByte()
        b[o + 2] = ((v ushr 16) and 0xFF).toByte()
        b[o + 3] = ((v ushr 24) and 0xFF).toByte()
    }

    private fun writeU32BE(b: ByteArray, o: Int, v: Long) {
        b[o] = ((v ushr 24) and 0xFF).toByte()
        b[o + 1] = ((v ushr 16) and 0xFF).toByte()
        b[o + 2] = ((v ushr 8) and 0xFF).toByte()
        b[o + 3] = (v and 0xFF).toByte()
    }

    private fun writeU64LE(b: ByteArray, o: Int, v: Long) {
        writeU32LE(b, o, v and 0xFFFFFFFFL)
        writeU32LE(b, o + 4, (v ushr 32) and 0xFFFFFFFFL)
    }
}

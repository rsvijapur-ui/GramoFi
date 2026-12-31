package com.auradac.player.audio.decoder

import android.content.Context
import android.net.Uri
import android.os.ParcelFileDescriptor
import java.io.Closeable
import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.channels.FileChannel
import kotlin.math.pow

interface RandomAccessSource : Closeable {
    val length: Long
    var position: Long
    fun read(buffer: ByteArray, offset: Int = 0, count: Int = buffer.size - offset): Int
    fun readFully(buffer: ByteArray, offset: Int = 0, count: Int = buffer.size - offset): Boolean {
        var total = 0
        while (total < count) {
            val n = read(buffer, offset + total, count - total)
            if (n <= 0) return false
            total += n
        }
        return true
    }

    fun readBytes(count: Int): ByteArray? {
        if (count < 0) return null
        val arr = ByteArray(count)
        return if (readFully(arr, 0, count)) arr else null
    }
}

class FileChannelSource private constructor(
    private val channel: FileChannel,
    private val closableResource: Closeable
) : RandomAccessSource {
    override val length: Long get() = channel.size()
    override var position: Long
        get() = channel.position()
        set(value) {
            channel.position(value.coerceIn(0L, length))
        }

    override fun read(buffer: ByteArray, offset: Int, count: Int): Int {
        val bb = ByteBuffer.wrap(buffer, offset, count)
        return channel.read(bb)
    }

    override fun close() {
        runCatching { channel.close() }
        runCatching { closableResource.close() }
    }

    companion object {
        fun openFile(file: File): FileChannelSource {
            val raf = RandomAccessFile(file, "r")
            return FileChannelSource(raf.channel, raf)
        }

        fun openUri(context: Context, uriString: String): FileChannelSource {
            val uri = Uri.parse(uriString)
            if (uri.scheme.isNullOrEmpty() || uri.scheme == "file") {
                val path = uri.path ?: uriString
                return openFile(File(path))
            }
            val pfd: ParcelFileDescriptor = context.contentResolver.openFileDescriptor(uri, "r")
                ?: throw IllegalStateException("Cannot open audio URI: $uriString")
            val fis = ParcelFileDescriptor.AutoCloseInputStream(pfd)
            return FileChannelSource(fis.channel, fis)
        }
    }
}

object BinaryIo {
    fun readU16LE(b: ByteArray, o: Int = 0): Int =
        (b[o].toInt() and 0xFF) or ((b[o + 1].toInt() and 0xFF) shl 8)

    fun readU16BE(b: ByteArray, o: Int = 0): Int =
        ((b[o].toInt() and 0xFF) shl 8) or (b[o + 1].toInt() and 0xFF)

    fun readU24BE(b: ByteArray, o: Int = 0): Int =
        ((b[o].toInt() and 0xFF) shl 16) or
            ((b[o + 1].toInt() and 0xFF) shl 8) or
            (b[o + 2].toInt() and 0xFF)

    fun readU32LE(b: ByteArray, o: Int = 0): Long =
        (b[o].toLong() and 0xFFL) or
            ((b[o + 1].toLong() and 0xFFL) shl 8) or
            ((b[o + 2].toLong() and 0xFFL) shl 16) or
            ((b[o + 3].toLong() and 0xFFL) shl 24)

    fun readU32BE(b: ByteArray, o: Int = 0): Long =
        ((b[o].toLong() and 0xFFL) shl 24) or
            ((b[o + 1].toLong() and 0xFFL) shl 16) or
            ((b[o + 2].toLong() and 0xFFL) shl 8) or
            (b[o + 3].toLong() and 0xFFL)

    fun readS32LE(b: ByteArray, o: Int = 0): Int = readU32LE(b, o).toInt()
    fun readS32BE(b: ByteArray, o: Int = 0): Int = readU32BE(b, o).toInt()

    fun readU64LE(b: ByteArray, o: Int = 0): Long =
        readU32LE(b, o) or (readU32LE(b, o + 4) shl 32)

    fun readU64BE(b: ByteArray, o: Int = 0): Long =
        (readU32BE(b, o) shl 32) or readU32BE(b, o + 4)

    fun readAscii(b: ByteArray, o: Int = 0, len: Int = 4): String =
        String(b, o, len, Charsets.ISO_8859_1)

    fun readFloat32LE(b: ByteArray, o: Int = 0): Float =
        java.lang.Float.intBitsToFloat(readS32LE(b, o))

    fun readFloat32BE(b: ByteArray, o: Int = 0): Float =
        java.lang.Float.intBitsToFloat(readS32BE(b, o))

    fun readFloat64LE(b: ByteArray, o: Int = 0): Double =
        java.lang.Double.longBitsToDouble(readU64LE(b, o))

    /**
     * Parses an 80-bit IEEE 754 extended precision float used in AIFF COMM chunks.
     */
    fun readExtended80BE(b: ByteArray, o: Int = 0): Double {
        val expRaw = ((b[o].toInt() and 0x7F) shl 8) or (b[o + 1].toInt() and 0xFF)
        val sign = if ((b[o].toInt() and 0x80) != 0) -1.0 else 1.0
        var mantissa = 0L
        for (i in 2 until 10) {
            mantissa = (mantissa shl 8) or (b[o + i].toLong() and 0xFFL)
        }
        if (expRaw == 0 && mantissa == 0L) return 0.0
        if (expRaw == 0x7FFF) return 0.0
        val exponent = expRaw - 16383 - 63
        // Handle unsigned 64-bit mantissa safely
        val unsignedMantissa = if (mantissa >= 0L) {
            mantissa.toDouble()
        } else {
            (mantissa ushr 1).toDouble() * 2.0 + (mantissa and 1L).toDouble()
        }
        return sign * unsignedMantissa * 2.0.pow(exponent.toDouble())
    }

    fun readSynchsafeInt(b: ByteArray, o: Int = 0): Int =
        ((b[o].toInt() and 0x7F) shl 21) or
            ((b[o + 1].toInt() and 0x7F) shl 14) or
            ((b[o + 2].toInt() and 0x7F) shl 7) or
            (b[o + 3].toInt() and 0x7F)
}

/**
 * Decoded stereo audio block. Either [floatSamples] (normalized -1..+1 interleaved L,R)
 * or [dopBytes] (24-bit packed DSD-over-PCM 3 bytes/sample or 32-bit container) may be provided.
 */
data class DecodedAudioChunk(
    val frames: Int,
    val sampleRateHz: Int,
    val channels: Int,
    val sourceBitDepth: Int,
    val floatSamples: FloatArray,
    val rawIntPcm: ByteArray? = null,
    val rawIntBitDepth: Int = 0,
    val isDop: Boolean = false
)

interface HiResAudioDecoder : Closeable {
    val sampleRateHz: Int
    val sourceBitDepth: Int
    val channels: Int
    val totalFrames: Long
    val durationMs: Long
    val isDopOutput: Boolean
    val formatLabel: String

    /**
     * Reads up to [maxFrames] stereo frames. Returns null at EOF.
     */
    fun readFrames(maxFrames: Int = 2048): DecodedAudioChunk?

    /**
     * Seeks to position in milliseconds.
     */
    fun seekToMs(positionMs: Long)
}

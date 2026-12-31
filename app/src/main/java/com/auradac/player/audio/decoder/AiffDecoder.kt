package com.auradac.player.audio.decoder

import com.auradac.player.audio.decoder.BinaryIo.readAscii
import com.auradac.player.audio.decoder.BinaryIo.readExtended80BE
import com.auradac.player.audio.decoder.BinaryIo.readFloat32BE
import com.auradac.player.audio.decoder.BinaryIo.readS32BE
import com.auradac.player.audio.decoder.BinaryIo.readU16BE
import com.auradac.player.audio.decoder.BinaryIo.readU32BE
import kotlin.math.roundToInt

/**
 * Pure-Kotlin streaming AIFF / AIFC decoder supporting 16/24/32-bit big-endian PCM,
 * little-endian 'sowt', and 32-bit float 'fl32'.
 */
class AiffDecoder(
    private val source: RandomAccessSource
) : HiResAudioDecoder {

    override var sampleRateHz: Int = 44100
        private set
    override var sourceBitDepth: Int = 16
        private set
    override var channels: Int = 2
        private set
    override var totalFrames: Long = 0L
        private set
    override val durationMs: Long
        get() = if (sampleRateHz > 0) (totalFrames * 1000L) / sampleRateHz else 0L
    override val isDopOutput: Boolean = false
    override val formatLabel: String = "AIFF"

    private var dataOffset: Long = 0L
    private var blockAlign: Int = 4
    private var isLittleEndian: Boolean = false
    private var isFloat: Boolean = false
    private var framesRead: Long = 0L

    init {
        parseHeaders()
        source.position = dataOffset
    }

    private fun parseHeaders() {
        source.position = 0L
        val header = source.readBytes(12) ?: throw IllegalArgumentException("Invalid AIFF file")
        val form = readAscii(header, 0, 4)
        val type = readAscii(header, 8, 4)
        if (form != "FORM" || (type != "AIFF" && type != "AIFC")) {
            throw IllegalArgumentException("Not a valid AIFF/AIFC file")
        }

        var foundComm = false
        var foundSsnd = false
        val chunkHeader = ByteArray(8)

        while (source.position + 8 <= source.length) {
            if (!source.readFully(chunkHeader)) break
            val id = readAscii(chunkHeader, 0, 4)
            val size = readU32BE(chunkHeader, 4)
            val chunkStart = source.position

            when (id) {
                "COMM" -> {
                    val body = source.readBytes(size.toInt().coerceAtMost(64))
                        ?: throw IllegalArgumentException("Corrupt AIFF COMM chunk")
                    if (body.size < 18) throw IllegalArgumentException("Truncated AIFF COMM chunk")
                    channels = readU16BE(body, 0).coerceIn(1, 8)
                    totalFrames = readU32BE(body, 2)
                    sourceBitDepth = readU16BE(body, 6).coerceAtLeast(8)
                    sampleRateHz = readExtended80BE(body, 8).roundToInt().coerceAtLeast(8000)

                    if (type == "AIFC" && body.size >= 22) {
                        val comp = readAscii(body, 18, 4)
                        when (comp) {
                            "NONE" -> {
                                isLittleEndian = false
                                isFloat = false
                            }
                            "sowt" -> {
                                isLittleEndian = true
                                isFloat = false
                            }
                            "fl32", "FL32" -> {
                                isLittleEndian = false
                                isFloat = true
                                sourceBitDepth = 32
                            }
                            else -> throw IllegalArgumentException("Unsupported AIFC compression: $comp")
                        }
                    }
                    val bytesPerSample = ((sourceBitDepth + 7) / 8).coerceAtLeast(1)
                    blockAlign = bytesPerSample * channels
                    foundComm = true
                }
                "SSND" -> {
                    val ssndHdr = source.readBytes(8)
                        ?: throw IllegalArgumentException("Corrupt AIFF SSND chunk")
                    val offset = readU32BE(ssndHdr, 0)
                    dataOffset = chunkStart + 8L + offset
                    foundSsnd = true
                    break
                }
            }
            val padded = size + (size and 1L)
            source.position = (chunkStart + padded).coerceAtMost(source.length)
        }

        if (!foundComm || !foundSsnd) {
            throw IllegalArgumentException("Missing AIFF COMM or SSND chunk")
        }
        val availableFrames = if (blockAlign > 0) (source.length - dataOffset).coerceAtLeast(0L) / blockAlign else 0L
        if (totalFrames <= 0L || totalFrames > availableFrames) {
            totalFrames = availableFrames
        }
    }

    override fun readFrames(maxFrames: Int): DecodedAudioChunk? {
        val remaining = totalFrames - framesRead
        if (remaining <= 0L) return null
        val toRead = minOf(maxFrames.toLong(), remaining).toInt()
        val raw = ByteArray(toRead * blockAlign)
        val got = source.read(raw, 0, raw.size)
        if (got <= 0) return null
        val actualFrames = got / blockAlign
        if (actualFrames <= 0) return null
        framesRead += actualFrames

        val bps = ((sourceBitDepth + 7) / 8).coerceAtLeast(1)
        val out = FloatArray(actualFrames * 2)
        for (f in 0 until actualFrames) {
            val base = f * blockAlign
            val l = decodeSample(raw, base, bps)
            val r = if (channels >= 2) decodeSample(raw, base + bps, bps) else l
            out[f * 2] = l
            out[f * 2 + 1] = r
        }

        // Provide little-endian raw PCM bytes for bit-perfect AudioTrack output
        val rawLe = if (!isFloat && (bps == 2 || bps == 3)) {
            ByteArray(actualFrames * 2 * bps).also { dst ->
                for (f in 0 until actualFrames) {
                    val srcL = f * blockAlign
                    val srcR = if (channels >= 2) srcL + bps else srcL
                    val dstL = f * 2 * bps
                    val dstR = dstL + bps
                    copyAsLe(raw, srcL, dst, dstL, bps)
                    copyAsLe(raw, srcR, dst, dstR, bps)
                }
            }
        } else null

        return DecodedAudioChunk(
            frames = actualFrames,
            sampleRateHz = sampleRateHz,
            channels = 2,
            sourceBitDepth = sourceBitDepth,
            floatSamples = out,
            rawIntPcm = rawLe,
            rawIntBitDepth = if (rawLe != null) bps * 8 else 0,
            isDop = false
        )
    }

    private fun copyAsLe(src: ByteArray, srcOff: Int, dst: ByteArray, dstOff: Int, bps: Int) {
        if (isLittleEndian) {
            for (i in 0 until bps) dst[dstOff + i] = src[srcOff + i]
        } else {
            for (i in 0 until bps) dst[dstOff + i] = src[srcOff + (bps - 1 - i)]
        }
    }

    private fun decodeSample(buf: ByteArray, o: Int, bps: Int): Float {
        if (o + bps > buf.size) return 0f
        if (isFloat && bps == 4) return readFloat32BE(buf, o)
        return when (bps) {
            1 -> buf[o].toFloat() / 128f
            2 -> if (isLittleEndian) {
                ((buf[o].toInt() and 0xFF) or (buf[o + 1].toInt() shl 8)).toShort().toFloat() / 32768f
            } else {
                ((buf[o].toInt() shl 8) or (buf[o + 1].toInt() and 0xFF)).toShort().toFloat() / 32768f
            }
            3 -> if (isLittleEndian) {
                ((buf[o].toInt() and 0xFF) or ((buf[o + 1].toInt() and 0xFF) shl 8) or (buf[o + 2].toInt() shl 16)).toFloat() / 8388608f
            } else {
                ((buf[o].toInt() shl 16) or ((buf[o + 1].toInt() and 0xFF) shl 8) or (buf[o + 2].toInt() and 0xFF)).toFloat() / 8388608f
            }
            4 -> if (isLittleEndian) {
                BinaryIo.readS32LE(buf, o).toDouble().div(2147483648.0).toFloat()
            } else {
                readS32BE(buf, o).toDouble().div(2147483648.0).toFloat()
            }
            else -> 0f
        }
    }

    override fun seekToMs(positionMs: Long) {
        val targetFrame = ((positionMs.coerceAtLeast(0L) * sampleRateHz) / 1000L)
            .coerceIn(0L, totalFrames)
        framesRead = targetFrame
        source.position = dataOffset + targetFrame * blockAlign
    }

    override fun close() {
        source.close()
    }
}

package com.auradac.player.audio.decoder

import com.auradac.player.audio.decoder.BinaryIo.readAscii
import com.auradac.player.audio.decoder.BinaryIo.readFloat32LE
import com.auradac.player.audio.decoder.BinaryIo.readFloat64LE
import com.auradac.player.audio.decoder.BinaryIo.readS32LE
import com.auradac.player.audio.decoder.BinaryIo.readU16LE
import com.auradac.player.audio.decoder.BinaryIo.readU32LE
import com.auradac.player.audio.decoder.BinaryIo.readU64LE

/**
 * Pure-Kotlin streaming WAV / RF64 decoder supporting 8/16/24/32-bit PCM,
 * 32/64-bit IEEE float, WAVE_FORMAT_EXTENSIBLE, and arbitrary Hi-Res sample rates.
 */
class WavDecoder(
    private val source: RandomAccessSource,
    private val preserveRawPcm: Boolean = true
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
    override val formatLabel: String = "WAV"

    private var dataOffset: Long = 0L
    private var dataSize: Long = 0L
    private var blockAlign: Int = 4
    private var isFloatFormat: Boolean = false
    private var framesRead: Long = 0L

    init {
        parseHeaders()
        source.position = dataOffset
    }

    private fun parseHeaders() {
        source.position = 0L
        val header = source.readBytes(12) ?: throw IllegalArgumentException("Invalid WAV file")
        val riffId = readAscii(header, 0, 4)
        val waveId = readAscii(header, 8, 4)
        if ((riffId != "RIFF" && riffId != "RF64") || waveId != "WAVE") {
            throw IllegalArgumentException("Not a valid RIFF/WAVE file")
        }

        var rf64DataSize: Long = -1L
        var foundFmt = false
        var foundData = false
        val chunkHeader = ByteArray(8)

        while (source.position + 8 <= source.length) {
            if (!source.readFully(chunkHeader)) break
            val id = readAscii(chunkHeader, 0, 4)
            val size = readU32LE(chunkHeader, 4)
            val chunkStart = source.position

            when (id) {
                "ds64" -> {
                    val body = source.readBytes(size.toInt().coerceAtMost(64))
                    if (body != null && body.size >= 16) {
                        rf64DataSize = readU64LE(body, 8)
                    }
                }
                "fmt " -> {
                    val body = source.readBytes(size.toInt().coerceAtMost(128))
                        ?: throw IllegalArgumentException("Corrupt WAV fmt chunk")
                    if (body.size < 16) throw IllegalArgumentException("Truncated WAV fmt chunk")
                    val audioFormat = readU16LE(body, 0)
                    channels = readU16LE(body, 2).coerceIn(1, 8)
                    sampleRateHz = readU32LE(body, 4).toInt().coerceAtLeast(8000)
                    blockAlign = readU16LE(body, 12).coerceAtLeast(1)
                    sourceBitDepth = readU16LE(body, 14)

                    isFloatFormat = when (audioFormat) {
                        3 -> true // IEEE Float
                        0xFFFE -> { // WAVE_FORMAT_EXTENSIBLE
                            if (body.size >= 26) {
                                val subFormat = readU16LE(body, 24)
                                subFormat == 3
                            } else false
                        }
                        1 -> false // PCM
                        else -> throw IllegalArgumentException("Unsupported WAV format tag: $audioFormat")
                    }
                    foundFmt = true
                }
                "data" -> {
                    dataOffset = chunkStart
                    dataSize = if (size == 0xFFFFFFFFL && rf64DataSize > 0L) rf64DataSize else size
                    dataSize = dataSize.coerceAtMost(source.length - chunkStart)
                    foundData = true
                    break
                }
            }

            val padded = size + (size and 1L)
            source.position = (chunkStart + padded).coerceAtMost(source.length)
        }

        if (!foundFmt || !foundData) {
            throw IllegalArgumentException("Missing WAV fmt or data chunk")
        }
        totalFrames = if (blockAlign > 0) dataSize / blockAlign else 0L
    }

    override fun readFrames(maxFrames: Int): DecodedAudioChunk? {
        val remaining = totalFrames - framesRead
        if (remaining <= 0L) return null
        val toRead = minOf(maxFrames.toLong(), remaining).toInt()
        val bytesToRead = toRead * blockAlign
        val raw = ByteArray(bytesToRead)
        val got = source.read(raw, 0, bytesToRead)
        if (got <= 0) return null
        val actualFrames = got / blockAlign
        if (actualFrames <= 0) return null
        framesRead += actualFrames

        val outFloat = FloatArray(actualFrames * 2)
        val bytesPerSample = (sourceBitDepth / 8).coerceAtLeast(1)

        for (f in 0 until actualFrames) {
            val frameBase = f * blockAlign
            val left = decodeSample(raw, frameBase, bytesPerSample)
            val right = if (channels >= 2) {
                decodeSample(raw, frameBase + bytesPerSample, bytesPerSample)
            } else {
                left
            }
            outFloat[f * 2] = left
            outFloat[f * 2 + 1] = right
        }

        val passthroughRaw = if (preserveRawPcm && !isFloatFormat && channels == 2 &&
            (sourceBitDepth == 16 || sourceBitDepth == 24 || sourceBitDepth == 32)
        ) {
            if (got == bytesToRead) raw else raw.copyOf(actualFrames * blockAlign)
        } else null

        return DecodedAudioChunk(
            frames = actualFrames,
            sampleRateHz = sampleRateHz,
            channels = 2,
            sourceBitDepth = sourceBitDepth,
            floatSamples = outFloat,
            rawIntPcm = passthroughRaw,
            rawIntBitDepth = if (passthroughRaw != null) sourceBitDepth else 0,
            isDop = false
        )
    }

    private fun decodeSample(buf: ByteArray, offset: Int, bytesPerSample: Int): Float {
        if (offset + bytesPerSample > buf.size) return 0f
        return if (isFloatFormat) {
            when (bytesPerSample) {
                4 -> readFloat32LE(buf, offset)
                8 -> readFloat64LE(buf, offset).toFloat()
                else -> 0f
            }
        } else {
            when (bytesPerSample) {
                1 -> ((buf[offset].toInt() and 0xFF) - 128) / 128f
                2 -> {
                    val v = (buf[offset].toInt() and 0xFF) or (buf[offset + 1].toInt() shl 8)
                    v.toShort().toFloat() / 32768f
                }
                3 -> {
                    val v = (buf[offset].toInt() and 0xFF) or
                        ((buf[offset + 1].toInt() and 0xFF) shl 8) or
                        (buf[offset + 2].toInt() shl 16)
                    v.toFloat() / 8388608f
                }
                4 -> readS32LE(buf, offset).toDouble().div(2147483648.0).toFloat()
                else -> 0f
            }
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

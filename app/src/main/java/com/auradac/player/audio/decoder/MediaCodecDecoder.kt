package com.auradac.player.audio.decoder

import android.content.Context
import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import android.os.Build
import java.io.File
import java.nio.ByteOrder

/**
 * High-resolution MediaExtractor + MediaCodec streaming PCM decoder for
 * FLAC, ALAC, MP3, AAC, M4A, OGG, and Opus.
 * Requests 24-bit/float PCM output when available to preserve full Hi-Res headroom.
 */
class MediaCodecDecoder(
    context: Context,
    uriString: String,
    override val formatLabel: String,
    private val knownBitDepth: Int = 16,
    private val preserveRawPcm: Boolean = true
) : HiResAudioDecoder {

    private val extractor = MediaExtractor()
    private val codec: MediaCodec
    private val bufferInfo = MediaCodec.BufferInfo()
    private var isInputEof = false
    private var isOutputEof = false
    private var pcmEncoding = AudioFormat.ENCODING_PCM_16BIT

    override var sampleRateHz: Int = 44100
        private set
    override var sourceBitDepth: Int = knownBitDepth
        private set
    override var channels: Int = 2
        private set
    override var totalFrames: Long = 0L
        private set
    override var durationMs: Long = 0L
        private set
    override val isDopOutput: Boolean = false

    // Carry-over buffer when codec returns more frames than requested
    private var carryFloat = FloatArray(0)
    private var carryRaw = ByteArray(0)
    private var carryRawBps = 2
    private var carryPos = 0

    init {
        val uri = Uri.parse(uriString)
        if (uri.scheme.isNullOrEmpty() || uri.scheme == "file") {
            val path = uri.path ?: uriString
            extractor.setDataSource(File(path).absolutePath)
        } else {
            extractor.setDataSource(context, uri, null)
        }

        var audioTrackIndex = -1
        var selectedFormat: MediaFormat? = null
        for (i in 0 until extractor.trackCount) {
            val fmt = extractor.getTrackFormat(i)
            val mime = fmt.getString(MediaFormat.KEY_MIME) ?: ""
            if (mime.startsWith("audio/")) {
                audioTrackIndex = i
                selectedFormat = fmt
                break
            }
        }
        if (audioTrackIndex < 0 || selectedFormat == null) {
            extractor.release()
            throw IllegalArgumentException("No audio track found in $uriString")
        }

        extractor.selectTrack(audioTrackIndex)
        sampleRateHz = selectedFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE)
        channels = selectedFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceIn(1, 8)
        if (selectedFormat.containsKey(MediaFormat.KEY_DURATION)) {
            durationMs = selectedFormat.getLong(MediaFormat.KEY_DURATION) / 1000L
            totalFrames = (durationMs * sampleRateHz) / 1000L
        }

        val mime = selectedFormat.getString(MediaFormat.KEY_MIME) ?: "audio/raw"
        // Request higher PCM precision for Hi-Res lossless streams
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && knownBitDepth > 16) {
            selectedFormat.setInteger(MediaFormat.KEY_PCM_ENCODING, AudioFormat.ENCODING_PCM_24BIT_PACKED)
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && knownBitDepth > 16) {
            selectedFormat.setInteger(MediaFormat.KEY_PCM_ENCODING, AudioFormat.ENCODING_PCM_FLOAT)
        }

        codec = try {
            val c = MediaCodec.createDecoderByType(mime)
            c.configure(selectedFormat, null, null, 0)
            c
        } catch (_: Exception) {
            // Retry with default 16-bit PCM encoding if device decoder rejects 24-bit/float hint
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                selectedFormat.setInteger(MediaFormat.KEY_PCM_ENCODING, AudioFormat.ENCODING_PCM_16BIT)
            }
            val c = MediaCodec.createDecoderByType(mime)
            c.configure(selectedFormat, null, null, 0)
            c
        }
        codec.start()

        val outFmt = runCatching { codec.outputFormat }.getOrNull()
        if (outFmt != null && outFmt.containsKey(MediaFormat.KEY_PCM_ENCODING)) {
            pcmEncoding = outFmt.getInteger(MediaFormat.KEY_PCM_ENCODING)
        }
    }

    override fun readFrames(maxFrames: Int): DecodedAudioChunk? {
        while (carryPos >= carryFloat.size / 2) {
            if (isOutputEof) return null
            if (!decodeNextOutputBuffer()) {
                if (isOutputEof) return null
            }
        }

        val available = (carryFloat.size / 2) - carryPos
        val count = minOf(available, maxFrames)
        val outFloat = carryFloat.copyOfRange(carryPos * 2, (carryPos + count) * 2)
        val outRaw = if (preserveRawPcm && carryRaw.isNotEmpty() && carryRawBps > 0) {
            val byteStart = carryPos * 2 * carryRawBps
            val byteEnd = (carryPos + count) * 2 * carryRawBps
            if (byteEnd <= carryRaw.size) carryRaw.copyOfRange(byteStart, byteEnd) else null
        } else null
        carryPos += count

        val reportedBits = when (pcmEncoding) {
            AudioFormat.ENCODING_PCM_24BIT_PACKED -> maxOf(sourceBitDepth, 24)
            AudioFormat.ENCODING_PCM_32BIT -> maxOf(sourceBitDepth, 32)
            AudioFormat.ENCODING_PCM_FLOAT -> maxOf(sourceBitDepth, 24)
            else -> sourceBitDepth
        }

        return DecodedAudioChunk(
            frames = count,
            sampleRateHz = sampleRateHz,
            channels = 2,
            sourceBitDepth = reportedBits,
            floatSamples = outFloat,
            rawIntPcm = outRaw,
            rawIntBitDepth = if (outRaw != null) carryRawBps * 8 else 0,
            isDop = false
        )
    }

    private fun decodeNextOutputBuffer(): Boolean {
        // Feed input buffer if available
        if (!isInputEof) {
            val inIdx = codec.dequeueInputBuffer(5000L)
            if (inIdx >= 0) {
                val inBuf = codec.getInputBuffer(inIdx)
                if (inBuf != null) {
                    val sampleSize = extractor.readSampleData(inBuf, 0)
                    if (sampleSize < 0) {
                        codec.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                        isInputEof = true
                    } else {
                        val pts = extractor.sampleTime.coerceAtLeast(0L)
                        codec.queueInputBuffer(inIdx, 0, sampleSize, pts, 0)
                        extractor.advance()
                    }
                }
            }
        }

        val outIdx = codec.dequeueOutputBuffer(bufferInfo, 5000L)
        return when {
            outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                val newFmt = codec.outputFormat
                if (newFmt.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                    sampleRateHz = newFmt.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                }
                if (newFmt.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                    channels = newFmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceIn(1, 8)
                }
                if (newFmt.containsKey(MediaFormat.KEY_PCM_ENCODING)) {
                    pcmEncoding = newFmt.getInteger(MediaFormat.KEY_PCM_ENCODING)
                }
                false
            }
            outIdx == MediaCodec.INFO_TRY_AGAIN_LATER -> false
            outIdx >= 0 -> {
                val outBuf = codec.getOutputBuffer(outIdx)
                val size = bufferInfo.size
                if (outBuf != null && size > 0) {
                    outBuf.position(bufferInfo.offset)
                    outBuf.limit(bufferInfo.offset + size)
                    val bytes = ByteArray(size)
                    outBuf.get(bytes)
                    convertOutputBytes(bytes)
                }
                codec.releaseOutputBuffer(outIdx, false)
                if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                    isOutputEof = true
                }
                size > 0
            }
            else -> false
        }
    }

    private fun convertOutputBytes(bytes: ByteArray) {
        val isLe = ByteOrder.nativeOrder() == ByteOrder.LITTLE_ENDIAN
        when (pcmEncoding) {
            AudioFormat.ENCODING_PCM_FLOAT -> {
                val bps = 4
                val frameBytes = bps * channels
                val frames = bytes.size / frameBytes
                val out = FloatArray(frames * 2)
                for (f in 0 until frames) {
                    val base = f * frameBytes
                    val l = readFloat(bytes, base, isLe)
                    val r = if (channels >= 2) readFloat(bytes, base + 4, isLe) else l
                    out[f * 2] = l
                    out[f * 2 + 1] = r
                }
                carryFloat = out
                carryRaw = ByteArray(0)
                carryRawBps = 0
                carryPos = 0
            }
            AudioFormat.ENCODING_PCM_24BIT_PACKED -> {
                val bps = 3
                val frameBytes = bps * channels
                val frames = bytes.size / frameBytes
                val out = FloatArray(frames * 2)
                val stereoRaw = ByteArray(frames * 2 * 3)
                for (f in 0 until frames) {
                    val base = f * frameBytes
                    val lRaw = read24(bytes, base)
                    val rRaw = if (channels >= 2) read24(bytes, base + 3) else lRaw
                    out[f * 2] = lRaw / 8388608f
                    out[f * 2 + 1] = rRaw / 8388608f
                    val dst = f * 6
                    stereoRaw[dst] = bytes[base]
                    stereoRaw[dst + 1] = bytes[base + 1]
                    stereoRaw[dst + 2] = bytes[base + 2]
                    val rBase = if (channels >= 2) base + 3 else base
                    stereoRaw[dst + 3] = bytes[rBase]
                    stereoRaw[dst + 4] = bytes[rBase + 1]
                    stereoRaw[dst + 5] = bytes[rBase + 2]
                }
                carryFloat = out
                carryRaw = stereoRaw
                carryRawBps = 3
                carryPos = 0
            }
            AudioFormat.ENCODING_PCM_32BIT -> {
                val bps = 4
                val frameBytes = bps * channels
                val frames = bytes.size / frameBytes
                val out = FloatArray(frames * 2)
                for (f in 0 until frames) {
                    val base = f * frameBytes
                    val l = read32(bytes, base, isLe)
                    val r = if (channels >= 2) read32(bytes, base + 4, isLe) else l
                    out[f * 2] = (l.toDouble() / 2147483648.0).toFloat()
                    out[f * 2 + 1] = (r.toDouble() / 2147483648.0).toFloat()
                }
                carryFloat = out
                carryRaw = if (channels == 2) bytes else ByteArray(0)
                carryRawBps = if (channels == 2) 4 else 0
                carryPos = 0
            }
            else -> { // 16-bit PCM
                val bps = 2
                val frameBytes = bps * channels
                val frames = bytes.size / frameBytes
                val out = FloatArray(frames * 2)
                val stereoRaw = ByteArray(frames * 4)
                for (f in 0 until frames) {
                    val base = f * frameBytes
                    val l = ((bytes[base].toInt() and 0xFF) or (bytes[base + 1].toInt() shl 8)).toShort()
                    val rBase = if (channels >= 2) base + 2 else base
                    val r = ((bytes[rBase].toInt() and 0xFF) or (bytes[rBase + 1].toInt() shl 8)).toShort()
                    out[f * 2] = l / 32768f
                    out[f * 2 + 1] = r / 32768f
                    val dst = f * 4
                    stereoRaw[dst] = bytes[base]
                    stereoRaw[dst + 1] = bytes[base + 1]
                    stereoRaw[dst + 2] = bytes[rBase]
                    stereoRaw[dst + 3] = bytes[rBase + 1]
                }
                carryFloat = out
                carryRaw = stereoRaw
                carryRawBps = 2
                carryPos = 0
            }
        }
    }

    private fun read24(b: ByteArray, o: Int): Int =
        (b[o].toInt() and 0xFF) or ((b[o + 1].toInt() and 0xFF) shl 8) or (b[o + 2].toInt() shl 16)

    private fun read32(b: ByteArray, o: Int, isLe: Boolean): Int =
        if (isLe) BinaryIo.readS32LE(b, o) else BinaryIo.readS32BE(b, o)

    private fun readFloat(b: ByteArray, o: Int, isLe: Boolean): Float =
        if (isLe) BinaryIo.readFloat32LE(b, o) else BinaryIo.readFloat32BE(b, o)

    override fun seekToMs(positionMs: Long) {
        val targetUs = (positionMs.coerceIn(0L, durationMs.coerceAtLeast(0L))) * 1000L
        extractor.seekTo(targetUs, MediaExtractor.SEEK_TO_CLOSEST_SYNC)
        runCatching { codec.flush() }
        isInputEof = false
        isOutputEof = false
        carryFloat = FloatArray(0)
        carryRaw = ByteArray(0)
        carryPos = 0
    }

    override fun close() {
        runCatching { codec.stop() }
        runCatching { codec.release() }
        runCatching { extractor.release() }
    }
}

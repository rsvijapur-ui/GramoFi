package com.auradac.player.audio.decoder

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import com.auradac.player.audio.decoder.BinaryIo.readAscii
import com.auradac.player.audio.decoder.BinaryIo.readExtended80BE
import com.auradac.player.audio.decoder.BinaryIo.readSynchsafeInt
import com.auradac.player.audio.decoder.BinaryIo.readU16BE
import com.auradac.player.audio.decoder.BinaryIo.readU16LE
import com.auradac.player.audio.decoder.BinaryIo.readU24BE
import com.auradac.player.audio.decoder.BinaryIo.readU32BE
import com.auradac.player.audio.decoder.BinaryIo.readU32LE
import com.auradac.player.audio.decoder.BinaryIo.readU64BE
import com.auradac.player.audio.decoder.BinaryIo.readU64LE
import com.auradac.player.audio.model.AudioFormatType
import com.auradac.player.audio.model.TrackMetadata
import java.io.File
import java.nio.charset.Charset
import kotlin.math.roundToInt

/**
 * Pure-Kotlin audiophile metadata, exact Hi-Res audio spec, ReplayGain, and cover art parser.
 * Handles FLAC (STREAMINFO, VORBIS_COMMENT, PICTURE), WAV (fmt + id3), AIFF (COMM + ID3),
 * DSD (DSF/DFF + ID3), MP4/M4A (ALAC detection + ilst tags + covr), and ID3v2.3/2.4.
 */
object MetadataParser {

    fun parse(context: Context, uriString: String, fileName: String, fileSize: Long): TrackMetadata {
        val ext = fileName.substringAfterLast('.', "").lowercase()
        var format = AudioFormatType.fromExtension(ext)
        var meta = TrackMetadata(format = format)

        runCatching {
            FileChannelSource.openUri(context, uriString).use { src ->
                meta = when (format) {
                    AudioFormatType.FLAC -> parseFlac(src, meta)
                    AudioFormatType.WAV -> parseWav(src, meta)
                    AudioFormatType.AIFF -> parseAiff(src, meta)
                    AudioFormatType.DSF -> parseDsf(src, meta)
                    AudioFormatType.DFF -> parseDff(src, meta)
                    AudioFormatType.MP3 -> parseId3v2AtOffset(src, 0L, meta)
                    AudioFormatType.AAC, AudioFormatType.ALAC -> parseMp4(src, meta)
                    else -> meta
                }
            }
        }

        // Fill any missing basic tags or duration via MediaMetadataRetriever (skip DSD which MMR ignores)
        if (!meta.format.isDsd && (meta.title.isNullOrBlank() || meta.durationMs <= 0L || meta.artworkBytes == null)) {
            val mmr = MediaMetadataRetriever()
            runCatching {
                val uri = Uri.parse(uriString)
                if (uri.scheme.isNullOrEmpty() || uri.scheme == "file") {
                    mmr.setDataSource(uri.path ?: uriString)
                } else {
                    mmr.setDataSource(context, uri)
                }
                val title = meta.title ?: mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
                val artist = meta.artist ?: mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
                val album = meta.album ?: mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM)
                val albumArtist = meta.albumArtist ?: mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUMARTIST)
                val genre = meta.genre ?: mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_GENRE)
                val year = if (meta.year > 0) meta.year else mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_YEAR)?.take(4)?.toIntOrNull() ?: 0
                val trackNum = if (meta.trackNumber > 0) meta.trackNumber else mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_CD_TRACK_NUMBER)?.substringBefore('/')?.toIntOrNull() ?: 0
                val durationMs = if (meta.durationMs > 0L) meta.durationMs else mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
                val bitrate = if (meta.bitrateKbps > 0) meta.bitrateKbps else (mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)?.toIntOrNull() ?: 0) / 1000
                val sampleRate = if (meta.sampleRateHz > 0) meta.sampleRateHz else mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_SAMPLERATE)?.toIntOrNull() ?: 0
                val bitDepth = if (meta.bitDepth > 0) meta.bitDepth else mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITS_PER_SAMPLE)?.toIntOrNull() ?: 0
                val art = meta.artworkBytes ?: mmr.embeddedPicture

                meta = meta.copy(
                    title = title?.takeIf { it.isNotBlank() },
                    artist = artist?.takeIf { it.isNotBlank() },
                    album = album?.takeIf { it.isNotBlank() },
                    albumArtist = albumArtist?.takeIf { it.isNotBlank() },
                    genre = genre?.takeIf { it.isNotBlank() },
                    year = year,
                    trackNumber = trackNum,
                    durationMs = durationMs,
                    bitrateKbps = bitrate,
                    sampleRateHz = sampleRate,
                    bitDepth = bitDepth,
                    artworkBytes = art
                )
            }
            runCatching { mmr.release() }
        }

        // Compute fallback average bitrate from file size & duration
        if (meta.bitrateKbps <= 0 && meta.durationMs > 0L && fileSize > 0L) {
            val kbps = ((fileSize * 8.0) / meta.durationMs).roundToInt()
            meta = meta.copy(bitrateKbps = kbps)
        }

        // Check folder cover art if still no embedded picture and it's a local file
        if (meta.artworkBytes == null) {
            val uri = Uri.parse(uriString)
            if (uri.scheme.isNullOrEmpty() || uri.scheme == "file") {
                val dir = File(uri.path ?: uriString).parentFile
                val coverFile = findFolderCover(dir)
                if (coverFile != null) {
                    runCatching {
                        if (coverFile.length() <= 6_000_000L) {
                            meta = meta.copy(artworkBytes = coverFile.readBytes())
                        }
                    }
                }
            }
        }

        val fallbackTitle = fileName.substringBeforeLast('.')
        return meta.copy(
            title = meta.title?.takeIf { it.isNotBlank() } ?: fallbackTitle,
            artist = meta.artist?.takeIf { it.isNotBlank() } ?: "Unknown Artist",
            album = meta.album?.takeIf { it.isNotBlank() } ?: "Unknown Album"
        )
    }

    private fun findFolderCover(dir: File?): File? {
        if (dir == null || !dir.isDirectory) return null
        val candidates = listOf(
            "cover.jpg", "cover.jpeg", "cover.png",
            "folder.jpg", "folder.jpeg", "folder.png",
            "front.jpg", "front.png", "album.jpg", "album.png"
        )
        for (name in candidates) {
            val f = File(dir, name)
            if (f.exists() && f.isFile) return f
        }
        return null
    }

    private fun parseFlac(src: RandomAccessSource, initial: TrackMetadata): TrackMetadata {
        var meta = initial.copy(format = AudioFormatType.FLAC)
        src.position = 0L
        val magic = src.readBytes(4) ?: return meta
        if (readAscii(magic, 0, 4) != "fLaC") return meta

        var isLast = false
        val hdr = ByteArray(4)
        while (!isLast && src.position + 4 <= src.length) {
            if (!src.readFully(hdr)) break
            isLast = (hdr[0].toInt() and 0x80) != 0
            val blockType = hdr[0].toInt() and 0x7F
            val blockLen = readU24BE(hdr, 1)
            val nextPos = src.position + blockLen

            when (blockType) {
                0 -> { // STREAMINFO
                    val b = src.readBytes(blockLen.coerceAtMost(34))
                    if (b != null && b.size >= 18) {
                        val sr = ((b[10].toInt() and 0xFF) shl 12) or
                            ((b[11].toInt() and 0xFF) shl 4) or
                            ((b[12].toInt() and 0xF0) ushr 4)
                        val ch = ((b[12].toInt() and 0x0E) ushr 1) + 1
                        val bps = (((b[12].toInt() and 0x01) shl 4) or ((b[13].toInt() and 0xF0) ushr 4)) + 1
                        val totalSamples = ((b[13].toLong() and 0x0FL) shl 32) or readU32BE(b, 14)
                        val durMs = if (sr > 0) (totalSamples * 1000L) / sr else 0L
                        meta = meta.copy(
                            sampleRateHz = sr,
                            channels = ch,
                            bitDepth = bps,
                            durationMs = durMs
                        )
                    }
                }
                4 -> { // VORBIS_COMMENT
                    if (blockLen <= 2_000_000) {
                        val b = src.readBytes(blockLen)
                        if (b != null) meta = parseVorbisComment(b, meta)
                    }
                }
                6 -> { // PICTURE
                    if (blockLen <= 6_000_000 && meta.artworkBytes == null) {
                        val b = src.readBytes(blockLen)
                        if (b != null && b.size > 32) {
                            var o = 4 // picture type
                            val mimeLen = readU32BE(b, o).toInt(); o += 4
                            if (o + mimeLen + 4 <= b.size) {
                                val mime = String(b, o, mimeLen, Charsets.ISO_8859_1); o += mimeLen
                                val descLen = readU32BE(b, o).toInt(); o += 4 + descLen
                                if (o + 20 <= b.size) {
                                    o += 16 // width, height, depth, colors
                                    val dataLen = readU32BE(b, o).toInt(); o += 4
                                    if (dataLen > 0 && o + dataLen <= b.size) {
                                        meta = meta.copy(
                                            artworkBytes = b.copyOfRange(o, o + dataLen),
                                            artworkMimeType = mime
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
            src.position = nextPos.coerceAtMost(src.length)
        }
        return meta
    }

    private fun parseVorbisComment(b: ByteArray, initial: TrackMetadata): TrackMetadata {
        var meta = initial
        var o = 0
        if (o + 4 > b.size) return meta
        val vendorLen = readU32LE(b, o).toInt(); o += 4 + vendorLen
        if (o + 4 > b.size) return meta
        val count = readU32LE(b, o).toInt(); o += 4
        for (i in 0 until count.coerceAtMost(256)) {
            if (o + 4 > b.size) break
            val len = readU32LE(b, o).toInt(); o += 4
            if (len < 0 || o + len > b.size) break
            val comment = String(b, o, len, Charsets.UTF_8); o += len
            val eq = comment.indexOf('=')
            if (eq <= 0) continue
            val key = comment.substring(0, eq).uppercase()
            val value = comment.substring(eq + 1).trim()
            meta = applyGenericTag(meta, key, value)
        }
        return meta
    }

    private fun applyGenericTag(meta: TrackMetadata, key: String, value: String): TrackMetadata = when (key) {
        "TITLE" -> meta.copy(title = value)
        "ARTIST" -> meta.copy(artist = value)
        "ALBUM" -> meta.copy(album = value)
        "ALBUMARTIST", "ALBUM ARTIST" -> meta.copy(albumArtist = value)
        "TRACKNUMBER", "TRACK" -> meta.copy(trackNumber = value.substringBefore('/').toIntOrNull() ?: meta.trackNumber)
        "DISCNUMBER", "DISC" -> meta.copy(discNumber = value.substringBefore('/').toIntOrNull() ?: meta.discNumber)
        "DATE", "YEAR" -> meta.copy(year = value.take(4).toIntOrNull() ?: meta.year)
        "GENRE" -> meta.copy(genre = value)
        "COMPOSER" -> meta.copy(composer = value)
        "REPLAYGAIN_TRACK_GAIN" -> meta.copy(replayGainTrackDb = parseDb(value))
        "REPLAYGAIN_ALBUM_GAIN" -> meta.copy(replayGainAlbumDb = parseDb(value))
        "REPLAYGAIN_TRACK_PEAK" -> meta.copy(replayGainTrackPeak = value.toFloatOrNull())
        "REPLAYGAIN_ALBUM_PEAK" -> meta.copy(replayGainAlbumPeak = value.toFloatOrNull())
        else -> meta
    }

    private fun parseDb(raw: String): Float? =
        raw.replace("dB", "", ignoreCase = true).trim().toFloatOrNull()

    private fun parseWav(src: RandomAccessSource, initial: TrackMetadata): TrackMetadata {
        var meta = initial.copy(format = AudioFormatType.WAV)
        src.position = 0L
        val hdr = src.readBytes(12) ?: return meta
        val id = readAscii(hdr, 0, 4)
        if ((id != "RIFF" && id != "RF64") || readAscii(hdr, 8, 4) != "WAVE") return meta

        var blockAlign = 4
        var dataSize = 0L
        val chunkHdr = ByteArray(8)
        while (src.position + 8 <= src.length) {
            if (!src.readFully(chunkHdr)) break
            val cid = readAscii(chunkHdr, 0, 4)
            val csize = readU32LE(chunkHdr, 4)
            val cstart = src.position
            when (cid) {
                "fmt " -> {
                    val b = src.readBytes(csize.toInt().coerceAtMost(64))
                    if (b != null && b.size >= 16) {
                        val ch = readU16LE(b, 2)
                        val sr = readU32LE(b, 4).toInt()
                        blockAlign = readU16LE(b, 12).coerceAtLeast(1)
                        val bps = readU16LE(b, 14)
                        meta = meta.copy(channels = ch, sampleRateHz = sr, bitDepth = bps)
                    }
                }
                "data" -> dataSize = csize
                "id3 ", "ID3 " -> meta = parseId3v2AtOffset(src, cstart, meta)
            }
            src.position = (cstart + csize + (csize and 1L)).coerceAtMost(src.length)
        }
        if (meta.sampleRateHz > 0 && blockAlign > 0 && dataSize > 0L) {
            val frames = dataSize / blockAlign
            meta = meta.copy(durationMs = (frames * 1000L) / meta.sampleRateHz)
        }
        return meta
    }

    private fun parseAiff(src: RandomAccessSource, initial: TrackMetadata): TrackMetadata {
        var meta = initial.copy(format = AudioFormatType.AIFF)
        src.position = 0L
        val hdr = src.readBytes(12) ?: return meta
        if (readAscii(hdr, 0, 4) != "FORM") return meta
        val chunkHdr = ByteArray(8)
        while (src.position + 8 <= src.length) {
            if (!src.readFully(chunkHdr)) break
            val cid = readAscii(chunkHdr, 0, 4)
            val csize = readU32BE(chunkHdr, 4)
            val cstart = src.position
            when (cid) {
                "COMM" -> {
                    val b = src.readBytes(csize.toInt().coerceAtMost(40))
                    if (b != null && b.size >= 18) {
                        val ch = readU16BE(b, 0)
                        val frames = readU32BE(b, 2)
                        val bps = readU16BE(b, 6)
                        val sr = readExtended80BE(b, 8).roundToInt()
                        val durMs = if (sr > 0) (frames * 1000L) / sr else 0L
                        meta = meta.copy(channels = ch, sampleRateHz = sr, bitDepth = bps, durationMs = durMs)
                    }
                }
                "ID3 ", "id3 " -> meta = parseId3v2AtOffset(src, cstart, meta)
            }
            src.position = (cstart + csize + (csize and 1L)).coerceAtMost(src.length)
        }
        return meta
    }

    private fun parseDsf(src: RandomAccessSource, initial: TrackMetadata): TrackMetadata {
        var meta = initial.copy(format = AudioFormatType.DSF, bitDepth = 1)
        src.position = 0L
        val dsd = src.readBytes(28) ?: return meta
        if (readAscii(dsd, 0, 4) != "DSD ") return meta
        val metadataOffset = readU64LE(dsd, 20)
        val fmt = src.readBytes(52) ?: return meta
        if (readAscii(fmt, 0, 4) != "fmt ") return meta
        val ch = readU32LE(fmt, 24).toInt().coerceIn(1, 6)
        val dsdRate = readU32LE(fmt, 28).toInt()
        val samples = readU64LE(fmt, 36)
        val durMs = if (dsdRate > 0) (samples * 1000L) / dsdRate else 0L
        meta = meta.copy(
            channels = ch,
            sampleRateHz = dsdRate,
            dsdRateHz = dsdRate,
            bitDepth = 1,
            durationMs = durMs,
            bitrateKbps = (dsdRate * ch) / 1000
        )
        if (metadataOffset > 0L && metadataOffset < src.length) {
            meta = parseId3v2AtOffset(src, metadataOffset, meta)
        }
        return meta
    }

    private fun parseDff(src: RandomAccessSource, initial: TrackMetadata): TrackMetadata {
        var meta = initial.copy(format = AudioFormatType.DFF, bitDepth = 1)
        src.position = 0L
        val frm8 = src.readBytes(16) ?: return meta
        if (readAscii(frm8, 0, 4) != "FRM8") return meta
        val totalEnd = (12L + readU64BE(frm8, 4)).coerceAtMost(src.length)
        var pos = 16L
        var ch = 2
        var dsdRate = 2_822_400
        var dataSize = 0L
        while (pos + 12L <= totalEnd) {
            src.position = pos
            val hdr = src.readBytes(12) ?: break
            val id = readAscii(hdr, 0, 4)
            val size = readU64BE(hdr, 4)
            val bodyStart = pos + 12L
            when (id) {
                "PROP" -> {
                    var p = bodyStart + 4L
                    val pend = (bodyStart + size).coerceAtMost(totalEnd)
                    while (p + 12L <= pend) {
                        src.position = p
                        val sh = src.readBytes(12) ?: break
                        val sid = readAscii(sh, 0, 4)
                        val ssz = readU64BE(sh, 4)
                        when (sid) {
                            "FS  " -> src.readBytes(4)?.let { dsdRate = readU32BE(it, 0).toInt() }
                            "CHNL" -> src.readBytes(2)?.let { ch = readU16BE(it, 0).coerceIn(1, 6) }
                        }
                        p += 12L + ssz + (ssz and 1L)
                    }
                }
                "DSD " -> dataSize = size
                "ID3 " -> meta = parseId3v2AtOffset(src, bodyStart, meta)
            }
            pos = bodyStart + size + (size and 1L)
        }
        val samples = if (ch > 0) (dataSize * 8L) / ch else 0L
        val durMs = if (dsdRate > 0) (samples * 1000L) / dsdRate else 0L
        return meta.copy(
            channels = ch,
            sampleRateHz = dsdRate,
            dsdRateHz = dsdRate,
            bitDepth = 1,
            durationMs = durMs,
            bitrateKbps = (dsdRate * ch) / 1000
        )
    }

    private fun parseMp4(src: RandomAccessSource, initial: TrackMetadata): TrackMetadata {
        var meta = initial
        src.position = 0L
        scanMp4Atoms(src, 0L, src.length, 0) { type, payloadStart, payloadSize ->
            when (type) {
                "alac" -> {
                    meta = meta.copy(format = AudioFormatType.ALAC)
                    // alac magic cookie is at offset 24 inside sample entry + 8 byte box header + 4 version/flags
                    if (payloadSize >= 36) {
                        src.position = payloadStart + 24L
                        val sub = src.readBytes(12)
                        if (sub != null && sub.size >= 12) {
                            // Try scanning forward inside alac entry for 'alac' box
                            src.position = payloadStart
                            val raw = src.readBytes(payloadSize.toInt().coerceAtMost(256))
                            if (raw != null) {
                                for (i in 0 until raw.size - 28) {
                                    if (raw[i] == 'a'.code.toByte() && raw[i + 1] == 'l'.code.toByte() &&
                                        raw[i + 2] == 'a'.code.toByte() && raw[i + 3] == 'c'.code.toByte()
                                    ) {
                                        val bitDepth = raw[i + 13].toInt() and 0xFF
                                        val sr = readU32BE(raw, i + 28).toInt()
                                        if (bitDepth in listOf(16, 20, 24, 32) && sr in 8000..768000) {
                                            meta = meta.copy(bitDepth = bitDepth, sampleRateHz = sr)
                                            break
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                "covr" -> {
                    if (meta.artworkBytes == null && payloadSize in 24..6_000_000) {
                        src.position = payloadStart + 16L
                        val dataSize = (payloadSize - 16L).toInt()
                        if (dataSize > 0) {
                            meta = meta.copy(artworkBytes = src.readBytes(dataSize))
                        }
                    }
                }
            }
            meta
        }
        return meta
    }

    private fun scanMp4Atoms(
        src: RandomAccessSource,
        start: Long,
        end: Long,
        depth: Int,
        onAtom: (String, Long, Long) -> Unit
    ) {
        if (depth > 8) return
        val containers = setOf("moov", "trak", "mdia", "minf", "stbl", "udta", "ilst", "stsd", "meta")
        var pos = start
        val hdr = ByteArray(8)
        while (pos + 8L <= end) {
            src.position = pos
            if (!src.readFully(hdr)) break
            var size = readU32BE(hdr, 0)
            val type = readAscii(hdr, 4, 4)
            var headerSize = 8L
            if (size == 1L && pos + 16L <= end) {
                val ext = src.readBytes(8) ?: break
                size = readU64BE(ext, 0)
                headerSize = 16L
            } else if (size == 0L) {
                size = end - pos
            }
            if (size < headerSize) break
            val atomEnd = (pos + size).coerceAtMost(end)
            val payloadStart = pos + headerSize
            onAtom(type, payloadStart, atomEnd - payloadStart)
            if (type in containers) {
                val childStart = when (type) {
                    "meta" -> payloadStart + 4L
                    "stsd" -> payloadStart + 8L
                    else -> payloadStart
                }
                scanMp4Atoms(src, childStart, atomEnd, depth + 1, onAtom)
            }
            pos = atomEnd
        }
    }

    private fun parseId3v2AtOffset(src: RandomAccessSource, offset: Long, initial: TrackMetadata): TrackMetadata {
        var meta = initial
        if (offset + 10L > src.length) return meta
        src.position = offset
        val hdr = src.readBytes(10) ?: return meta
        if (readAscii(hdr, 0, 3) != "ID3") return meta
        val version = hdr[3].toInt() and 0xFF
        val tagSize = readSynchsafeInt(hdr, 6)
        val endPos = (offset + 10L + tagSize).coerceAtMost(src.length)
        var pos = offset + 10L

        val frameHdr = ByteArray(10)
        while (pos + 10L <= endPos) {
            src.position = pos
            if (!src.readFully(frameHdr)) break
            val frameId = readAscii(frameHdr, 0, 4)
            if (frameId[0] == '\u0000') break
            val frameSize = if (version >= 4) readSynchsafeInt(frameHdr, 4) else readU32BE(frameHdr, 4).toInt()
            if (frameSize <= 0 || frameSize > 8_000_000 || pos + 10L + frameSize > endPos) break
            val data = src.readBytes(frameSize) ?: break
            pos += 10L + frameSize

            when (frameId) {
                "TIT2" -> meta = meta.copy(title = decodeId3Text(data))
                "TPE1" -> meta = meta.copy(artist = decodeId3Text(data))
                "TALB" -> meta = meta.copy(album = decodeId3Text(data))
                "TPE2" -> meta = meta.copy(albumArtist = decodeId3Text(data))
                "TRCK" -> meta = meta.copy(trackNumber = decodeId3Text(data).substringBefore('/').toIntOrNull() ?: meta.trackNumber)
                "TPOS" -> meta = meta.copy(discNumber = decodeId3Text(data).substringBefore('/').toIntOrNull() ?: meta.discNumber)
                "TDRC", "TYER" -> meta = meta.copy(year = decodeId3Text(data).take(4).toIntOrNull() ?: meta.year)
                "TCON" -> meta = meta.copy(genre = decodeId3Text(data))
                "TCOM" -> meta = meta.copy(composer = decodeId3Text(data))
                "TXXX" -> {
                    val parts = decodeId3Txxx(data)
                    if (parts != null) meta = applyGenericTag(meta, parts.first.uppercase(), parts.second)
                }
                "APIC" -> if (meta.artworkBytes == null) {
                    parseApic(data)?.let { (bytes, mime) ->
                        meta = meta.copy(artworkBytes = bytes, artworkMimeType = mime)
                    }
                }
            }
        }
        return meta
    }

    private fun decodeId3Text(data: ByteArray): String {
        if (data.isEmpty()) return ""
        val enc = data[0].toInt() and 0xFF
        val charset: Charset = when (enc) {
            1 -> Charsets.UTF_16
            2 -> Charsets.UTF_16BE
            3 -> Charsets.UTF_8
            else -> Charsets.ISO_8859_1
        }
        return String(data, 1, data.size - 1, charset).trim('\u0000', ' ')
    }

    private fun decodeId3Txxx(data: ByteArray): Pair<String, String>? {
        if (data.size < 3) return null
        val enc = data[0].toInt() and 0xFF
        val isWide = enc == 1 || enc == 2
        val charset: Charset = when (enc) {
            1 -> Charsets.UTF_16
            2 -> Charsets.UTF_16BE
            3 -> Charsets.UTF_8
            else -> Charsets.ISO_8859_1
        }
        var sep = 1
        if (isWide) {
            while (sep + 1 < data.size && !(data[sep] == 0.toByte() && data[sep + 1] == 0.toByte())) sep += 2
            if (sep + 2 >= data.size) return null
            val k = String(data, 1, sep - 1, charset).trim('\u0000')
            val v = String(data, sep + 2, data.size - sep - 2, charset).trim('\u0000')
            return k to v
        } else {
            while (sep < data.size && data[sep] != 0.toByte()) sep++
            if (sep + 1 >= data.size) return null
            val k = String(data, 1, sep - 1, charset).trim('\u0000')
            val v = String(data, sep + 1, data.size - sep - 1, charset).trim('\u0000')
            return k to v
        }
    }

    private fun parseApic(data: ByteArray): Pair<ByteArray, String>? {
        if (data.size < 8) return null
        val enc = data[0].toInt() and 0xFF
        var o = 1
        while (o < data.size && data[o] != 0.toByte()) o++
        val mime = String(data, 1, (o - 1).coerceAtLeast(0), Charsets.ISO_8859_1)
        o += 2 // null terminator + picture type byte
        if (enc == 1 || enc == 2) {
            while (o + 1 < data.size && !(data[o] == 0.toByte() && data[o + 1] == 0.toByte())) o += 2
            o += 2
        } else {
            while (o < data.size && data[o] != 0.toByte()) o++
            o += 1
        }
        if (o >= data.size) return null
        return data.copyOfRange(o, data.size) to mime
    }
}

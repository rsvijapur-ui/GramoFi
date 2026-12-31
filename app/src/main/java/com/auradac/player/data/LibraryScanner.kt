package com.auradac.player.data

import android.content.ContentUris
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.documentfile.provider.DocumentFile
import com.auradac.player.audio.decoder.MetadataParser
import com.auradac.player.audio.model.AudioFormatType
import com.auradac.player.data.db.AuraDatabase
import com.auradac.player.data.db.TrackEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest

data class ScanProgress(
    val isScanning: Boolean = false,
    val scannedCount: Int = 0,
    val currentFile: String = ""
)

object MusicFilter {
    private val EXCLUDED_FOLDER_TOKENS = listOf(
        "callrecording", "call_recording", "call-recording", "call recording",
        "callrecordings", "call_recordings", "call recordings",
        "callrec", "call_rec", "call-rec", "call rec",
        "voicerecorder", "voice_recorder", "voice-recorder", "voice recorder",
        "soundrecorder", "sound_recorder", "sound-recorder", "sound recorder",
        "audiorecorder", "audio_recorder", "audio recorder",
        "voicenotes", "voice notes", "whatsapp voice", "whatsapp audio",
        "telegram voice", "dictaphone", "recordings", "recorded calls",
        "recorded_calls", "cube acr", "cubeacr", "acr", "miui/sound_recorder",
        "ringtones", "notifications", "alarms", "system/media/audio",
        "ui sounds", "call log", "podcasts", "audiobooks", ".trash", "recyclebin"
    )

    private val EXCLUDED_FILE_TOKENS = listOf(
        "call_rec", "callrec", "call-rec", "call recording", "call_recording",
        "voice_note", "voicenote", "ptt-", "aud-", "recording_", "recording ",
        "record_", "sound_record", "whatsapp", "msgstore", "ringtone",
        "notification", "alarm", "call_", "voice_"
    )

    // Matches filenames containing typical phone-call recording timestamps/numbers like "Call_+919876543210_..." or "9876543210_20261227"
    private val CALL_PHONE_REGEX = Regex(
        """(\+?\d{10,14}.*(20\d{2}|rec|call))|((20\d{2}[-_]?\d{2}[-_]?\d{2}).*\d{10})|(^call[\s_-]*\d+)""",
        RegexOption.IGNORE_CASE
    )

    // Matches standard voice recorder filename patterns like "REC001.wav", "VN20261227", "Voice 001.m4a"
    private val RECORDER_NAME_REGEX = Regex(
        """^(rec|vn|voice|memo|audio|call)[\s_-]*\d{3,}.*$""",
        RegexOption.IGNORE_CASE
    )

    /**
     * Returns true ONLY if the path and filename look like a real music track
     * (excludes call recordings, voice notes, WhatsApp audio, ringtones, alarms, notifications).
     */
    fun isLikelyMusic(filePath: String, folderName: String, fileName: String, isInternalSample: Boolean = false): Boolean {
        if (isInternalSample) return true
        val normPath = "${filePath.lowercase()}/${folderName.lowercase()}".replace('\\', '/')
        val normName = fileName.lowercase()
        val baseName = normName.substringBeforeLast('.')

        // Check folder tokens against normalized path segments and full path
        if (EXCLUDED_FOLDER_TOKENS.any { token ->
                normPath.contains("/$token") ||
                    normPath.contains("${token}/") ||
                    folderName.lowercase() == token ||
                    folderName.lowercase().contains(token)
            }
        ) {
            return false
        }

        // Check filename exclusion patterns
        if (EXCLUDED_FILE_TOKENS.any { normName.contains(it) }) {
            return false
        }
        if (CALL_PHONE_REGEX.containsMatchIn(baseName)) {
            return false
        }
        if (RECORDER_NAME_REGEX.containsMatchIn(baseName)) {
            return false
        }
        return true
    }

    /**
     * Filters out very short sound effects / voice clips (under 15 seconds) while keeping internal Hi-Res test samples.
     */
    fun isValidDuration(durationMs: Long, isInternalSample: Boolean = false): Boolean {
        if (isInternalSample) return true
        // Keep unknown duration (0) so DSD/custom containers aren't dropped before parsing
        return durationMs == 0L || durationMs >= 15_000L
    }
}

class LibraryScanner(
    private val context: Context,
    private val db: AuraDatabase
) {
    companion object {
        private val SUPPORTED_EXTENSIONS = setOf(
            "flac", "wav", "wave", "rf64", "alac", "aif", "aiff", "aifc",
            "dsf", "dff", "mp3", "m4a", "aac", "ogg", "oga", "opus"
        )
    }

    private val artworkCacheDir: File by lazy {
        File(context.cacheDir, "artwork").apply { mkdirs() }
    }

    private data class DiscoveredFile(
        val uri: String,
        val filePath: String,
        val folderPath: String,
        val folderName: String,
        val fileName: String,
        val sizeBytes: Long,
        val dateAddedMs: Long,
        val isInternalSample: Boolean = false
    )

    suspend fun scanAll(onProgress: (ScanProgress) -> Unit): Int = withContext(Dispatchers.IO) {
        onProgress(ScanProgress(isScanning = true, scannedCount = 0, currentFile = "Scanning music (excluding call recordings)…"))
        val discovered = LinkedHashMap<String, DiscoveredFile>()

        // 1) App internal Hi-Res reference samples
        val samplesDir = File(context.filesDir, "HiResSamples")
        if (samplesDir.exists()) {
            collectLocalDirectory(samplesDir, discovered, isInternalSample = true)
        }

        // 2) MediaStore audio (STRICTLY music only — excludes call recordings, ringtones, alarms, notifications, podcasts)
        runCatching { collectMediaStoreMusicOnly(discovered) }

        // 3) User-added SAF folders (still skips call recording / voice memo subfolders & files!)
        val savedFolders = db.savedFolderDao().getAll()
        for (folder in savedFolders) {
            runCatching {
                val treeUri = Uri.parse(folder.treeUri)
                val doc = DocumentFile.fromTreeUri(context, treeUri)
                if (doc != null && doc.exists() && doc.isDirectory) {
                    collectDocumentTree(doc, folder.displayName, discovered)
                }
            }
        }

        val trackDao = db.trackDao()
        val validUris = mutableListOf<String>()
        val seenFingerprints = HashSet<String>()
        var count = 0

        for (file in discovered.values) {
            count++
            if (count % 3 == 1 || count == discovered.size) {
                onProgress(ScanProgress(isScanning = true, scannedCount = count, currentFile = file.fileName))
            }
            val normPath = file.filePath.trim().lowercase().replace('\\', '/')
            val pathKey = if (normPath.startsWith("/")) "p:$normPath" else ""
            val nameSizeKey = if (file.sizeBytes > 0L) "ns:${file.fileName.trim().lowercase()}|${file.sizeBytes}" else ""
            if ((pathKey.isNotEmpty() && pathKey in seenFingerprints) ||
                (nameSizeKey.isNotEmpty() && nameSizeKey in seenFingerprints)
            ) {
                continue
            }
            runCatching {
                val meta = MetadataParser.parse(context, file.uri, file.fileName, file.sizeBytes)
                if (!MusicFilter.isValidDuration(meta.durationMs, file.isInternalSample)) {
                    return@runCatching
                }
                if (pathKey.isNotEmpty()) seenFingerprints.add(pathKey)
                if (nameSizeKey.isNotEmpty()) seenFingerprints.add(nameSizeKey)
                validUris.add(file.uri)
                val artPath = meta.artworkBytes?.let { bytes ->
                    cacheArtwork(file.uri, bytes)
                }
                val fmt = if (meta.format != AudioFormatType.UNKNOWN) {
                    meta.format
                } else {
                    AudioFormatType.fromExtension(file.fileName.substringAfterLast('.', ""))
                }
                val existing = trackDao.getByUri(file.uri)
                if (existing == null) {
                    trackDao.insertIgnore(
                        TrackEntity(
                            uri = file.uri,
                            filePath = file.filePath,
                            folderPath = file.folderPath,
                            folderName = file.folderName,
                            fileName = file.fileName,
                            title = meta.title ?: file.fileName.substringBeforeLast('.'),
                            artist = meta.artist ?: "Unknown Artist",
                            album = meta.album ?: "Unknown Album",
                            albumArtist = meta.albumArtist ?: meta.artist ?: "Unknown Artist",
                            genre = meta.genre ?: "",
                            composer = meta.composer ?: "",
                            year = meta.year,
                            trackNumber = meta.trackNumber,
                            discNumber = meta.discNumber,
                            format = fmt.name,
                            sampleRateHz = meta.sampleRateHz,
                            bitDepth = meta.bitDepth,
                            channels = meta.channels,
                            bitrateKbps = meta.bitrateKbps,
                            durationMs = meta.durationMs,
                            fileSizeBytes = file.sizeBytes,
                            dsdRateHz = meta.dsdRateHz,
                            isHiRes = meta.isHiRes,
                            replayGainTrackDb = meta.replayGainTrackDb,
                            replayGainAlbumDb = meta.replayGainAlbumDb,
                            artworkPath = artPath,
                            dateAddedMs = file.dateAddedMs
                        )
                    )
                } else {
                    trackDao.updateMetadataByUri(
                        uri = file.uri,
                        title = meta.title ?: existing.title,
                        artist = meta.artist ?: existing.artist,
                        album = meta.album ?: existing.album,
                        albumArtist = meta.albumArtist ?: existing.albumArtist,
                        genre = meta.genre ?: existing.genre,
                        composer = meta.composer ?: existing.composer,
                        year = if (meta.year > 0) meta.year else existing.year,
                        trackNumber = if (meta.trackNumber > 0) meta.trackNumber else existing.trackNumber,
                        discNumber = if (meta.discNumber > 0) meta.discNumber else existing.discNumber,
                        format = fmt.name,
                        sampleRateHz = meta.sampleRateHz,
                        bitDepth = meta.bitDepth,
                        channels = meta.channels,
                        bitrateKbps = meta.bitrateKbps,
                        durationMs = meta.durationMs,
                        fileSizeBytes = file.sizeBytes,
                        dsdRateHz = meta.dsdRateHz,
                        isHiRes = meta.isHiRes,
                        rgTrack = meta.replayGainTrackDb,
                        rgAlbum = meta.replayGainAlbumDb,
                        artworkPath = artPath ?: existing.artworkPath,
                        dateAddedMs = if (file.dateAddedMs > 0L) file.dateAddedMs else existing.dateAddedMs
                    )
                }
            }
        }

        // Purge any old call recordings / non-music entries no longer in validUris
        if (validUris.isNotEmpty()) {
            trackDao.deleteNotIn(validUris)
        } else if (discovered.isEmpty()) {
            trackDao.deleteNotIn(listOf("__NONE__"))
        }
        onProgress(ScanProgress(isScanning = false, scannedCount = validUris.size, currentFile = ""))
        validUris.size
    }

    private fun collectLocalDirectory(
        dir: File,
        out: MutableMap<String, DiscoveredFile>,
        isInternalSample: Boolean
    ) {
        dir.listFiles()?.forEach { f ->
            if (f.isDirectory) {
                collectLocalDirectory(f, out, isInternalSample)
            } else {
                val ext = f.extension.lowercase()
                if (ext in SUPPORTED_EXTENSIONS && f.length() > 128L) {
                    val folderName = f.parentFile?.name ?: dir.name
                    if (!MusicFilter.isLikelyMusic(f.absolutePath, folderName, f.name, isInternalSample)) {
                        return@forEach
                    }
                    val uri = Uri.fromFile(f).toString()
                    out[uri] = DiscoveredFile(
                        uri = uri,
                        filePath = f.absolutePath,
                        folderPath = f.parent ?: dir.absolutePath,
                        folderName = folderName,
                        fileName = f.name,
                        sizeBytes = f.length(),
                        dateAddedMs = f.lastModified().takeIf { it > 0L } ?: System.currentTimeMillis(),
                        isInternalSample = isInternalSample
                    )
                }
            }
        }
    }

    private fun collectMediaStoreMusicOnly(out: MutableMap<String, DiscoveredFile>) {
        val projectionList = mutableListOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.DISPLAY_NAME,
            MediaStore.Audio.Media.DATA,
            MediaStore.Audio.Media.SIZE,
            MediaStore.Audio.Media.BUCKET_DISPLAY_NAME,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.DATE_ADDED,
            MediaStore.Audio.Media.DATE_MODIFIED,
            MediaStore.Audio.Media.IS_MUSIC,
            MediaStore.Audio.Media.IS_RINGTONE,
            MediaStore.Audio.Media.IS_NOTIFICATION,
            MediaStore.Audio.Media.IS_ALARM,
            MediaStore.Audio.Media.IS_PODCAST
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            projectionList.add(MediaStore.Audio.Media.RELATIVE_PATH)
        }
        val selection = buildString {
            append("${MediaStore.Audio.Media.IS_MUSIC} != 0")
            append(" AND ${MediaStore.Audio.Media.IS_RINGTONE} = 0")
            append(" AND ${MediaStore.Audio.Media.IS_NOTIFICATION} = 0")
            append(" AND ${MediaStore.Audio.Media.IS_ALARM} = 0")
            append(" AND ${MediaStore.Audio.Media.IS_PODCAST} = 0")
            append(" AND ${MediaStore.Audio.Media.DURATION} >= 15000")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                append(" AND ${MediaStore.Audio.Media.IS_RECORDING} = 0")
            }
        }

        val cursor = try {
            context.contentResolver.query(
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                projectionList.toTypedArray(),
                selection,
                null,
                "${MediaStore.Audio.Media.DATE_ADDED} DESC"
            )
        } catch (_: IllegalArgumentException) {
            // Some customized Android 12/13 OEM ROMs throw on IS_RECORDING column
            val fallbackSelection = buildString {
                append("${MediaStore.Audio.Media.IS_MUSIC} != 0")
                append(" AND ${MediaStore.Audio.Media.IS_RINGTONE} = 0")
                append(" AND ${MediaStore.Audio.Media.IS_NOTIFICATION} = 0")
                append(" AND ${MediaStore.Audio.Media.IS_ALARM} = 0")
                append(" AND ${MediaStore.Audio.Media.IS_PODCAST} = 0")
                append(" AND ${MediaStore.Audio.Media.DURATION} >= 15000")
            }
            context.contentResolver.query(
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                projectionList.toTypedArray(),
                fallbackSelection,
                null,
                "${MediaStore.Audio.Media.DATE_ADDED} DESC"
            )
        } ?: return

        cursor.use { c ->
            val idCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
            val nameCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DISPLAY_NAME)
            val dataCol = c.getColumnIndex(MediaStore.Audio.Media.DATA)
            val relCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                c.getColumnIndex(MediaStore.Audio.Media.RELATIVE_PATH)
            } else -1
            val sizeCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.SIZE)
            val bucketCol = c.getColumnIndex(MediaStore.Audio.Media.BUCKET_DISPLAY_NAME)
            val addedCol = c.getColumnIndex(MediaStore.Audio.Media.DATE_ADDED)
            val modCol = c.getColumnIndex(MediaStore.Audio.Media.DATE_MODIFIED)

            while (c.moveToNext()) {
                val name = c.getString(nameCol) ?: continue
                val ext = name.substringAfterLast('.', "").lowercase()
                if (ext !in SUPPORTED_EXTENSIONS) continue
                val size = c.getLong(sizeCol)
                if (size < 128L) continue
                val dataPath = if (dataCol >= 0) c.getString(dataCol) ?: "" else ""
                val relPath = if (relCol >= 0) c.getString(relCol) ?: "" else ""
                val combinedPath = dataPath.ifBlank { relPath }
                val folderPath = combinedPath.substringBeforeLast('/', "Music")
                val folderName = (if (bucketCol >= 0) c.getString(bucketCol) else null)
                    ?.takeIf { it.isNotBlank() }
                    ?: folderPath.substringAfterLast('/', "Music")

                if (!MusicFilter.isLikelyMusic(combinedPath, folderName, name)) {
                    continue
                }

                val addedSec = if (addedCol >= 0) c.getLong(addedCol) else 0L
                val modSec = if (modCol >= 0) c.getLong(modCol) else 0L
                val bestTimestampMs = maxOf(addedSec, modSec) * 1000L

                val id = c.getLong(idCol)
                val uri = ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id).toString()
                out[uri] = DiscoveredFile(
                    uri = uri,
                    filePath = combinedPath.ifBlank { uri },
                    folderPath = folderPath,
                    folderName = folderName,
                    fileName = name,
                    sizeBytes = size,
                    dateAddedMs = bestTimestampMs.takeIf { it > 0L } ?: System.currentTimeMillis()
                )
            }
        }
    }

    private fun collectDocumentTree(dir: DocumentFile, pathLabel: String, out: MutableMap<String, DiscoveredFile>) {
        val dirName = pathLabel.substringAfterLast('/')
        if (!MusicFilter.isLikelyMusic(pathLabel, dirName, "track.flac")) {
            return
        }
        dir.listFiles().forEach { doc ->
            val name = doc.name ?: return@forEach
            if (doc.isDirectory) {
                collectDocumentTree(doc, "$pathLabel/$name", out)
            } else {
                val ext = name.substringAfterLast('.', "").lowercase()
                if (ext in SUPPORTED_EXTENSIONS && doc.length() > 128L) {
                    if (!MusicFilter.isLikelyMusic("$pathLabel/$name", dirName, name)) {
                        return@forEach
                    }
                    val uri = doc.uri.toString()
                    out[uri] = DiscoveredFile(
                        uri = uri,
                        filePath = "$pathLabel/$name",
                        folderPath = pathLabel,
                        folderName = dirName,
                        fileName = name,
                        sizeBytes = doc.length(),
                        dateAddedMs = doc.lastModified().takeIf { it > 0L } ?: System.currentTimeMillis()
                    )
                }
            }
        }
    }

    private fun cacheArtwork(uri: String, bytes: ByteArray): String? {
        return runCatching {
            val hash = MessageDigest.getInstance("SHA-1")
                .digest(uri.toByteArray())
                .joinToString("") { "%02x".format(it) }
                .take(16)
            val file = File(artworkCacheDir, "$hash.jpg")
            if (file.exists() && file.length() > 0L) return file.absolutePath

            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
            var sample = 1
            val maxDim = 512
            while (opts.outWidth / sample > maxDim || opts.outHeight / sample > maxDim) {
                sample *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
            val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOpts) ?: return null
            FileOutputStream(file).use { fos ->
                bmp.compress(Bitmap.CompressFormat.JPEG, 88, fos)
            }
            bmp.recycle()
            file.absolutePath
        }.getOrNull()
    }
}

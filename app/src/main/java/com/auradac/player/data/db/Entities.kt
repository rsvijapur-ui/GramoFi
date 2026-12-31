package com.auradac.player.data.db

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.auradac.player.audio.PlayableTrack
import com.auradac.player.audio.model.AudioFormatType

@Entity(
    tableName = "tracks",
    indices = [Index(value = ["uri"], unique = true)]
)
data class TrackEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val uri: String,
    val filePath: String,
    val folderPath: String,
    val folderName: String,
    val fileName: String,
    val title: String,
    val artist: String,
    val album: String,
    val albumArtist: String,
    val genre: String,
    val composer: String,
    val year: Int,
    val trackNumber: Int,
    val discNumber: Int,
    val format: String,
    val sampleRateHz: Int,
    val bitDepth: Int,
    val channels: Int,
    val bitrateKbps: Int,
    val durationMs: Long,
    val fileSizeBytes: Long,
    val dsdRateHz: Int,
    val isHiRes: Boolean,
    val replayGainTrackDb: Float?,
    val replayGainAlbumDb: Float?,
    val artworkPath: String?,
    val isFavorite: Boolean = false,
    val playCount: Int = 0,
    val dateAddedMs: Long = System.currentTimeMillis()
) {
    val formatType: AudioFormatType
        get() = runCatching { AudioFormatType.valueOf(format) }.getOrDefault(AudioFormatType.UNKNOWN)

    fun toPlayable(): PlayableTrack = PlayableTrack(
        id = id,
        uri = uri,
        title = title,
        artist = artist,
        album = album,
        format = formatType,
        sampleRateHz = sampleRateHz,
        bitDepth = bitDepth,
        dsdRateHz = dsdRateHz,
        durationMs = durationMs,
        artworkPath = artworkPath,
        replayGainTrackDb = replayGainTrackDb,
        replayGainAlbumDb = replayGainAlbumDb
    )
}

@Entity(tableName = "playlists")
data class PlaylistEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val createdAtMs: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "playlist_tracks",
    primaryKeys = ["playlistId", "position"],
    foreignKeys = [
        ForeignKey(
            entity = PlaylistEntity::class,
            parentColumns = ["id"],
            childColumns = ["playlistId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = TrackEntity::class,
            parentColumns = ["id"],
            childColumns = ["trackId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("playlistId"), Index("trackId")]
)
data class PlaylistTrackCrossRef(
    val playlistId: Long,
    val trackId: Long,
    val position: Int
)

@Entity(tableName = "saved_folders")
data class SavedFolderEntity(
    @PrimaryKey val treeUri: String,
    val displayName: String,
    val addedAtMs: Long = System.currentTimeMillis()
)

package com.auradac.player.data.db

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface TrackDao {
    @Query("SELECT * FROM tracks ORDER BY dateAddedMs DESC")
    fun observeAllTracks(): Flow<List<TrackEntity>>

    @Query("SELECT * FROM tracks WHERE isFavorite = 1 ORDER BY dateAddedMs DESC")
    fun observeFavorites(): Flow<List<TrackEntity>>

    @Query("SELECT * FROM tracks WHERE uri = :uri LIMIT 1")
    suspend fun getByUri(uri: String): TrackEntity?

    @Query("SELECT * FROM tracks WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): TrackEntity?

    @Query("SELECT * FROM tracks WHERE id IN (:ids)")
    suspend fun getByIds(ids: List<Long>): List<TrackEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(track: TrackEntity): Long

    @Query(
        """
        UPDATE tracks SET
            title = :title, artist = :artist, album = :album, albumArtist = :albumArtist,
            genre = :genre, composer = :composer, year = :year, trackNumber = :trackNumber,
            discNumber = :discNumber, format = :format, sampleRateHz = :sampleRateHz,
            bitDepth = :bitDepth, channels = :channels, bitrateKbps = :bitrateKbps,
            durationMs = :durationMs, fileSizeBytes = :fileSizeBytes, dsdRateHz = :dsdRateHz,
            isHiRes = :isHiRes, replayGainTrackDb = :rgTrack, replayGainAlbumDb = :rgAlbum,
            artworkPath = :artworkPath, dateAddedMs = :dateAddedMs
        WHERE uri = :uri
        """
    )
    suspend fun updateMetadataByUri(
        uri: String,
        title: String,
        artist: String,
        album: String,
        albumArtist: String,
        genre: String,
        composer: String,
        year: Int,
        trackNumber: Int,
        discNumber: Int,
        format: String,
        sampleRateHz: Int,
        bitDepth: Int,
        channels: Int,
        bitrateKbps: Int,
        durationMs: Long,
        fileSizeBytes: Long,
        dsdRateHz: Int,
        isHiRes: Boolean,
        rgTrack: Float?,
        rgAlbum: Float?,
        artworkPath: String?,
        dateAddedMs: Long
    )

    @Query("UPDATE tracks SET isFavorite = :fav WHERE id = :id")
    suspend fun setFavorite(id: Long, fav: Boolean)

    @Query("UPDATE tracks SET playCount = playCount + 1 WHERE id = :id")
    suspend fun incrementPlayCount(id: Long)

    @Query("DELETE FROM tracks WHERE uri NOT IN (:validUris)")
    suspend fun deleteNotIn(validUris: List<String>)

    @Query("DELETE FROM tracks WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface PlaylistDao {
    @Query("SELECT * FROM playlists ORDER BY createdAtMs DESC")
    fun observePlaylists(): Flow<List<PlaylistEntity>>

    @Insert
    suspend fun insertPlaylist(playlist: PlaylistEntity): Long

    @Query("UPDATE playlists SET name = :name WHERE id = :id")
    suspend fun renamePlaylist(id: Long, name: String)

    @Query("DELETE FROM playlists WHERE id = :id")
    suspend fun deletePlaylist(id: Long)

    @Query(
        """
        SELECT t.* FROM tracks t
        INNER JOIN playlist_tracks pt ON t.id = pt.trackId
        WHERE pt.playlistId = :playlistId
        ORDER BY pt.position ASC
        """
    )
    fun observeTracksInPlaylist(playlistId: Long): Flow<List<TrackEntity>>

    @Query(
        """
        SELECT t.* FROM tracks t
        INNER JOIN playlist_tracks pt ON t.id = pt.trackId
        WHERE pt.playlistId = :playlistId
        ORDER BY pt.position ASC
        """
    )
    suspend fun getTracksInPlaylist(playlistId: Long): List<TrackEntity>

    @Query("SELECT COALESCE(MAX(position), -1) + 1 FROM playlist_tracks WHERE playlistId = :playlistId")
    suspend fun nextPosition(playlistId: Long): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCrossRef(ref: PlaylistTrackCrossRef)

    @Query("DELETE FROM playlist_tracks WHERE playlistId = :playlistId")
    suspend fun clearPlaylistTracks(playlistId: Long)

    @Transaction
    suspend fun replacePlaylistTracks(playlistId: Long, trackIds: List<Long>) {
        clearPlaylistTracks(playlistId)
        trackIds.forEachIndexed { idx, trackId ->
            insertCrossRef(PlaylistTrackCrossRef(playlistId, trackId, idx))
        }
    }

    @Transaction
    suspend fun addTrackToPlaylist(playlistId: Long, trackId: Long) {
        val pos = nextPosition(playlistId)
        insertCrossRef(PlaylistTrackCrossRef(playlistId, trackId, pos))
    }
}

@Dao
interface SavedFolderDao {
    @Query("SELECT * FROM saved_folders ORDER BY addedAtMs DESC")
    fun observeFolders(): Flow<List<SavedFolderEntity>>

    @Query("SELECT * FROM saved_folders")
    suspend fun getAll(): List<SavedFolderEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(folder: SavedFolderEntity)

    @Query("DELETE FROM saved_folders WHERE treeUri = :treeUri")
    suspend fun delete(treeUri: String)
}

@Database(
    entities = [
        TrackEntity::class,
        PlaylistEntity::class,
        PlaylistTrackCrossRef::class,
        SavedFolderEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class AuraDatabase : RoomDatabase() {
    abstract fun trackDao(): TrackDao
    abstract fun playlistDao(): PlaylistDao
    abstract fun savedFolderDao(): SavedFolderDao

    companion object {
        @Volatile
        private var INSTANCE: AuraDatabase? = null

        fun getInstance(context: Context): AuraDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AuraDatabase::class.java,
                    "auradac.db"
                ).fallbackToDestructiveMigration().build().also { INSTANCE = it }
            }
        }
    }
}

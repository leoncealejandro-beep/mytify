package com.example.data.database

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Delete
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

// ==========================================
// ROOM ENTITIES
// ==========================================

@Entity(tableName = "users")
data class UserEntity(
    @PrimaryKey val email: String,
    val displayName: String,
    val avatarUrl: String,
    val favoriteGenres: String = "Pop,Rock,Electronic"
)

@Entity(tableName = "tracks")
data class TrackEntity(
    @PrimaryKey val id: String, // YouTube Video ID
    val title: String,
    val artist: String,
    val album: String,
    val durationSeconds: Int,
    val coverUrl: String,
    val lyrics: String? = null
)

@Entity(tableName = "playlists")
data class PlaylistEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val name: String,
    val description: String,
    val coverUrl: String,
    val creatorEmail: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "playlist_tracks", primaryKeys = ["playlistId", "trackId"])
data class PlaylistTrackEntity(
    val playlistId: Int,
    val trackId: String
)

@Entity(tableName = "favorites", primaryKeys = ["userEmail", "trackId"])
data class FavoriteEntity(
    val userEmail: String,
    val trackId: String
)

@Entity(tableName = "listening_history")
data class HistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val userEmail: String,
    val trackId: String,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "recent_searches")
data class RecentSearchEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val userEmail: String,
    val query: String,
    val timestamp: Long = System.currentTimeMillis()
)

// ==========================================
// DAOS
// ==========================================

@Dao
interface MusicDao {

    // --- Users ---
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertUser(user: UserEntity)

    @Query("SELECT * FROM users WHERE email = :email LIMIT 1")
    suspend fun getUserByEmail(email: String): UserEntity?

    // --- Tracks Cache ---
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTrack(track: TrackEntity)

    @Query("SELECT * FROM tracks WHERE id = :id LIMIT 1")
    suspend fun getTrackById(id: String): TrackEntity?

    // --- Playlists ---
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlaylist(playlist: PlaylistEntity): Long

    @Query("SELECT * FROM playlists WHERE creatorEmail = :email ORDER BY createdAt DESC")
    fun getPlaylists(email: String): Flow<List<PlaylistEntity>>

    @Query("SELECT * FROM playlists WHERE id = :id LIMIT 1")
    suspend fun getPlaylistById(id: Int): PlaylistEntity?

    @Query("DELETE FROM playlists WHERE id = :id")
    suspend fun deletePlaylist(id: Int)

    // --- Playlist Tracks ---
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun addTrackToPlaylist(playlistTrack: PlaylistTrackEntity)

    @Query("DELETE FROM playlist_tracks WHERE playlistId = :playlistId AND trackId = :trackId")
    suspend fun removeTrackFromPlaylist(playlistId: Int, trackId: String)

    @Query("""
        SELECT t.* FROM tracks t 
        INNER JOIN playlist_tracks pt ON t.id = pt.trackId 
        WHERE pt.playlistId = :playlistId
    """)
    fun getPlaylistTracks(playlistId: Int): Flow<List<TrackEntity>>

    // --- Favorites ---
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun addFavorite(favorite: FavoriteEntity)

    @Query("DELETE FROM favorites WHERE userEmail = :userEmail AND trackId = :trackId")
    suspend fun removeFavorite(userEmail: String, trackId: String)

    @Query("""
        SELECT t.* FROM tracks t 
        INNER JOIN favorites f ON t.id = f.trackId 
        WHERE f.userEmail = :userEmail
    """)
    fun getFavorites(userEmail: String): Flow<List<TrackEntity>>

    @Query("SELECT EXISTS(SELECT 1 FROM favorites WHERE userEmail = :userEmail AND trackId = :trackId)")
    fun isFavoriteFlow(userEmail: String, trackId: String): Flow<Boolean>

    @Query("SELECT EXISTS(SELECT 1 FROM favorites WHERE userEmail = :userEmail AND trackId = :trackId)")
    suspend fun isFavorite(userEmail: String, trackId: String): Boolean

    // --- Listening History ---
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun addToHistory(history: HistoryEntity)

    @Query("""
        SELECT DISTINCT t.* FROM tracks t 
        INNER JOIN listening_history lh ON t.id = lh.trackId 
        WHERE lh.userEmail = :userEmail 
        ORDER BY lh.timestamp DESC LIMIT 30
    """)
    fun getHistory(userEmail: String): Flow<List<TrackEntity>>

    @Query("DELETE FROM listening_history WHERE userEmail = :userEmail")
    suspend fun clearHistory(userEmail: String)

    // --- Recent Searches ---
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun addRecentSearch(search: RecentSearchEntity)

    @Query("SELECT DISTINCT `query` FROM recent_searches WHERE userEmail = :userEmail ORDER BY timestamp DESC LIMIT 15")
    fun getRecentSearches(userEmail: String): Flow<List<String>>

    @Query("DELETE FROM recent_searches WHERE userEmail = :userEmail AND `query` = :query")
    suspend fun deleteRecentSearch(userEmail: String, query: String)

    @Query("DELETE FROM recent_searches WHERE userEmail = :userEmail")
    suspend fun clearRecentSearches(userEmail: String)
}

// ==========================================
// DATABASE HOLDER
// ==========================================

@Database(
    entities = [
        UserEntity::class,
        TrackEntity::class,
        PlaylistEntity::class,
        PlaylistTrackEntity::class,
        FavoriteEntity::class,
        HistoryEntity::class,
        RecentSearchEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class MyTifyDatabase : RoomDatabase() {
    abstract fun musicDao(): MusicDao
}

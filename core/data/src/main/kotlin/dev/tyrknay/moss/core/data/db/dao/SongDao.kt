package dev.tyrknay.moss.core.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import dev.tyrknay.moss.core.data.db.entity.SongEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SongDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(songs: List<SongEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(song: SongEntity)

    @Query("SELECT * FROM songs WHERE id = :id")
    suspend fun getById(id: String): SongEntity?

    @Query("SELECT * FROM songs WHERE id = :id")
    fun observeById(id: String): Flow<SongEntity?>

    @Query("SELECT * FROM songs ORDER BY title COLLATE NOCASE")
    fun observeAll(): Flow<List<SongEntity>>

    @Query("SELECT * FROM songs WHERE title LIKE '%' || :query || '%' OR artist LIKE '%' || :query || '%' OR album LIKE '%' || :query || '%' ORDER BY title COLLATE NOCASE")
    suspend fun searchLocal(query: String): List<SongEntity>

    @Query("SELECT s.* FROM songs s INNER JOIN downloads d ON d.songId = s.id WHERE d.state = 'DOWNLOADED' ORDER BY s.title COLLATE NOCASE")
    fun observeDownloaded(): Flow<List<SongEntity>>

    @Query("SELECT * FROM songs WHERE albumId = :albumId ORDER BY discNumber, track")
    fun observeAlbumSongs(albumId: String): Flow<List<SongEntity>>

    @Query("SELECT s.* FROM songs s INNER JOIN playlist_songs p ON p.songId = s.id WHERE p.playlistId = :playlistId ORDER BY p.position")
    fun observePlaylistSongs(playlistId: String): Flow<List<SongEntity>>

    @Query("SELECT * FROM songs WHERE id IN (:ids)")
    suspend fun byIds(ids: List<String>): List<SongEntity>

    @Query("SELECT s.* FROM songs s INNER JOIN downloads d ON d.songId = s.id ORDER BY d.updatedAt DESC")
    fun observeSongsWithDownloads(): Flow<List<SongEntity>>

    @Query("SELECT * FROM songs WHERE starred = 1 OR COALESCE(playCount, 0) > 0 ORDER BY COALESCE(playCount, 0) DESC, title LIMIT :limit")
    suspend fun mostPlayedOrStarred(limit: Int): List<SongEntity>

    @Query("DELETE FROM songs")
    suspend fun clear()

    @Query("DELETE FROM songs WHERE id = :id")
    suspend fun delete(id: String)
}

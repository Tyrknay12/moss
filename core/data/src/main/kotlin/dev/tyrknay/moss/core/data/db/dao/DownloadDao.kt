package dev.tyrknay.moss.core.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import dev.tyrknay.moss.core.data.db.entity.DownloadEntity
import dev.tyrknay.moss.core.data.db.entity.LyricsEntity
import dev.tyrknay.moss.core.data.db.entity.RecentPlayEntity
import dev.tyrknay.moss.core.data.db.entity.SearchHistoryEntity
import dev.tyrknay.moss.core.data.db.entity.SongEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface DownloadDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(download: DownloadEntity)

    @Query("SELECT * FROM downloads WHERE songId = :songId")
    suspend fun get(songId: String): DownloadEntity?

    @Query("SELECT * FROM downloads WHERE songId = :songId")
    fun observe(songId: String): Flow<DownloadEntity?>

    @Query("SELECT * FROM downloads")
    fun observeAll(): Flow<List<DownloadEntity>>

    @Query("SELECT * FROM downloads WHERE state IN ('QUEUED', 'DOWNLOADING')")
    suspend fun active(): List<DownloadEntity>

    @Query("SELECT * FROM downloads WHERE state = 'DOWNLOADED'")
    suspend fun downloaded(): List<DownloadEntity>

    @Query("SELECT COALESCE(SUM(bytesDownloaded), 0) FROM downloads WHERE state = 'DOWNLOADED'")
    fun observeTotalBytes(): Flow<Long>

    @Query("SELECT COUNT(*) FROM downloads WHERE state = 'DOWNLOADED'")
    fun observeDownloadedCount(): Flow<Int>

    @Query("DELETE FROM downloads WHERE songId = :songId")
    suspend fun delete(songId: String)

    @Query("DELETE FROM downloads")
    suspend fun clear()
}

@Dao
interface LyricsDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(lyrics: LyricsEntity)

    @Query("SELECT * FROM lyrics WHERE songId = :songId")
    suspend fun get(songId: String): LyricsEntity?

    @Query("SELECT * FROM lyrics WHERE songId = :songId")
    fun observe(songId: String): Flow<LyricsEntity?>

    @Query("DELETE FROM lyrics WHERE songId = :songId")
    suspend fun delete(songId: String)
}

@Dao
interface SearchHistoryDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: SearchHistoryEntity)

    @Query("SELECT * FROM search_history ORDER BY lastUsedAt DESC LIMIT :limit")
    fun observeRecent(limit: Int = 10): Flow<List<SearchHistoryEntity>>

    @Query("DELETE FROM search_history")
    suspend fun clear()
}

@Dao
interface RecentPlayDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: RecentPlayEntity)

    @Query("SELECT * FROM recent_plays ORDER BY playedAt DESC LIMIT :limit")
    fun observeRecent(limit: Int = 20): Flow<List<RecentPlayEntity>>

    @Query("SELECT s.* FROM songs s INNER JOIN recent_plays r ON r.songId = s.id ORDER BY r.playedAt DESC LIMIT :limit")
    suspend fun recentSongs(limit: Int): List<SongEntity>

    @Query("DELETE FROM recent_plays")
    suspend fun clear()
}

package dev.tyrknay.moss.core.data.db

import androidx.room.Database
import androidx.room.RoomDatabase
import dev.tyrknay.moss.core.data.db.dao.AlbumDao
import dev.tyrknay.moss.core.data.db.dao.ArtistDao
import dev.tyrknay.moss.core.data.db.dao.DownloadDao
import dev.tyrknay.moss.core.data.db.dao.LyricsDao
import dev.tyrknay.moss.core.data.db.dao.PlaylistDao
import dev.tyrknay.moss.core.data.db.dao.RecentPlayDao
import dev.tyrknay.moss.core.data.db.dao.SearchHistoryDao
import dev.tyrknay.moss.core.data.db.dao.SongDao
import dev.tyrknay.moss.core.data.db.entity.AlbumEntity
import dev.tyrknay.moss.core.data.db.entity.ArtistEntity
import dev.tyrknay.moss.core.data.db.entity.DownloadEntity
import dev.tyrknay.moss.core.data.db.entity.LyricsEntity
import dev.tyrknay.moss.core.data.db.entity.PlaylistEntity
import dev.tyrknay.moss.core.data.db.entity.PlaylistSongEntity
import dev.tyrknay.moss.core.data.db.entity.RecentPlayEntity
import dev.tyrknay.moss.core.data.db.entity.SearchHistoryEntity
import dev.tyrknay.moss.core.data.db.entity.SongEntity

@Database(
    entities = [
        SongEntity::class,
        AlbumEntity::class,
        ArtistEntity::class,
        PlaylistEntity::class,
        PlaylistSongEntity::class,
        DownloadEntity::class,
        LyricsEntity::class,
        SearchHistoryEntity::class,
        RecentPlayEntity::class,
    ],
    version = 1,
    exportSchema = true,
)
abstract class MossDatabase : RoomDatabase() {
    abstract fun songDao(): SongDao
    abstract fun albumDao(): AlbumDao
    abstract fun artistDao(): ArtistDao
    abstract fun playlistDao(): PlaylistDao
    abstract fun downloadDao(): DownloadDao
    abstract fun lyricsDao(): LyricsDao
    abstract fun searchHistoryDao(): SearchHistoryDao
    abstract fun recentPlayDao(): RecentPlayDao
}

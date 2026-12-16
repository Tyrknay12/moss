package dev.tyrknay.moss.core.data.db.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "songs")
data class SongEntity(
    @PrimaryKey val id: String,
    val title: String,
    val artist: String?,
    val artistId: String?,
    val album: String?,
    val albumId: String?,
    val durationMs: Long,
    val track: Int?,
    val discNumber: Int?,
    val year: Int?,
    val genre: String?,
    val coverArtId: String?,
    val contentType: String?,
    val suffix: String?,
    val sizeBytes: Long?,
    val bitRate: Int?,
    val path: String?,
    val starred: Boolean,
    val userRating: Int?,
    val playCount: Long?,
    val trackGain: Float?,
    val albumGain: Float?,
    val cachedAt: Long,
)

@Entity(tableName = "albums")
data class AlbumEntity(
    @PrimaryKey val id: String,
    val name: String,
    val artist: String?,
    val artistId: String?,
    val coverArtId: String?,
    val songCount: Int,
    val durationMs: Long,
    val year: Int?,
    val genre: String?,
    val starred: Boolean,
    val playCount: Long?,
    val cachedAt: Long,
)

@Entity(tableName = "artists")
data class ArtistEntity(
    @PrimaryKey val id: String,
    val name: String,
    val coverArtId: String?,
    val albumCount: Int,
    val starred: Boolean,
    val cachedAt: Long,
)

@Entity(tableName = "playlists")
data class PlaylistEntity(
    @PrimaryKey val id: String,
    val name: String,
    val comment: String?,
    val owner: String?,
    val isPublic: Boolean,
    val songCount: Int,
    val durationMs: Long,
    val coverArtId: String?,
    val changedAt: String?,
    val cachedAt: Long,
)

@Entity(
    tableName = "playlist_songs",
    primaryKeys = ["playlistId", "songId"],
    indices = [Index("playlistId"), Index("songId")],
)
data class PlaylistSongEntity(
    val playlistId: String,
    val songId: String,
    val position: Int,
)

@Entity(
    tableName = "downloads",
    indices = [Index("state"), Index("albumId"), Index("playlistId")],
)
data class DownloadEntity(
    @PrimaryKey val songId: String,
    val state: String,
    val filePath: String?,
    val bytesDownloaded: Long,
    val totalBytes: Long?,
    val error: String?,
    val albumId: String?,
    val playlistId: String?,
    val requestedAt: Long,
    val updatedAt: Long,
)

@Entity(tableName = "lyrics")
data class LyricsEntity(
    @PrimaryKey val songId: String,
    val synced: Boolean,
    val linesJson: String,
    val plainText: String?,
    val offsetMs: Long,
    val source: String,
    val language: String?,
    val fetchedAt: Long,
)

@Entity(tableName = "search_history")
data class SearchHistoryEntity(
    @PrimaryKey val query: String,
    val lastUsedAt: Long,
)

@Entity(tableName = "recent_plays")
data class RecentPlayEntity(
    @PrimaryKey val songId: String,
    val playedAt: Long,
)

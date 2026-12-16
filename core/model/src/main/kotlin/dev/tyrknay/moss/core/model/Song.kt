package dev.tyrknay.moss.core.model

/**
 * A playable track as returned by the Subsonic / OpenSubsonic API.
 * All durations are milliseconds; the API sends seconds and the mapper converts.
 */
data class Song(
    val id: String,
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
    val replayGain: ReplayGain?,
) {
    val displayArtist: String get() = artist.orEmpty().ifBlank { "Unknown artist" }
    val displayAlbum: String get() = album.orEmpty().ifBlank { "Unknown album" }
}

data class ReplayGain(
    val trackGain: Float?,
    val albumGain: Float?,
    val trackPeak: Float?,
    val albumPeak: Float?,
    val baseGain: Float?,
)

data class Album(
    val id: String,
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
)

data class Artist(
    val id: String,
    val name: String,
    val coverArtId: String?,
    val albumCount: Int,
    val starred: Boolean,
)

data class AlbumWithSongs(
    val album: Album,
    val songs: List<Song>,
)

data class ArtistWithAlbums(
    val artist: Artist,
    val albums: List<Album>,
)

data class Playlist(
    val id: String,
    val name: String,
    val comment: String?,
    val owner: String?,
    val isPublic: Boolean,
    val songCount: Int,
    val durationMs: Long,
    val coverArtId: String?,
    val changedAt: String?,
)

data class PlaylistWithSongs(
    val playlist: Playlist,
    val songs: List<Song>,
)

data class Genre(
    val name: String,
    val songCount: Int,
    val albumCount: Int,
)

data class MusicFolder(
    val id: String,
    val name: String,
)

data class SearchResults(
    val artists: List<Artist>,
    val albums: List<Album>,
    val songs: List<Song>,
) {
    val isEmpty: Boolean get() = artists.isEmpty() && albums.isEmpty() && songs.isEmpty()
}

data class Starred(
    val artists: List<Artist>,
    val albums: List<Album>,
    val songs: List<Song>,
)

enum class AlbumListType(val apiValue: String) {
    Newest("newest"),
    Recent("recent"),
    Frequent("frequent"),
    Random("random"),
    Alphabetical("alphabeticalByName"),
    Starred("starred"),
    Highest("highest"),
}

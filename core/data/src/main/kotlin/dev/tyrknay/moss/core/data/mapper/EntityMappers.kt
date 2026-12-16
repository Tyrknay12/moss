package dev.tyrknay.moss.core.data.mapper

import dev.tyrknay.moss.core.data.db.entity.AlbumEntity
import dev.tyrknay.moss.core.data.db.entity.ArtistEntity
import dev.tyrknay.moss.core.data.db.entity.DownloadEntity
import dev.tyrknay.moss.core.data.db.entity.PlaylistEntity
import dev.tyrknay.moss.core.data.db.entity.SongEntity
import dev.tyrknay.moss.core.model.Album
import dev.tyrknay.moss.core.model.Artist
import dev.tyrknay.moss.core.model.DownloadState
import dev.tyrknay.moss.core.model.DownloadStatus
import dev.tyrknay.moss.core.model.Playlist
import dev.tyrknay.moss.core.model.ReplayGain
import dev.tyrknay.moss.core.model.Song

fun SongEntity.toDomain(): Song = Song(
    id = id,
    title = title,
    artist = artist,
    artistId = artistId,
    album = album,
    albumId = albumId,
    durationMs = durationMs,
    track = track,
    discNumber = discNumber,
    year = year,
    genre = genre,
    coverArtId = coverArtId,
    contentType = contentType,
    suffix = suffix,
    sizeBytes = sizeBytes,
    bitRate = bitRate,
    path = path,
    starred = starred,
    userRating = userRating,
    playCount = playCount,
    replayGain = if (trackGain != null || albumGain != null) {
        ReplayGain(trackGain = trackGain, albumGain = albumGain, trackPeak = null, albumPeak = null, baseGain = null)
    } else {
        null
    },
)

fun Song.toEntity(now: Long = System.currentTimeMillis()): SongEntity = SongEntity(
    id = id,
    title = title,
    artist = artist,
    artistId = artistId,
    album = album,
    albumId = albumId,
    durationMs = durationMs,
    track = track,
    discNumber = discNumber,
    year = year,
    genre = genre,
    coverArtId = coverArtId,
    contentType = contentType,
    suffix = suffix,
    sizeBytes = sizeBytes,
    bitRate = bitRate,
    path = path,
    starred = starred,
    userRating = userRating,
    playCount = playCount,
    trackGain = replayGain?.trackGain,
    albumGain = replayGain?.albumGain,
    cachedAt = now,
)

fun AlbumEntity.toDomain(): Album = Album(
    id = id,
    name = name,
    artist = artist,
    artistId = artistId,
    coverArtId = coverArtId,
    songCount = songCount,
    durationMs = durationMs,
    year = year,
    genre = genre,
    starred = starred,
    playCount = playCount,
)

fun Album.toEntity(now: Long = System.currentTimeMillis()): AlbumEntity = AlbumEntity(
    id = id,
    name = name,
    artist = artist,
    artistId = artistId,
    coverArtId = coverArtId,
    songCount = songCount,
    durationMs = durationMs,
    year = year,
    genre = genre,
    starred = starred,
    playCount = playCount,
    cachedAt = now,
)

fun ArtistEntity.toDomain(): Artist = Artist(
    id = id,
    name = name,
    coverArtId = coverArtId,
    albumCount = albumCount,
    starred = starred,
)

fun Artist.toEntity(now: Long = System.currentTimeMillis()): ArtistEntity = ArtistEntity(
    id = id,
    name = name,
    coverArtId = coverArtId,
    albumCount = albumCount,
    starred = starred,
    cachedAt = now,
)

fun PlaylistEntity.toDomain(): Playlist = Playlist(
    id = id,
    name = name,
    comment = comment,
    owner = owner,
    isPublic = isPublic,
    songCount = songCount,
    durationMs = durationMs,
    coverArtId = coverArtId,
    changedAt = changedAt,
)

fun Playlist.toEntity(now: Long = System.currentTimeMillis()): PlaylistEntity = PlaylistEntity(
    id = id,
    name = name,
    comment = comment,
    owner = owner,
    isPublic = isPublic,
    songCount = songCount,
    durationMs = durationMs,
    coverArtId = coverArtId,
    changedAt = changedAt,
    cachedAt = now,
)

fun DownloadEntity.toStatus(): DownloadStatus = DownloadStatus(
    songId = songId,
    state = runCatching { DownloadState.valueOf(state) }.getOrDefault(DownloadState.NOT_AVAILABLE),
    bytesDownloaded = bytesDownloaded,
    totalBytes = totalBytes,
    error = error,
)

package dev.tyrknay.moss.core.network

import dev.tyrknay.moss.core.model.Album
import dev.tyrknay.moss.core.model.AlbumWithSongs
import dev.tyrknay.moss.core.model.Artist
import dev.tyrknay.moss.core.model.ArtistWithAlbums
import dev.tyrknay.moss.core.model.Genre
import dev.tyrknay.moss.core.model.MusicFolder
import dev.tyrknay.moss.core.model.Playlist
import dev.tyrknay.moss.core.model.PlaylistWithSongs
import dev.tyrknay.moss.core.model.ReplayGain
import dev.tyrknay.moss.core.model.Song
import dev.tyrknay.moss.core.network.dto.AlbumDto
import dev.tyrknay.moss.core.network.dto.AlbumWithSongsDto
import dev.tyrknay.moss.core.network.dto.ArtistDto
import dev.tyrknay.moss.core.network.dto.ArtistWithAlbumsDto
import dev.tyrknay.moss.core.network.dto.GenreDto
import dev.tyrknay.moss.core.network.dto.MusicFolderDto
import dev.tyrknay.moss.core.network.dto.PlaylistDto
import dev.tyrknay.moss.core.network.dto.PlaylistWithSongsDto
import dev.tyrknay.moss.core.network.dto.ReplayGainDto
import dev.tyrknay.moss.core.network.dto.SongDto
import kotlinx.serialization.json.JsonPrimitive

internal fun SongDto.toDomain(): Song = Song(
    id = id,
    title = title.ifBlank { "Unknown title" },
    artist = artist,
    artistId = artistId,
    album = album,
    albumId = albumId,
    durationMs = (duration ?: 0L) * 1000L,
    track = track,
    discNumber = discNumber,
    year = year,
    genre = genre,
    coverArtId = coverArt,
    contentType = contentType,
    suffix = suffix,
    sizeBytes = size,
    bitRate = bitRate,
    path = path,
    starred = starred,
    userRating = userRating,
    playCount = playCount,
    replayGain = replayGain?.toDomain(),
)

internal fun ReplayGainDto.toDomain(): ReplayGain = ReplayGain(
    trackGain = trackGain,
    albumGain = albumGain,
    trackPeak = trackPeak,
    albumPeak = albumPeak,
    baseGain = baseGain,
)

internal fun AlbumDto.toDomain(): Album = Album(
    id = id,
    name = name.ifBlank { "Unknown album" },
    artist = artist,
    artistId = artistId,
    coverArtId = coverArt,
    songCount = songCount,
    durationMs = duration * 1000L,
    year = year,
    genre = genre,
    starred = starred,
    playCount = playCount,
)

internal fun AlbumWithSongsDto.toDomain(): AlbumWithSongs = AlbumWithSongs(
    album = Album(
        id = id,
        name = name.ifBlank { "Unknown album" },
        artist = artist,
        artistId = artistId,
        coverArtId = coverArt,
        songCount = songCount,
        durationMs = duration * 1000L,
        year = year,
        genre = genre,
        starred = starred,
        playCount = playCount,
    ),
    songs = song.map { it.toDomain() },
)

internal fun ArtistDto.toDomain(): Artist = Artist(
    id = id,
    name = name.ifBlank { "Unknown artist" },
    coverArtId = coverArt,
    albumCount = albumCount,
    starred = starred,
)

internal fun ArtistWithAlbumsDto.toDomain(): ArtistWithAlbums = ArtistWithAlbums(
    artist = Artist(
        id = id,
        name = name.ifBlank { "Unknown artist" },
        coverArtId = coverArt,
        albumCount = albumCount,
        starred = starred,
    ),
    albums = album.map { it.toDomain() },
)

internal fun PlaylistDto.toDomain(): Playlist = Playlist(
    id = id,
    name = name.ifBlank { "Untitled playlist" },
    comment = comment,
    owner = owner,
    isPublic = isPublic,
    songCount = songCount,
    durationMs = duration * 1000L,
    coverArtId = coverArt,
    changedAt = changed,
)

internal fun PlaylistWithSongsDto.toDomain(): PlaylistWithSongs = PlaylistWithSongs(
    playlist = Playlist(
        id = id,
        name = name.ifBlank { "Untitled playlist" },
        comment = comment,
        owner = owner,
        isPublic = isPublic,
        songCount = songCount,
        durationMs = duration * 1000L,
        coverArtId = coverArt,
        changedAt = changed,
    ),
    songs = entry.map { it.toDomain() },
)

internal fun GenreDto.toDomain(): Genre = Genre(
    name = value,
    songCount = songCount,
    albumCount = albumCount,
)

internal fun MusicFolderDto.toDomain(): MusicFolder = MusicFolder(
    id = (id as? JsonPrimitive)?.content.orEmpty(),
    name = name.orEmpty().ifBlank { "Music" },
)

package dev.tyrknay.moss.core.playback

import dev.tyrknay.moss.core.data.download.DownloadRepository
import dev.tyrknay.moss.core.data.repository.MusicRepository
import dev.tyrknay.moss.core.model.Song
import javax.inject.Inject
import javax.inject.Singleton

/** Small facade so every feature shares the same play/like/download behaviour. */
@Singleton
class SongActions @Inject constructor(
    private val playback: PlaybackConnection,
    private val downloads: DownloadRepository,
    private val music: MusicRepository,
) {
    suspend fun play(songs: List<Song>, index: Int = 0) {
        if (songs.isEmpty()) return
        playback.playSongs(songs, index.coerceIn(songs.indices))
    }

    suspend fun playNext(song: Song) = playback.playNext(song)

    suspend fun addToQueue(song: Song) = playback.addToQueue(song)

    suspend fun playSimilar(song: Song) {
        val similar = runCatching { music.randomSongs(size = 30, genre = song.genre) }
            .getOrDefault(emptyList())
            .filter { it.id != song.id }
        playback.playSongs(similar.ifEmpty { listOf(song) }, 0)
    }

    suspend fun toggleLike(song: Song): Song = music.toggleStar(song)

    suspend fun setRating(song: Song, rating: Int): Song = music.setRating(song, rating)

    suspend fun download(song: Song, albumId: String? = null) =
        downloads.enqueueSong(song, albumId = albumId ?: song.albumId)

    suspend fun removeDownload(songId: String) = downloads.remove(songId)
}

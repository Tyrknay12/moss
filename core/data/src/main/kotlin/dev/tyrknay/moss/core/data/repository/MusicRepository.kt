package dev.tyrknay.moss.core.data.repository

import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import dev.tyrknay.moss.core.data.db.MossDatabase
import dev.tyrknay.moss.core.data.db.entity.RecentPlayEntity
import dev.tyrknay.moss.core.data.db.entity.SearchHistoryEntity
import dev.tyrknay.moss.core.data.mapper.toDomain
import dev.tyrknay.moss.core.data.mapper.toEntity
import dev.tyrknay.moss.core.data.paging.AlbumPagingSource
import dev.tyrknay.moss.core.data.paging.SongsPagingSource
import dev.tyrknay.moss.core.data.prefs.SettingsRepository
import dev.tyrknay.moss.core.model.Album
import dev.tyrknay.moss.core.model.AlbumListType
import dev.tyrknay.moss.core.model.AlbumWithSongs
import dev.tyrknay.moss.core.model.AppSettings
import dev.tyrknay.moss.core.model.Artist
import dev.tyrknay.moss.core.model.ArtistWithAlbums
import dev.tyrknay.moss.core.model.DownloadQuality
import dev.tyrknay.moss.core.model.Genre
import dev.tyrknay.moss.core.model.PlayQueue
import dev.tyrknay.moss.core.model.Playlist
import dev.tyrknay.moss.core.model.PlaylistWithSongs
import dev.tyrknay.moss.core.model.ScanStatus
import dev.tyrknay.moss.core.model.SearchResults
import dev.tyrknay.moss.core.model.Song
import dev.tyrknay.moss.core.model.Starred
import dev.tyrknay.moss.core.model.StreamQuality
import dev.tyrknay.moss.core.network.SubsonicApi
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton

data class HomeFeed(
    val recentlyPlayed: List<Album> = emptyList(),
    val newest: List<Album> = emptyList(),
    val randomSongs: List<Song> = emptyList(),
    val playlists: List<Playlist> = emptyList(),
    val starred: Starred = Starred(emptyList(), emptyList(), emptyList()),
    val genres: List<Genre> = emptyList(),
    val recentSongs: List<Song> = emptyList(),
    val frequentAlbums: List<Album> = emptyList(),
)

/**
 * Library facade: talks to the server and mirrors what it fetches into Room so
 * downloaded content stays browsable offline.
 */
@Singleton
class MusicRepository @Inject constructor(
    private val api: SubsonicApi,
    private val db: MossDatabase,
    private val settings: SettingsRepository,
) {
    private val songDao get() = db.songDao()
    private val albumDao get() = db.albumDao()
    private val artistDao get() = db.artistDao()
    private val playlistDao get() = db.playlistDao()

    fun observeSettings(): Flow<AppSettings> = settings.settings

    suspend fun homeFeed(): HomeFeed = withContext(Dispatchers.Default) {
        coroutineScope {
        val recent = async { runCatching { api.getAlbumList2(AlbumListType.Recent, size = 20) }.getOrDefault(emptyList()) }
        val newest = async { runCatching { api.getAlbumList2(AlbumListType.Newest, size = 20) }.getOrDefault(emptyList()) }
        val random = async { runCatching { api.getRandomSongs(size = 30) }.getOrDefault(emptyList()) }
        val playlists = async { runCatching { api.getPlaylists() }.getOrDefault(emptyList()) }
        val starred = async { runCatching { api.getStarred2() }.getOrDefault(Starred(emptyList(), emptyList(), emptyList())) }
        val genres = async { runCatching { api.getGenres() }.getOrDefault(emptyList()) }
        val recentSongs = async {
            runCatching { db.recentPlayDao().recentSongs(20) }.getOrDefault(emptyList()).map { it.toDomain() }
        }
        val frequentAlbums = async {
            runCatching { api.getAlbumList2(AlbumListType.Frequent, size = 20) }.getOrDefault(emptyList())
        }
        val feed = HomeFeed(
            recentlyPlayed = recent.await(),
            newest = newest.await(),
            randomSongs = random.await(),
            playlists = playlists.await(),
            starred = starred.await(),
            genres = genres.await(),
            recentSongs = recentSongs.await(),
            frequentAlbums = frequentAlbums.await(),
        )
        cacheAlbums(feed.recentlyPlayed + feed.newest + feed.frequentAlbums)
        cacheSongs(feed.randomSongs + feed.starred.songs + feed.recentSongs)
        cacheArtists(feed.starred.artists)
        cacheAlbums(feed.starred.albums)
        cachePlaylists(feed.playlists)
        feed
        }
    }

    fun albumPager(type: AlbumListType): Flow<PagingData<Album>> = Pager(
        config = PagingConfig(pageSize = 50, prefetchDistance = 10, enablePlaceholders = false),
        pagingSourceFactory = { AlbumPagingSource(api, db, type) },
    ).flow

    fun songsPager(query: String = ""): Flow<PagingData<Song>> = Pager(
        config = PagingConfig(pageSize = 100, prefetchDistance = 20, enablePlaceholders = false),
        pagingSourceFactory = { SongsPagingSource(api, db, query) },
    ).flow

    suspend fun artists(): List<Artist> = withContext(Dispatchers.Default) {
        api.getArtists().also { cacheArtists(it) }
    }

    fun observeCachedArtists(): Flow<List<Artist>> = artistDao.observeAll().map { list -> list.map { it.toDomain() } }

    fun observeCachedAlbums(): Flow<List<Album>> = albumDao.observeAll().map { list -> list.map { it.toDomain() } }

    fun observeCachedPlaylists(): Flow<List<Playlist>> = playlistDao.observeAll().map { list -> list.map { it.toDomain() } }

    suspend fun artist(id: String): ArtistWithAlbums? =
        api.getArtist(id)?.also { result ->
            artistDao.upsertAll(listOf(result.artist.toEntity()))
            cacheAlbums(result.albums)
        }

    suspend fun album(id: String): AlbumWithSongs? = withContext(Dispatchers.Default) {
        api.getAlbum(id)?.also { result ->
            albumDao.upsertAll(listOf(result.album.toEntity()))
            cacheSongs(result.songs)
            // Keep the album/song relation even if the server omitted albumId on songs.
            songDao.upsertAll(result.songs.map { it.copy(albumId = result.album.id).toEntity() })
        }
    }

    fun observeAlbumSongs(albumId: String): Flow<List<Song>> =
        songDao.observeAlbumSongs(albumId).map { list -> list.map { it.toDomain() } }

    suspend fun song(id: String): Song? = api.getSong(id)?.also { cacheSongs(listOf(it)) }

    suspend fun cachedSong(id: String): Song? = songDao.getById(id)?.toDomain()

    suspend fun albums(type: AlbumListType, size: Int = 100, offset: Int = 0): List<Album> =
        api.getAlbumList2(type, size = size, offset = offset).also { cacheAlbums(it) }

    suspend fun randomAlbums(size: Int = 20): List<Album> =
        api.getAlbumList2(AlbumListType.Random, size = size).also { cacheAlbums(it) }

    suspend fun newestAlbums(size: Int = 30): List<Album> =
        api.getAlbumList2(AlbumListType.Newest, size = size).also { cacheAlbums(it) }

    suspend fun randomSongs(size: Int = 30, genre: String? = null): List<Song> =
        api.getRandomSongs(size, genre).also { cacheSongs(it) }

    suspend fun genres(): List<Genre> = api.getGenres()

    suspend fun playlists(): List<Playlist> = api.getPlaylists().also { cachePlaylists(it) }

    suspend fun playlist(id: String): PlaylistWithSongs? = withContext(Dispatchers.Default) {
        api.getPlaylist(id)?.also { result ->
            playlistDao.upsert(result.playlist.toEntity())
            cacheSongs(result.songs)
            playlistDao.clearSongs(id)
            playlistDao.upsertSongs(result.songs.mapIndexed { index, song -> dev.tyrknay.moss.core.data.db.entity.PlaylistSongEntity(id, song.id, index) })
        }
    }

    fun observePlaylistSongs(playlistId: String): Flow<List<Song>> =
        songDao.observePlaylistSongs(playlistId).map { list -> list.map { it.toDomain() } }

    suspend fun createPlaylist(name: String, songIds: List<String> = emptyList()): Playlist? =
        api.createPlaylist(name, songIds)?.also { playlistDao.upsert(it.toEntity()) }

    suspend fun updatePlaylist(
        id: String,
        name: String? = null,
        comment: String? = null,
        addSongIds: List<String> = emptyList(),
        removeSongIds: List<String> = emptyList(),
    ) {
        api.updatePlaylist(id, name, comment, addSongIds, removeSongIds)
        runCatching { playlist(id) }
    }

    suspend fun deletePlaylist(id: String) {
        api.deletePlaylist(id)
        playlistDao.delete(id)
    }

    suspend fun starred(): Starred = api.getStarred2().also { result ->
        cacheArtists(result.artists)
        cacheAlbums(result.albums)
        cacheSongs(result.songs)
    }

    suspend fun search(query: String): SearchResults = withContext(Dispatchers.Default) {
        val result = api.search3(query)
        cacheArtists(result.artists)
        cacheAlbums(result.albums)
        cacheSongs(result.songs)
        if (query.isNotBlank()) {
            db.searchHistoryDao().upsert(SearchHistoryEntity(query.trim(), System.currentTimeMillis()))
        }
        result
    }

    fun observeRecentSearches(): Flow<List<String>> =
        db.searchHistoryDao().observeRecent().map { list -> list.map { it.query } }

    suspend fun clearSearchHistory() = db.searchHistoryDao().clear()

    suspend fun toggleStar(song: Song): Song {
        val updated = if (song.starred) {
            api.unstar(song.id)
            song.copy(starred = false)
        } else {
            api.star(song.id)
            song.copy(starred = true)
        }
        cacheSongs(listOf(updated))
        return updated
    }

    suspend fun setRating(song: Song, rating: Int): Song {
        api.setRating(song.id, rating)
        val updated = song.copy(userRating = rating)
        cacheSongs(listOf(updated))
        return updated
    }

    suspend fun scrobble(songId: String, timeMs: Long, submission: Boolean) {
        api.scrobble(songId, timeMs, submission)
    }

    suspend fun playQueue(): PlayQueue? = api.getPlayQueue()

    suspend fun savePlayQueue(songIds: List<String>, currentId: String?, positionMs: Long) {
        api.savePlayQueue(songIds, currentId, positionMs)
    }

    suspend fun scanStatus(): ScanStatus = api.getScanStatus()

    suspend fun downloadedSongs(): Flow<List<Song>> =
        songDao.observeDownloaded().map { list -> list.map { it.toDomain() } }

    suspend fun recordRecentPlay(songId: String) {
        db.recentPlayDao().upsert(RecentPlayEntity(songId, System.currentTimeMillis()))
    }

    fun observeRecentPlays(): Flow<List<String>> =
        db.recentPlayDao().observeRecent().map { list -> list.map { it.songId } }

    fun streamUrl(songId: String, quality: StreamQuality): String =
        api.streamUrl(songId, quality.maxBitRate, quality.format)

    fun downloadUrl(songId: String, quality: DownloadQuality): String =
        api.downloadUrl(songId, quality.maxBitRate, quality.format)

    suspend fun cacheSongsLocally(songs: List<Song>) = cacheSongs(songs)

    fun coverArtUrl(coverArtId: String?, size: Int? = null): String? =
        coverArtId?.takeIf { it.isNotBlank() }?.let { api.coverArtUrl(it, size) }

    private suspend fun cacheSongs(songs: List<Song>) {
        if (songs.isEmpty()) return
        songDao.upsertAll(songs.map { it.toEntity() })
    }

    private suspend fun cacheAlbums(albums: List<Album>) {
        if (albums.isEmpty()) return
        albumDao.upsertAll(albums.map { it.toEntity() })
    }

    private suspend fun cacheArtists(artists: List<Artist>) {
        if (artists.isEmpty()) return
        artistDao.upsertAll(artists.map { it.toEntity() })
    }

    private suspend fun cachePlaylists(playlists: List<Playlist>) {
        if (playlists.isEmpty()) return
        playlistDao.upsertAll(playlists.map { it.toEntity() })
    }
}

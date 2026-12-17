package dev.tyrknay.moss.core.network

import dev.tyrknay.moss.core.model.Album
import dev.tyrknay.moss.core.model.AlbumListType
import dev.tyrknay.moss.core.model.AlbumWithSongs
import dev.tyrknay.moss.core.model.Artist
import dev.tyrknay.moss.core.model.ArtistWithAlbums
import dev.tyrknay.moss.core.model.Genre
import dev.tyrknay.moss.core.model.LyricLine
import dev.tyrknay.moss.core.model.Lyrics
import dev.tyrknay.moss.core.model.LyricsSource
import dev.tyrknay.moss.core.model.MusicFolder
import dev.tyrknay.moss.core.model.PlayQueue
import dev.tyrknay.moss.core.model.Playlist
import dev.tyrknay.moss.core.model.PlaylistWithSongs
import dev.tyrknay.moss.core.model.ScanStatus
import dev.tyrknay.moss.core.model.SearchResults
import dev.tyrknay.moss.core.model.ServerInfo
import dev.tyrknay.moss.core.model.Song
import dev.tyrknay.moss.core.model.Starred
import dev.tyrknay.moss.core.network.dto.SubsonicEnvelope
import dev.tyrknay.moss.core.network.dto.SubsonicResponseDto
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.FormBody
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import timber.log.Timber
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Typed Subsonic / OpenSubsonic client. Only endpoints that exist in the
 * Subsonic 1.16.1 API or a declared OpenSubsonic extension are used.
 */
@Singleton
class SubsonicApi @Inject constructor(
    private val client: OkHttpClient,
    private val json: Json,
    private val sessionStore: SubsonicSessionStore,
) {

    companion object {
        const val API_VERSION = "1.16.1"
        const val CLIENT_NAME = "Moss"
    }

    suspend fun ping(): ServerInfo {
        val response = request("ping")
        return ServerInfo(
            apiVersion = response.version,
            serverVersion = response.serverVersion,
            serverType = response.type,
            openSubsonic = response.openSubsonic,
            extensions = emptySet(),
        )
    }

    suspend fun getOpenSubsonicExtensions(): Set<String> =
        request("getOpenSubsonicExtensions")
            .openSubsonicExtensions
            .orEmpty()
            .map { it.name }
            .toSet()

    suspend fun getMusicFolders(): List<MusicFolder> =
        request("getMusicFolders").musicFolders?.musicFolder.orEmpty().map { it.toDomain() }

    suspend fun getArtists(): List<Artist> =
        request("getArtists").artists?.index.orEmpty()
            .flatMap { index -> index.artist }
            .map { it.toDomain() }

    suspend fun getArtist(id: String): ArtistWithAlbums? =
        request("getArtist", params("id" to id)).artist?.toDomain()

    suspend fun getAlbum(id: String): AlbumWithSongs? =
        request("getAlbum", params("id" to id)).album?.toDomain()

    suspend fun getAlbumList2(
        type: AlbumListType,
        size: Int = 50,
        offset: Int = 0,
        genre: String? = null,
    ): List<Album> {
        val params = buildList {
            add("type" to type.apiValue)
            add("size" to size.toString())
            add("offset" to offset.toString())
            if (genre != null) add("genre" to genre)
        }
        return request("getAlbumList2", params).albumList2?.album.orEmpty().map { it.toDomain() }
    }

    suspend fun getSong(id: String): Song? =
        request("getSong", params("id" to id)).song?.toDomain()

    suspend fun getRandomSongs(size: Int = 30, genre: String? = null): List<Song> {
        val params = buildList {
            add("size" to size.toString())
            if (genre != null) add("genre" to genre)
        }
        return request("getRandomSongs", params).randomSongs?.song.orEmpty().map { it.toDomain() }
    }

    suspend fun getStarred2(): Starred {
        val response = request("getStarred2").starred2
        return Starred(
            artists = response?.artist.orEmpty().map { it.toDomain() },
            albums = response?.album.orEmpty().map { it.toDomain() },
            songs = response?.song.orEmpty().map { it.toDomain() },
        )
    }

    suspend fun search3(
        query: String,
        artistCount: Int = 10,
        albumCount: Int = 10,
        songCount: Int = 30,
        artistOffset: Int = 0,
        albumOffset: Int = 0,
        songOffset: Int = 0,
    ): SearchResults {
        val params = buildList {
            add("query" to query)
            add("artistCount" to artistCount.toString())
            add("artistOffset" to artistOffset.toString())
            add("albumCount" to albumCount.toString())
            add("albumOffset" to albumOffset.toString())
            add("songCount" to songCount.toString())
            add("songOffset" to songOffset.toString())
        }
        val result = request("search3", params).searchResult3
        return SearchResults(
            artists = result?.artist.orEmpty().map { it.toDomain() },
            albums = result?.album.orEmpty().map { it.toDomain() },
            songs = result?.song.orEmpty().map { it.toDomain() },
        )
    }

    suspend fun getGenres(): List<Genre> =
        request("getGenres").genres?.genre.orEmpty().map { it.toDomain() }

    suspend fun getPlaylists(): List<Playlist> =
        request("getPlaylists").playlists?.playlist.orEmpty().map { it.toDomain() }

    suspend fun getPlaylist(id: String): PlaylistWithSongs? =
        request("getPlaylist", params("id" to id)).playlist?.toDomain()

    suspend fun createPlaylist(name: String, songIds: List<String> = emptyList()): Playlist? {
        val params = buildList {
            add("name" to name)
            songIds.forEach { add("songId" to it) }
        }
        return request("createPlaylist", params, preferPost = params.size > 20).playlist?.toDomain()?.playlist
    }

    suspend fun updatePlaylist(
        id: String,
        name: String? = null,
        comment: String? = null,
        addSongIds: List<String> = emptyList(),
        removeSongIds: List<String> = emptyList(),
    ) {
        val params = buildList {
            add("playlistId" to id)
            if (name != null) add("name" to name)
            if (comment != null) add("comment" to comment)
            addSongIds.forEach { add("songIdToAdd" to it) }
            removeSongIds.forEach { add("songIdToRemove" to it) }
        }
        request("updatePlaylist", params, preferPost = params.size > 20)
    }

    suspend fun deletePlaylist(id: String) {
        request("deletePlaylist", params("id" to id))
    }

    suspend fun getPlayQueue(): PlayQueue? {
        val queue = request("getPlayQueue").playQueue ?: return null
        if (queue.entry.isEmpty()) return null
        return PlayQueue(
            songs = queue.entry.map { it.toDomain() },
            currentId = queue.current,
            positionMs = queue.position,
            changedAt = queue.changed,
        )
    }

    suspend fun savePlayQueue(ids: List<String>, currentId: String?, positionMs: Long) {
        if (ids.isEmpty()) return
        val params = buildList {
            ids.forEach { add("id" to it) }
            if (currentId != null) add("current" to currentId)
            add("position" to positionMs.toString())
        }
        request("savePlayQueue", params, preferPost = ids.size > 20)
    }

    suspend fun getScanStatus(): ScanStatus {
        val status = request("getScanStatus").scanStatus
        return ScanStatus(scanning = status?.scanning ?: false, count = status?.count ?: 0)
    }

    suspend fun setRating(id: String, rating: Int) {
        request("setRating", params("id" to id, "rating" to rating.toString()))
    }

    suspend fun star(id: String) {
        request("star", params("id" to id))
    }

    suspend fun unstar(id: String) {
        request("unstar", params("id" to id))
    }

    suspend fun scrobble(id: String, timeMs: Long, submission: Boolean) {
        request(
            "scrobble",
            params(
                "id" to id,
                "time" to timeMs.toString(),
                "submission" to submission.toString(),
            ),
        )
    }

    suspend fun getLyrics(artist: String?, title: String): Lyrics? {
        val params = buildList {
            if (!artist.isNullOrBlank()) add("artist" to artist)
            add("title" to title)
        }
        val value = request("getLyrics", params).lyrics?.value
        if (value.isNullOrBlank()) return null
        return Lyrics(
            synced = false,
            lines = emptyList(),
            plainText = value,
            offsetMs = 0,
            source = LyricsSource.SUBSONIC,
        )
    }

    suspend fun getLyricsBySongId(id: String): Lyrics? {
        val list = request("getLyricsBySongId", params("id" to id)).lyricsList
            ?.structuredLyrics
            .orEmpty()
        if (list.isEmpty()) return null
        val main = list.filter { it.kind == null || it.kind == "main" }.ifEmpty { list }
        val chosen = main.firstOrNull { it.synced && it.line.any { line -> line.start != null } }
            ?: main.firstOrNull { it.synced }
            ?: main.first()
        val lines = if (chosen.synced) {
            chosen.line
                .mapNotNull { line ->
                    val start = line.start ?: return@mapNotNull null
                    LyricLine(startMs = (start + chosen.offset).coerceAtLeast(0), text = line.value, endMs = line.end)
                }
                .sortedBy { it.startMs }
        } else {
            emptyList()
        }
        return Lyrics(
            synced = chosen.synced && lines.isNotEmpty(),
            lines = lines,
            plainText = if (chosen.synced) null else chosen.line.joinToString("\n") { it.value },
            offsetMs = chosen.offset,
            source = LyricsSource.OPEN_SUBSONIC,
            language = chosen.lang,
        )
    }

    fun streamUrl(id: String, maxBitRate: Int? = null, format: String? = null): String {
        val builder = mediaUrl("stream", id)
        if (maxBitRate != null) builder.addQueryParameter("maxBitRate", maxBitRate.toString())
        if (format != null) builder.addQueryParameter("format", format)
        return builder.build().toString()
    }

    /** Stream URL with credentials baked in, for receivers outside our OkHttp stack. */
    fun authenticatedStreamUrl(id: String, maxBitRate: Int? = null, format: String? = null): String {
        val builder = mediaUrl("stream", id)
        if (maxBitRate != null) builder.addQueryParameter("maxBitRate", maxBitRate.toString())
        if (format != null) builder.addQueryParameter("format", format)
        builder.applySubsonicAuth(sessionStore.requireSession())
        return builder.build().toString()
    }

    fun authenticatedCoverArtUrl(id: String, size: Int? = null): String {
        val builder = mediaUrl("getCoverArt", id)
        if (size != null) builder.addQueryParameter("size", size.toString())
        builder.applySubsonicAuth(sessionStore.requireSession())
        return builder.build().toString()
    }

    fun downloadUrl(id: String, maxBitRate: Int? = null, format: String? = null): String {
        val builder = mediaUrl("download", id)
        if (maxBitRate != null) builder.addQueryParameter("maxBitRate", maxBitRate.toString())
        if (format != null) builder.addQueryParameter("format", format)
        return builder.build().toString()
    }

    fun coverArtUrl(id: String, size: Int? = null): String {
        val builder = mediaUrl("getCoverArt", id)
        if (size != null) builder.addQueryParameter("size", size.toString())
        return builder.build().toString()
    }

    private fun mediaUrl(method: String, id: String): HttpUrl.Builder =
        baseUrl(method).addQueryParameter("id", id)

    private fun baseUrl(method: String): HttpUrl.Builder =
        sessionStore.requireSession().serverUrl.newBuilder().addPathSegments("rest/$method.view")

    private suspend fun request(
        method: String,
        params: List<Pair<String, String>> = emptyList(),
        preferPost: Boolean = false,
    ): SubsonicResponseDto = withContext(Dispatchers.IO) {
        val usePost = preferPost && sessionStore.session?.serverInfo?.supportsFormPost == true
        val urlBuilder = baseUrl(method)
        if (!usePost) params.forEach { (key, value) -> urlBuilder.addQueryParameter(key, value) }
        val requestBuilder = Request.Builder().url(urlBuilder.build())
        if (!usePost) requestBuilder.header(RetryOnTimeoutInterceptor.RETRY_HEADER, "1")
        if (usePost) {
            val body = FormBody.Builder().apply {
                params.forEach { (key, value) -> add(key, value) }
            }.build()
            requestBuilder.post(body)
        } else {
            requestBuilder.get()
        }
        try {
            client.newCall(requestBuilder.build()).execute().use { response ->
                if (!response.isSuccessful) {
                    throw SubsonicException(
                        code = if (response.code == 401 || response.code == 403) SubsonicError.NOT_AUTHORIZED else SubsonicError.HTTP,
                        message = "HTTP ${response.code}",
                    )
                }
                val body = response.body?.string().orEmpty()
                if (body.isBlank()) {
                    throw SubsonicException(SubsonicError.INVALID_RESPONSE, "Empty response")
                }
                val envelope = json.decodeFromString<SubsonicEnvelope>(body)
                val result = envelope.response
                if (result.status != "ok") {
                    throw SubsonicException(
                        code = result.error?.code ?: 0,
                        message = result.error?.message ?: "Request failed",
                    )
                }
                result
            }
        } catch (e: SubsonicException) {
            throw e
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: IOException) {
            Timber.w(
                e,
                "Network failure for %s (%s: %s) at %s",
                method,
                e.javaClass.simpleName,
                e.message,
                sessionStore.session?.serverUrl?.host,
            )
            throw SubsonicException(SubsonicError.NETWORK, "Network error", e)
        } catch (e: Exception) {
            Timber.w(e, "Invalid response for %s", method)
            throw SubsonicException(SubsonicError.INVALID_RESPONSE, "Invalid server response", e)
        }
    }

    private fun params(vararg pairs: Pair<String, String>): List<Pair<String, String>> = pairs.toList()
}

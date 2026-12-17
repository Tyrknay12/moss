package dev.tyrknay.moss.core.data.repository

import dev.tyrknay.moss.core.data.db.MossDatabase
import dev.tyrknay.moss.core.data.db.entity.LyricsEntity
import dev.tyrknay.moss.core.data.lyrics.LrcParser
import dev.tyrknay.moss.core.model.LyricLine
import dev.tyrknay.moss.core.model.Lyrics
import dev.tyrknay.moss.core.model.LyricsSource
import dev.tyrknay.moss.core.network.SubsonicApi
import dev.tyrknay.moss.core.network.SubsonicError
import dev.tyrknay.moss.core.network.SubsonicException
import dev.tyrknay.moss.core.network.SubsonicSessionStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
private data class StoredLine(
    val startMs: Long,
    val text: String,
    val endMs: Long? = null,
    val translation: String? = null,
)

/**
 * Lyrics come only from the configured Navidrome server, in this order:
 * getLyricsBySongId (when the songLyrics extension is declared), getLyrics,
 * and whatever embedded tags the server exposes through those endpoints.
 */
@Singleton
class LyricsRepository @Inject constructor(
    private val api: SubsonicApi,
    private val db: MossDatabase,
    private val sessionStore: SubsonicSessionStore,
) {
    private val json = Json { ignoreUnknownKeys = true }
    private val retriedUnsynced = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()

    fun observe(songId: String): Flow<Lyrics?> =
        db.lyricsDao().observe(songId).map { it?.toDomain() }

    suspend fun cached(songId: String): Lyrics? = db.lyricsDao().get(songId)?.toDomain()

    suspend fun lyricsFor(songId: String, artist: String?, title: String, forceRefresh: Boolean = false): Lyrics? {
        val info = sessionStore.session?.serverInfo
        var failure: Throwable? = null
        if (!forceRefresh) {
            val cached = cached(songId)
            if (cached != null) {
                // A cached plain-text version may predate the server exposing synced
                // lyrics; retry it once per session when the extension is available.
                val retry = info?.supportsSongLyrics == true && !cached.synced && retriedUnsynced.add(songId)
                if (!retry) return cached
            }
        }
        var result: Lyrics? = null
        if (info?.supportsSongLyrics == true) {
            result = runCatching { api.getLyricsBySongId(songId) }
                .onFailure {
                    failure = it
                    Timber.i(it, "getLyricsBySongId failed")
                }
                .getOrNull()
        }
        if (result == null || result.isEmpty) {
            val plain = runCatching { api.getLyrics(artist, title) }
                .onFailure {
                    if (failure == null) failure = it
                    Timber.i(it, "getLyrics failed")
                }
                .getOrNull()
            if (plain != null) {
                result = plain.plainText?.let { LrcParser.parse(it, LyricsSource.SUBSONIC) } ?: plain
            }
        }
        if (result != null && !result.isEmpty) save(songId, result)
        val error = failure
        if ((result == null || result.isEmpty) && error is SubsonicException &&
            error.code in setOf(SubsonicError.NETWORK, SubsonicError.HTTP, SubsonicError.INVALID_RESPONSE, SubsonicError.NOT_AUTHORIZED)
        ) {
            throw error
        }
        return result
    }

    private suspend fun save(songId: String, lyrics: Lyrics) {
        val lines = lyrics.lines.map { StoredLine(it.startMs, it.text, it.endMs, it.translation) }
        db.lyricsDao().upsert(
            LyricsEntity(
                songId = songId,
                synced = lyrics.synced,
                linesJson = json.encodeToString(lines),
                plainText = lyrics.plainText,
                offsetMs = lyrics.offsetMs,
                source = lyrics.source.name,
                language = lyrics.language,
                fetchedAt = System.currentTimeMillis(),
            ),
        )
    }
}

private fun LyricsEntity.toDomain(): Lyrics {
    val json = Json { ignoreUnknownKeys = true }
    val lines = runCatching {
        json.decodeFromString<List<StoredLine>>(linesJson).map { LyricLine(it.startMs, it.text, it.endMs, it.translation) }
    }.getOrDefault(emptyList())
    return Lyrics(
        synced = synced,
        lines = lines,
        plainText = plainText,
        offsetMs = offsetMs,
        source = runCatching { LyricsSource.valueOf(source) }.getOrDefault(LyricsSource.SUBSONIC),
        language = language,
    )
}

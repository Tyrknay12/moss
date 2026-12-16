package dev.tyrknay.moss.core.network

import com.google.common.truth.Truth.assertThat
import dev.tyrknay.moss.core.model.AlbumListType
import dev.tyrknay.moss.core.model.AuthMode
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test

/**
 * Opt-in integration test against a real Navidrome instance.
 * Run with:
 *   MOSS_IT_SERVER=http://127.0.0.1:4533 MOSS_IT_USER=admin MOSS_IT_PASSWORD=moss-admin \
 *   ./gradlew :core:network:testDebugUnitTest --tests "*LiveNavidromeIntegrationTest"
 */
class LiveNavidromeIntegrationTest {

    private val server = System.getenv("MOSS_IT_SERVER")
    private val user = System.getenv("MOSS_IT_USER") ?: "admin"
    private val password = System.getenv("MOSS_IT_PASSWORD") ?: "moss-admin"

    private lateinit var api: SubsonicApi
    private lateinit var client: OkHttpClient

    @Before
    fun setUp() {
        assumeTrue("MOSS_IT_SERVER is not set", server != null)
        val sessionStore = SubsonicSessionStore()
        sessionStore.session = SubsonicSession(
            serverUrl = server!!.trimEnd('/').plus("/").toHttpUrl(),
            username = user,
            secret = password,
            authMode = AuthMode.TOKEN,
        )
        client = OkHttpClient.Builder().addInterceptor(SubsonicAuthInterceptor(sessionStore)).build()
        api = SubsonicApi(client, Json { ignoreUnknownKeys = true }, sessionStore)
    }

    @Test
    fun `ping and extensions work against real server`() = runTest {
        val info = api.ping()
        assertThat(info.apiVersion).isNotEmpty()
        val extensions = api.getOpenSubsonicExtensions()
        assertThat(extensions).isNotEmpty()
        assertThat(extensions).contains("formPost")
    }

    @Test
    fun `library browsing returns scanned tracks`() = runTest {
        val artists = api.getArtists()
        assertThat(artists).isNotEmpty()
        val albums = api.getAlbumList2(AlbumListType.Newest, size = 10)
        assertThat(albums).isNotEmpty()
        val album = api.getAlbum(albums.first().id)
        assertThat(album).isNotNull()
        assertThat(album!!.songs).isNotEmpty()
        val song = api.getSong(album.songs.first().id)
        assertThat(song?.title).isNotEmpty()
    }

    @Test
    fun `search finds test tracks`() = runTest {
        val result = api.search3("Moss")
        assertThat(result.artists.map { it.name }).contains("Moss Ensemble")
    }

    @Test
    fun `stream supports http range requests`() = runTest {
        val songs = api.search3("", songCount = 5).songs
        assumeTrue("no songs on server", songs.isNotEmpty())
        val url = api.streamUrl(songs.first().id)
        val request = Request.Builder()
            .url(url)
            .header("Range", "bytes=0-1023")
            .build()
        client.newCall(request).execute().use { response ->
            assertThat(response.code).isEqualTo(206)
            assertThat(response.header("Content-Range")).isNotNull()
            assertThat(response.body?.bytes()?.size).isAtMost(1024)
        }
    }

    @Test
    fun `cover art is served as an image`() = runTest {
        val songs = api.search3("Fern", songCount = 5).songs
        assumeTrue("no songs on server", songs.isNotEmpty())
        val coverId = songs.first().coverArtId
        assumeTrue("no cover art", coverId != null)
        val response = client.newCall(Request.Builder().url(api.coverArtUrl(coverId!!, 128)).build()).execute()
        response.use {
            assertThat(it.code).isEqualTo(200)
            assertThat(it.header("Content-Type")).contains("image")
        }
    }

    @Test
    fun `lyrics endpoint returns synced lines`() = runTest {
        val songs = api.search3("Fern", songCount = 5).songs
        assumeTrue("no songs on server", songs.isNotEmpty())
        val lyrics = api.getLyricsBySongId(songs.first().id)
        assertThat(lyrics).isNotNull()
        assertThat(lyrics!!.synced).isTrue()
        assertThat(lyrics.lines).isNotEmpty()
        assertThat(lyrics.lines.first().startMs).isEqualTo(0L)
    }
}

package dev.tyrknay.moss.core.network

import com.google.common.truth.Truth.assertThat
import dev.tyrknay.moss.core.model.AuthMode
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Before
import org.junit.Test

class SubsonicApiTest {

    private lateinit var server: MockWebServer
    private lateinit var api: SubsonicApi
    private lateinit var sessionStore: SubsonicSessionStore

    private val json = Json { ignoreUnknownKeys = true; isLenient = true; coerceInputValues = true; explicitNulls = false }

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        sessionStore = SubsonicSessionStore()
        sessionStore.session = SubsonicSession(
            serverUrl = server.url("/"),
            username = "demo",
            secret = "sesame",
            authMode = AuthMode.TOKEN,
        )
        val client = OkHttpClient.Builder()
            .addInterceptor(SubsonicAuthInterceptor(sessionStore))
            .build()
        api = SubsonicApi(client, json, sessionStore)
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun `ping sends auth parameters and maps server info`() = runTest {
        server.enqueue(MockResponse().setBody(fixture("ping.json")))
        val info = api.ping()

        val request = server.takeRequest()
        assertThat(request.path).startsWith("/rest/ping.view?")
        val url = request.requestUrl!!
        assertThat(url.queryParameter("u")).isEqualTo("demo")
        assertThat(url.queryParameter("v")).isEqualTo("1.16.1")
        assertThat(url.queryParameter("c")).isEqualTo("Moss")
        assertThat(url.queryParameter("f")).isEqualTo("json")
        assertThat(url.queryParameter("s")).hasLength(16)
        assertThat(url.queryParameter("t")).isNotNull()
        assertThat(info.serverType).isEqualTo("navidrome")
        assertThat(info.openSubsonic).isTrue()
    }

    @Test
    fun `api key auth omits user and token`() = runTest {
        sessionStore.session = sessionStore.requireSession().copy(authMode = AuthMode.API_KEY, secret = "key-123")
        server.enqueue(MockResponse().setBody(fixture("ping.json")))
        api.ping()
        val url = server.takeRequest().requestUrl!!
        assertThat(url.queryParameter("apiKey")).isEqualTo("key-123")
        assertThat(url.queryParameter("u")).isNull()
        assertThat(url.queryParameter("t")).isNull()
    }

    @Test
    fun `search3 maps artists albums and songs`() = runTest {
        server.enqueue(MockResponse().setBody(fixture("search3.json")))
        val result = api.search3("fern")

        assertThat(result.artists).hasSize(1)
        assertThat(result.artists.first().name).isEqualTo("Moss Ensemble")
        assertThat(result.artists.first().starred).isTrue()
        assertThat(result.albums.first().name).isEqualTo("Quiet Hours")
        assertThat(result.albums.first().durationMs).isEqualTo(420_000L)
        assertThat(result.songs).hasSize(1)
        val song = result.songs.first()
        assertThat(song.title).isEqualTo("Fern")
        assertThat(song.durationMs).isEqualTo(210_000L)
        assertThat(song.albumId).isEqualTo("al-1")
        assertThat(song.coverArtId).isEqualTo("al-1")
        assertThat(song.starred).isTrue()
        assertThat(song.userRating).isEqualTo(4)
    }

    @Test
    fun `structured lyrics keep timestamps and offset`() = runTest {
        server.enqueue(MockResponse().setBody(fixture("lyrics.json")))
        val lyrics = api.getLyricsBySongId("so-1")

        assertThat(lyrics).isNotNull()
        assertThat(lyrics!!.synced).isTrue()
        assertThat(lyrics.offsetMs).isEqualTo(-100L)
        assertThat(lyrics.lines.map { it.startMs }).containsExactly(0L, 1900L).inOrder()
        assertThat(lyrics.lines.map { it.text }).containsExactly("First line", "Second line").inOrder()
    }

    @Test
    fun `server error becomes SubsonicException with code`() = runTest {
        server.enqueue(MockResponse().setBody(fixture("error.json")))
        val error = runCatching { api.ping() }.exceptionOrNull()

        assertThat(error).isInstanceOf(SubsonicException::class.java)
        assertThat((error as SubsonicException).code).isEqualTo(40)
    }

    private fun fixture(name: String): String =
        javaClass.classLoader!!.getResource("fixtures/$name")!!.readText()
}

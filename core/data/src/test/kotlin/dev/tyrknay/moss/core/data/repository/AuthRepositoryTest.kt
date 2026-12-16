package dev.tyrknay.moss.core.data.repository

import com.google.common.truth.Truth.assertThat
import dev.tyrknay.moss.core.data.security.CredentialStore
import dev.tyrknay.moss.core.data.security.StoredCredentials
import dev.tyrknay.moss.core.model.AuthMode
import dev.tyrknay.moss.core.network.SubsonicApi
import dev.tyrknay.moss.core.network.SubsonicAuthInterceptor
import dev.tyrknay.moss.core.network.SubsonicException
import dev.tyrknay.moss.core.network.SubsonicSessionStore
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Before
import org.junit.Test

class AuthRepositoryTest {

    private lateinit var server: MockWebServer
    private lateinit var repository: AuthRepository
    private lateinit var credentialStore: InMemoryCredentialStore
    private lateinit var sessionStore: SubsonicSessionStore

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        sessionStore = SubsonicSessionStore()
        val json = Json { ignoreUnknownKeys = true }
        val client = OkHttpClient.Builder()
            .addInterceptor(SubsonicAuthInterceptor(sessionStore))
            .build()
        val api = SubsonicApi(client, json, sessionStore)
        credentialStore = InMemoryCredentialStore()
        repository = AuthRepository(api, sessionStore, credentialStore)
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun `login stores credentials and discovers extensions`() = runTest {
        server.enqueue(MockResponse().setBody(fixture("ping.json")))
        server.enqueue(MockResponse().setBody(fixture("extensions.json")))

        val result = repository.login(server.url("/").toString(), " demo ", "sesame", AuthMode.TOKEN)

        assertThat(result.isSuccess).isTrue()
        val info = result.getOrThrow()
        assertThat(info.serverType).isEqualTo("navidrome")
        assertThat(info.extensions).containsExactly("songLyrics", "apiKeyAuthentication", "formPost")
        assertThat(info.supportsSongLyrics).isTrue()
        assertThat(credentialStore.saved?.username).isEqualTo("demo")
        assertThat(credentialStore.saved?.secret).isEqualTo("sesame")
        assertThat(sessionStore.requireSession().serverInfo).isEqualTo(info)
    }

    @Test
    fun `login failure clears session and stores nothing`() = runTest {
        server.enqueue(MockResponse().setBody(fixture("error.json")))

        val result = repository.login(server.url("/").toString(), "demo", "wrong", AuthMode.TOKEN)

        assertThat(result.isFailure).isTrue()
        assertThat(result.exceptionOrNull()).isInstanceOf(SubsonicException::class.java)
        assertThat((result.exceptionOrNull() as SubsonicException).code).isEqualTo(40)
        assertThat(sessionStore.session).isNull()
        assertThat(credentialStore.saved).isNull()
    }

    @Test
    fun `restore falls back to cached session when server is down`() = runTest {
        credentialStore.saved = StoredCredentials(
            serverUrl = server.url("/").toString().trimEnd('/'),
            username = "demo",
            secret = "sesame",
            authMode = AuthMode.TOKEN,
            apiVersion = "1.16.1",
            serverVersion = "0.54.2",
            serverType = "navidrome",
            openSubsonic = true,
            extensions = listOf("songLyrics"),
        )
        server.enqueue(MockResponse().setResponseCode(500))

        repository.restore()

        val state = repository.state.value
        assertThat(state).isInstanceOf(AuthState.LoggedIn::class.java)
        assertThat((state as AuthState.LoggedIn).offline).isTrue()
        assertThat(state.serverInfo?.supportsSongLyrics).isTrue()
    }

    @Test
    fun `illegal cleartext public host is rejected`() = runTest {
        val result = repository.login("http://music.example.com", "demo", "sesame", AuthMode.TOKEN)
        assertThat(result.isFailure).isTrue()
        assertThat(result.exceptionOrNull()?.message).contains("Cleartext")
        assertThat(server.requestCount).isEqualTo(0)
    }

    private fun fixture(name: String): String =
        javaClass.classLoader!!.getResource("fixtures/$name")!!.readText()
}

private class InMemoryCredentialStore : CredentialStore {
    var saved: StoredCredentials? = null
    override suspend fun save(credentials: StoredCredentials) {
        saved = credentials
    }

    override suspend fun load(): StoredCredentials? = saved

    override suspend fun clear() {
        saved = null
    }
}

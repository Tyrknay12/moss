package dev.tyrknay.moss.core.data.download

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okio.Buffer
import org.junit.After
import org.junit.Before
import org.junit.Test
import java.io.File
import java.util.UUID

class FileDownloaderTest {

    private lateinit var server: MockWebServer
    private lateinit var dir: File
    private lateinit var downloader: FileDownloader

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        dir = File("build/test-downloads/${UUID.randomUUID()}").apply { mkdirs() }
        downloader = FileDownloader(OkHttpClient())
    }

    @After
    fun tearDown() {
        server.shutdown()
        dir.deleteRecursively()
    }

    private fun body(bytes: ByteArray): Buffer = Buffer().write(bytes)

    @Test
    fun `downloads and renames`() = runTest {
        val payload = ByteArray(8192) { it.toByte() }
        server.enqueue(MockResponse().setBody(body(payload)))
        val part = File(dir, "a.part")
        val target = File(dir, "a.mp3")
        var progress = 0L

        val result = downloader.download(server.url("/song").toString(), part, target) { done, _ ->
            progress = done
        }

        assertThat(result.isSuccess).isTrue()
        assertThat(target.readBytes()).isEqualTo(payload)
        assertThat(part.exists()).isFalse()
        assertThat(progress).isEqualTo(payload.size.toLong())
    }

    @Test
    fun `resumes a partial file`() = runTest {
        val full = ByteArray(10_000) { (it % 251).toByte() }
        val existing = 4_000
        val part = File(dir, "b.part").apply { writeBytes(full.copyOfRange(0, existing)) }
        server.enqueue(
            MockResponse()
                .setResponseCode(206)
                .setHeader("Content-Range", "bytes $existing-${full.size - 1}/${full.size}")
                .setBody(body(full.copyOfRange(existing, full.size))),
        )

        val result = downloader.download(server.url("/song").toString(), part, File(dir, "b.mp3"))

        assertThat(result.isSuccess).isTrue()
        assertThat(File(dir, "b.mp3").readBytes()).isEqualTo(full)
        assertThat(server.takeRequest().getHeader("Range")).isEqualTo("bytes=$existing-")
    }

    @Test
    fun `restarts when the server ignores range`() = runTest {
        val full = ByteArray(5_000) { 7 }
        val part = File(dir, "c.part").apply { writeBytes(ByteArray(1_000)) }
        server.enqueue(MockResponse().setBody(body(full)))

        val result = downloader.download(server.url("/song").toString(), part, File(dir, "c.mp3"))

        assertThat(result.isSuccess).isTrue()
        assertThat(File(dir, "c.mp3").readBytes()).isEqualTo(full)
    }

    @Test
    fun `rejects a mismatched content range`() = runTest {
        val part = File(dir, "d.part").apply { writeBytes(ByteArray(1_000)) }
        server.enqueue(
            MockResponse()
                .setResponseCode(206)
                .setHeader("Content-Range", "bytes 500-1499/1500")
                .setBody(body(ByteArray(1_000))),
        )

        val result = downloader.download(server.url("/song").toString(), part, File(dir, "d.mp3"))

        assertThat(result.isFailure).isTrue()
        assertThat(part.exists()).isFalse()
    }

    @Test
    fun `http error fails without creating the target`() = runTest {
        server.enqueue(MockResponse().setResponseCode(500))
        val target = File(dir, "f.mp3")

        val result = downloader.download(server.url("/song").toString(), File(dir, "f.part"), target)

        assertThat(result.isFailure).isTrue()
        assertThat(target.exists()).isFalse()
    }
}

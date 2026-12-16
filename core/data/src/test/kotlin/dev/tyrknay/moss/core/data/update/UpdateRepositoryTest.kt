package dev.tyrknay.moss.core.data.update

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import java.io.File

class UpdateRepositoryTest {

    @Test
    fun `newer version code is detected`() {
        assertThat(UpdateRepository.isNewer(remote = 2, current = 1)).isTrue()
        assertThat(UpdateRepository.isNewer(remote = 1, current = 1)).isFalse()
        assertThat(UpdateRepository.isNewer(remote = 1, current = 2)).isFalse()
    }

    @Test
    fun `manifest is parsed and unknown fields are ignored`() {
        val manifest = parseUpdateManifest(
            """
            {"versionCode":7,"versionName":"1.1.0","apkUrl":"https://example.com/moss.apk",
             "sha256":"abc","notes":"Faster scrolling","minSdk":28}
            """.trimIndent(),
        )
        assertThat(manifest.versionCode).isEqualTo(7)
        assertThat(manifest.versionName).isEqualTo("1.1.0")
        assertThat(manifest.apkUrl).isEqualTo("https://example.com/moss.apk")
        assertThat(manifest.sha256).isEqualTo("abc")
        assertThat(manifest.notes).isEqualTo("Faster scrolling")
    }

    @Test
    fun `manifest works without optional fields`() {
        val manifest = parseUpdateManifest(
            """{"versionCode":3,"versionName":"1.0.3","apkUrl":"https://example.com/a.apk"}""",
        )
        assertThat(manifest.sha256).isNull()
        assertThat(manifest.notes).isNull()
    }

    @Test
    fun `sha256 matches a known vector`() {
        val file = File.createTempFile("moss-sha", ".txt")
        try {
            file.writeText("abc")
            assertThat(sha256(file)).isEqualTo("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad")
        } finally {
            file.delete()
        }
    }
}

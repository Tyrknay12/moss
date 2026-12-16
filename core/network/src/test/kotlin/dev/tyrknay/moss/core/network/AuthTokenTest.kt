package dev.tyrknay.moss.core.network

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class AuthTokenTest {

    @Test
    fun `token matches the Subsonic example vector`() {
        assertThat(AuthToken.token("sesame", "c19b2d"))
            .isEqualTo("26719a1196d2a940705a59634eb18eab")
    }

    @Test
    fun `salt is 16 hex characters`() {
        val salt = AuthToken.newSalt()
        assertThat(salt).hasLength(16)
        assertThat(salt).matches("[0-9a-f]{16}")
    }

    @Test
    fun `different salts produce different tokens`() {
        assertThat(AuthToken.token("secret", "aaaaaaaa")).isNotEqualTo(AuthToken.token("secret", "bbbbbbbb"))
    }
}

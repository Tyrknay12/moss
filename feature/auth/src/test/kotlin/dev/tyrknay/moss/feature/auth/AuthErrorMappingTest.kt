package dev.tyrknay.moss.feature.auth

import com.google.common.truth.Truth.assertThat
import dev.tyrknay.moss.core.network.SubsonicException
import org.junit.Test

class AuthErrorMappingTest {

    @Test
    fun `invalid api key is not reported as unsupported`() {
        assertThat(SubsonicException(44, "Invalid API key").toAuthError())
            .isEqualTo(AuthError.INVALID_API_KEY)
    }

    @Test
    fun `unsupported mechanisms map to auth unsupported`() {
        assertThat(SubsonicException(42, "not supported").toAuthError())
            .isEqualTo(AuthError.AUTH_UNSUPPORTED)
        assertThat(SubsonicException(43, "conflicting").toAuthError())
            .isEqualTo(AuthError.AUTH_UNSUPPORTED)
    }

    @Test
    fun `wrong password maps to wrong credentials`() {
        assertThat(SubsonicException(40, "Wrong username or password").toAuthError())
            .isEqualTo(AuthError.WRONG_CREDENTIALS)
    }

    @Test
    fun `network failure maps to unreachable`() {
        assertThat(SubsonicException(-2, "Network error").toAuthError())
            .isEqualTo(AuthError.UNREACHABLE)
    }
}

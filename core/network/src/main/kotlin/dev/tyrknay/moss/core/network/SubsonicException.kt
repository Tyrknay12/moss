package dev.tyrknay.moss.core.network

/** Failures surfaced by the Subsonic client. [code] is the server error code when available. */
class SubsonicException(
    val code: Int,
    message: String,
    cause: Throwable? = null,
) : Exception(message, cause)

object SubsonicError {
    const val NOT_CONFIGURED = -1
    const val NETWORK = -2
    const val INVALID_RESPONSE = -3
    const val HTTP = -4

    // Server codes from the Subsonic API.
    const val WRONG_CREDENTIALS = 40
    const val TOKEN_AUTH_UNSUPPORTED = 41
    const val AUTH_MECHANISM_UNSUPPORTED = 42
    const val CONFLICTING_AUTH = 43
    const val NOT_AUTHORIZED = 50
    const val NOT_FOUND = 70
}

package dev.tyrknay.moss.core.network

import dev.tyrknay.moss.core.model.AuthMode
import okhttp3.HttpUrl

/**
 * Adds Subsonic authentication and client parameters to a request.
 * Shared by the OkHttp interceptor and by media URLs that leave the app
 * (Cast receivers cannot use our interceptor).
 */
fun HttpUrl.Builder.applySubsonicAuth(
    session: SubsonicSession,
    includeJsonFormat: Boolean = true,
    existing: HttpUrl? = null,
): HttpUrl.Builder {
    fun has(name: String): Boolean = existing?.queryParameter(name) != null
    when (session.authMode) {
        AuthMode.API_KEY -> {
            if (!has("apiKey")) addQueryParameter("apiKey", session.secret)
        }
        AuthMode.TOKEN -> {
            if (!has("t")) {
                val salt = AuthToken.newSalt()
                addQueryParameter("u", session.username)
                addQueryParameter("s", salt)
                addQueryParameter("t", AuthToken.token(session.secret, salt))
            }
        }
    }
    if (!has("v")) addQueryParameter("v", SubsonicApi.API_VERSION)
    if (!has("c")) addQueryParameter("c", SubsonicApi.CLIENT_NAME)
    if (includeJsonFormat && !has("f")) addQueryParameter("f", "json")
    return this
}

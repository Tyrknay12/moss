package dev.tyrknay.moss.core.network

import dev.tyrknay.moss.core.model.AuthMode
import okhttp3.Interceptor
import okhttp3.Response

/**
 * Adds Subsonic authentication and client parameters to every REST request.
 * Works for API calls, media streams, cover art and downloads because they all
 * share this OkHttp client.
 */
class SubsonicAuthInterceptor(
    private val sessionStore: SubsonicSessionStore,
) : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val session = sessionStore.session ?: return chain.proceed(request)
        val url = request.url
        if (!url.encodedPath.contains("/rest/")) return chain.proceed(request)
        if (url.scheme == "http" && !PrivateAddressGuard.isPrivateHost(url.host)) {
            throw java.io.IOException("Cleartext HTTP is not allowed for ${url.host}")
        }

        val builder = url.newBuilder()
        when (session.authMode) {
            AuthMode.API_KEY -> {
                if (url.queryParameter("apiKey") == null) {
                    builder.addQueryParameter("apiKey", session.secret)
                }
            }
            AuthMode.TOKEN -> {
                if (url.queryParameter("t") == null) {
                    val salt = AuthToken.newSalt()
                    builder.addQueryParameter("u", session.username)
                    builder.addQueryParameter("s", salt)
                    builder.addQueryParameter("t", AuthToken.token(session.secret, salt))
                }
            }
        }
        if (url.queryParameter("v") == null) builder.addQueryParameter("v", SubsonicApi.API_VERSION)
        if (url.queryParameter("c") == null) builder.addQueryParameter("c", SubsonicApi.CLIENT_NAME)
        if (url.queryParameter("f") == null) builder.addQueryParameter("f", "json")

        return chain.proceed(request.newBuilder().url(builder.build()).build())
    }
}

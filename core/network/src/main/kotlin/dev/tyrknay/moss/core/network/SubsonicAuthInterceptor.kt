package dev.tyrknay.moss.core.network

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

        val builder = url.newBuilder().applySubsonicAuth(session, existing = url)
        return chain.proceed(request.newBuilder().url(builder.build()).build())
    }
}

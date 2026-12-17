package dev.tyrknay.moss.core.network

import okhttp3.Interceptor
import okhttp3.Request
import okhttp3.Response
import timber.log.Timber
import java.io.IOException

/**
 * One retry for idempotent API GETs. After a timeout OkHttp has already dropped
 * the broken connection, so the retry opens a fresh one - this recovers from
 * stale pooled sockets after a VPN or network switch.
 */
class RetryOnTimeoutInterceptor : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val marked = request.header(RETRY_HEADER) != null && request.method == "GET"
        if (!marked) return chain.proceed(request)
        val clean = request.newBuilder().removeHeader(RETRY_HEADER).build()
        return try {
            chain.proceed(clean)
        } catch (first: IOException) {
            Timber.i(
                first,
                "Retrying %s once after %s (%s) at %s",
                clean.url.encodedPath,
                first.javaClass.simpleName,
                first.message,
                clean.url.host,
            )
            chain.proceed(clean)
        }
    }

    companion object {
        const val RETRY_HEADER = "X-Moss-Retry"
    }
}

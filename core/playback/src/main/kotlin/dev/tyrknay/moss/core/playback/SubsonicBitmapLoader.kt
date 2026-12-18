package dev.tyrknay.moss.core.playback

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.util.BitmapLoader
import androidx.media3.common.util.UnstableApi
import android.util.LruCache
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.SettableFuture
import okhttp3.Call
import okhttp3.Callback
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.IOException

/**
 * Loads cover art for the media notification through the shared OkHttp client,
 * so Subsonic authentication is applied by the interceptor and no secret ever
 * appears in the artwork URI.
 */
@OptIn(UnstableApi::class)
class SubsonicBitmapLoader(
    private val client: OkHttpClient,
    private val maxSizePx: Int = 512,
) : BitmapLoader {

    private val cache = LruCache<String, Bitmap>(4)

    override fun loadBitmap(uri: Uri): ListenableFuture<Bitmap> {
        cache.get(uri.toString())?.let { return Futures.immediateFuture(it) }
        val future = SettableFuture.create<Bitmap>()
        val request = Request.Builder().url(uri.toString()).build()
        client.newCall(request).enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                future.setException(e)
            }

            override fun onResponse(call: Call, response: Response) {
                response.use {
                    try {
                        val bytes = it.body?.bytes() ?: throw IOException("Empty artwork")
                        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
                        val options = BitmapFactory.Options().apply {
                            inSampleSize = sampleSize(bounds.outWidth, bounds.outHeight, maxSizePx)
                        }
                        val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
                        if (bitmap != null) {
                            cache.put(uri.toString(), bitmap)
                            future.set(bitmap)
                        } else {
                            future.setException(IOException("Cannot decode artwork"))
                        }
                    } catch (e: Exception) {
                        future.setException(e)
                    }
                }
            }
        })
        return future
    }

    override fun decodeBitmap(data: ByteArray): ListenableFuture<Bitmap> {
        val future = SettableFuture.create<Bitmap>()
        try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(data, 0, data.size, bounds)
            val options = BitmapFactory.Options().apply {
                inSampleSize = sampleSize(bounds.outWidth, bounds.outHeight, maxSizePx)
            }
            val bitmap = BitmapFactory.decodeByteArray(data, 0, data.size, options)
            if (bitmap != null) future.set(bitmap) else future.setException(IOException("Cannot decode artwork"))
        } catch (e: Exception) {
            future.setException(e)
        }
        return future
    }

    override fun supportsMimeType(mimeType: String): Boolean = mimeType.startsWith("image/")

    private fun sampleSize(width: Int, height: Int, target: Int): Int {
        var sample = 1
        var w = width
        var h = height
        while (w / 2 >= target || h / 2 >= target) {
            sample *= 2
            w /= 2
            h /= 2
        }
        return sample
    }
}

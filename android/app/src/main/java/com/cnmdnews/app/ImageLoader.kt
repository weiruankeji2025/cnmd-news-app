package com.cnmdnews.app

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Handler
import android.os.Looper
import android.util.LruCache
import android.widget.ImageView
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors

/** Minimal image loader: memory LRU cache + background download. No third-party deps. */
object ImageLoader {
    private val cache = LruCache<String, Bitmap>(32 * 1024 * 1024)
    private val pool = Executors.newFixedThreadPool(4)
    private val main = Handler(Looper.getMainLooper())

    fun cacheBytes(): Long = cache.size().toLong()
    fun clearCache() = cache.evictAll()

    fun load(url: String?, imageView: ImageView) {
        // 无图模式 / 仅 WiFi 加载图(设置页): 不允许时直接隐藏, 不发请求
        if (url.isNullOrEmpty() || !Settings.imagesAllowed(imageView.context)) {
            imageView.visibility = ImageView.GONE
            return
        }
        imageView.tag = url
        cache.get(url)?.let {
            imageView.setImageBitmap(it)
            imageView.visibility = ImageView.VISIBLE
            return
        }
        imageView.setImageBitmap(null)
        imageView.visibility = ImageView.VISIBLE
        fetch(url) { bmp ->
            if (bmp != null && imageView.tag == url) imageView.setImageBitmap(bmp)
        }
    }

    fun fetch(url: String, onDone: (Bitmap?) -> Unit) {
        cache.get(url)?.let { onDone(it); return }
        pool.execute {
            var bmp: Bitmap? = null
            try {
                val conn = URL(url).openConnection() as HttpURLConnection
                conn.connectTimeout = 15000
                conn.readTimeout = 20000
                conn.setRequestProperty("User-Agent", "CNMDNews-Android/0.6.0")
                conn.inputStream.use { bmp = BitmapFactory.decodeStream(it) }
                conn.disconnect()
            } catch (_: Exception) {
                bmp = null
            }
            if (bmp != null) cache.put(url, bmp)
            val result = bmp
            main.post { onDone(result) }
        }
    }
}

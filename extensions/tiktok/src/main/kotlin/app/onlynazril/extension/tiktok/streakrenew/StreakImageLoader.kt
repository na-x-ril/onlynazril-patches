package app.onlynazril.extension.tiktok.streakrenew

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.drawable.AnimatedImageDrawable
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.content.res.Resources
import android.os.Build
import android.widget.ImageView

import app.onlynazril.extension.tiktok.internal.Debug
import app.onlynazril.extension.tiktok.settings.HandleSettings

import java.io.ByteArrayOutputStream
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.Collections
import java.util.concurrent.Executors
import java.util.concurrent.ConcurrentHashMap

/**
 * Minimal animated image loading for the streak pickers: memory + file cache, background fetch.
 *
 * The extension ships no image library. Animation comes from the platform `ImageDecoder`, which
 * decodes GIF and animated WebP into an [AnimatedImageDrawable] that the row starts as soon as it
 * lands. Below API 28 a still first frame is decoded instead, through the same cache.
 *
 * Views recycle, so every load tags the view with its url and drops a late drawable whose tag no
 * longer matches. A failed fetch leaves the placeholder the caller set; it never throws into
 * the row. The memory cache stores drawables, so eviction must also stop them: [trimMemory]
 * stops evicted animations instead of letting them keep ticking off-screen.
 */
object StreakImageLoader {
    private const val MAX_MEMORY_ENTRIES = 48
    private const val MAX_DISK_FILES = 192
    private const val MAX_IMAGE_BYTES = 4 * 1024 * 1024
    private const val CONNECT_TIMEOUT_MS = 8_000
    private const val READ_TIMEOUT_MS = 15_000

    // Access-ordered so the eldest entry is the least recently used drawable.
    private val memory: MutableMap<String, Drawable> = Collections.synchronizedMap(
        LinkedHashMap<String, Drawable>(MAX_MEMORY_ENTRIES, 0.75f, true),
    )

    private val executor = Executors.newFixedThreadPool(3)

    private val inFlight: MutableSet<String> = ConcurrentHashMap.newKeySet()

    /** Loads [url] into [view], keeping whatever placeholder is already there until it lands. */
    @JvmStatic
    fun loadInto(view: ImageView, url: String?) {
        if (url.isNullOrBlank()) return
        view.tag = url
        synchronized(memory) {
            val cached = memory[url]
            if (cached != null) {
                attach(view, cached)
                return
            }
        }
        if (!inFlight.add(url)) return
        executor.execute {
            var drawable: Drawable? = null
            try {
                drawable = fetch(url)
            } catch (failure: Throwable) {
                Debug.warn("streak renew: image fetch failed", failure)
            } finally {
                inFlight.remove(url)
            }
            if (drawable == null) return@execute
            synchronized(memory) {
                memory[url] = drawable
                trimMemory()
            }
            view.post {
                if (view.tag == url) attach(view, drawable)
            }
        }
    }

    /** Sets [drawable] on [view] and starts it when it is animated. */
    private fun attach(view: ImageView, drawable: Drawable) {
        view.setImageDrawable(drawable)
        if (drawable is AnimatedImageDrawable) {
            try {
                drawable.start()
            } catch (_: Throwable) {
            }
        }
    }

    /** Drops least-recently-used entries until the memory cache is back under its bound. */
    private fun trimMemory() {
        while (memory.size > MAX_MEMORY_ENTRIES) {
            val eldest = memory.keys.firstOrNull() ?: return
            val removed = memory.remove(eldest)
            if (removed is AnimatedImageDrawable) {
                try {
                    removed.stop()
                } catch (_: Throwable) {
                }
            }
        }
    }

    private fun fetch(url: String): Drawable? {
        val cachedFile = diskFile(url)
        if (cachedFile != null && cachedFile.isFile && cachedFile.length() > 0L) {
            val decoded = decodeFile(cachedFile)
            if (decoded != null) return decoded
        }
        val connection = (URL(url).openConnection() as? HttpURLConnection) ?: return null
        connection.connectTimeout = CONNECT_TIMEOUT_MS
        connection.readTimeout = READ_TIMEOUT_MS
        connection.instanceFollowRedirects = true
        connection.setRequestProperty("User-Agent", "TikTok")
        return try {
            if (connection.responseCode !in 200..299) return null
            if (connection.contentLengthLong > MAX_IMAGE_BYTES) return null
            val bytes = readLimited(connection) ?: return null
            if (cachedFile != null) {
                try {
                    cachedFile.outputStream().use { it.write(bytes) }
                    trimDisk()
                } catch (_: Throwable) {
                }
            }
            decodeBytes(bytes)
        } finally {
            connection.disconnect()
        }
    }

    /** Reads the response body, or returns null when it exceeds [MAX_IMAGE_BYTES]. */
    private fun readLimited(connection: HttpURLConnection): ByteArray? {
        return connection.inputStream.use { input ->
            val output = ByteArrayOutputStream()
            val buffer = ByteArray(8 * 1024)
            var total = 0
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                total += read
                if (total > MAX_IMAGE_BYTES) return null
                output.write(buffer, 0, read)
            }
            output.toByteArray()
        }
    }

    private fun decodeFile(file: File): Drawable? {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val source = ImageDecoder.createSource(file)
                val drawable = ImageDecoder.decodeDrawable(source)
                drawable
            } else {
                BitmapFactory.decodeFile(file.absolutePath)?.let { bitmap ->
                    BitmapDrawable(bitmapDrawableResources(), bitmap)
                }
            }
        } catch (_: Throwable) {
            try {
                BitmapFactory.decodeFile(file.absolutePath)?.let { bitmap ->
                    BitmapDrawable(bitmapDrawableResources(), bitmap)
                }
            } catch (_: Throwable) {
                null
            }
        }
    }

    private fun decodeBytes(bytes: ByteArray): Drawable? {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val source = ImageDecoder.createSource(bytes, 0, bytes.size)
                ImageDecoder.decodeDrawable(source)
            } else {
                val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return null
                BitmapDrawable(bitmapDrawableResources(), bitmap)
            }
        } catch (_: Throwable) {
            val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return null
            BitmapDrawable(bitmapDrawableResources(), bitmap)
        }
    }

    private fun bitmapDrawableResources(): Resources {
        val context = HandleSettings.appContext()
            ?: throw IllegalStateException("no app context")
        return context.resources
    }

    private fun diskFile(url: String): File? {
        return try {
            val dir = File(appCacheDir(), "streak-images")
            if (!dir.exists()) dir.mkdirs()
            File(dir, Integer.toHexString(url.hashCode()) + "-" + url.length)
        } catch (_: Throwable) {
            null
        }
    }

    /** Keeps the on-disk cache bounded by removing the oldest files first. */
    private fun trimDisk() {
        val dir = File(appCacheDir(), "streak-images")
        val files = dir.listFiles() ?: return
        if (files.size <= MAX_DISK_FILES) return
        files.sortBy { file -> file.lastModified() }
        val excess = files.size - MAX_DISK_FILES
        for (index in 0 until excess) {
            try {
                files[index].delete()
            } catch (_: Throwable) {
            }
        }
    }

    private fun appCacheDir(): File {
        val context = HandleSettings.appContext()
            ?: throw IllegalStateException("no app context")
        return context.cacheDir
    }
}

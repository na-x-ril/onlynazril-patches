@file:JvmName("CustomFontSettings")
@file:Suppress("PLATFORM_CLASS_MAPPED_TO_KOTLIN")

package app.onlynazril.extension.tiktok.settings

import android.content.Context
import android.content.SharedPreferences
import android.database.Cursor
import android.graphics.Typeface
import android.net.Uri
import android.os.Environment
import android.provider.OpenableColumns

import org.json.JSONArray

import java.io.ByteArrayOutputStream
import java.io.Closeable
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.lang.Long as JavaLong
import java.util.ArrayList
import java.util.Arrays
import java.util.Comparator
import java.util.concurrent.locks.ReentrantLock
import java.util.regex.Pattern

import app.onlynazril.extension.tiktok.internal.Debug

/**
 * The custom-font switch, the imported fonts, and the one in use.
 *
 * An imported font is copied into the app's own files directory,
 * where the extension reads it without a permission. The settings
 * backup carries the file's bytes, gzipped, so a reinstall or another
 * device gets the face back without the storage surviving by itself.
 *
 * The face is loaded once and cached until the switch, selection or
 * directory changes, because the factory is asked for a face on every
 * text the app lays out, and a font file is not something to read per
 * layout.
 */
private const val PREFS = "tiktokHandle_prefs"
private const val KEY_ENABLED = "custom_font_enabled"
private const val KEY_NAMES = "custom_font_names"
private const val KEY_SELECTED = "custom_font_selected"

/** Where the working copy lives: the app's own directory, no permission needed. */
private const val FONTS_DIRECTORY = "fonts"

@Volatile
private var served: Typeface? = null

/** The font directory and its listing, resolved once: this path runs on every text render. */
@Volatile
private var cachedDir: File? = null
@Volatile
private var cachedNames: List<String>? = null
@Volatile
private var cachedAt = 0L
@Volatile
private var migrated = false
private const val LIST_TTL_MS = 2000L

/** The heaviest font a backup carries; a bigger file stays on its own device. */
private const val MAX_BACKUP_BYTES = 8L * 1024 * 1024

@Volatile
private var enabledCache: Boolean? = null
@Volatile
private var warming = false

private val WARM_LOCK = ReentrantLock()
private val SERVED_LOCK = ReentrantLock()

/**
 * Loads the switch off the main thread. The first SharedPreferences read costs a few hundred
 * milliseconds on a cold start, and the font is asked for during the splash.
 */
fun warm(ctx: Context?) {
    if (ctx == null || enabledCache != null || warming) return
    val app = ctx.applicationContext ?: ctx
    WARM_LOCK.lock()
    try {
        if (enabledCache != null || warming) return
        warming = true
    } finally {
        WARM_LOCK.unlock()
    }
    val thread = Thread(Runnable {
        try {
            val loaded = prefs(app).getBoolean(KEY_ENABLED, false)
            if (enabledCache == null) enabledCache = loaded
            names(app)
        } catch (_: Throwable) {
            if (enabledCache == null) enabledCache = false
        } finally {
            warming = false
        }
    }, "tiktok-font-warm")
    thread.isDaemon = true
    thread.start()
}

fun isEnabled(ctx: Context?): Boolean {
    if (ctx == null) return false
    val cached = enabledCache
    if (cached != null) return cached
    // Not loaded yet: do not block the render thread for it. The warm thread answers in a few
    // milliseconds and the faces that follow use it.
    warm(ctx)
    return false
}

fun isEnabled(): Boolean = isEnabled(appContext())

fun setEnabled(ctx: Context, value: Boolean) {
    enabledCache = value
    invalidateServed()
    prefs(ctx).edit().putBoolean(KEY_ENABLED, value).apply()
}

/**
 * The imported fonts the working directory holds, newest first. Read from the directory rather
 * than prefs, so a font is listed by what is actually here. Fonts an earlier build left under
 * Android/media are moved in on the first look.
 */
fun names(ctx: Context?): List<String> {
    if (ctx == null) return ArrayList()
    val now = System.currentTimeMillis()
    val cached = cachedNames
    if (cached != null && now - cachedAt < LIST_TTL_MS) return ArrayList(cached)
    if (!migrated) {
        migrated = true
        migrate(ctx)
    }
    val found = files(ctx)
    cachedNames = found
    cachedAt = now
    return ArrayList(found)
}

/** Every font the screen offers: the working directory, newest first. */
fun list(ctx: Context?): List<String> = names(ctx)

/** Whether a name is on the device: a file in the working directory. */
fun has(ctx: Context?, name: String?): Boolean {
    if (ctx == null || name == null) return false
    return File(fontsDir(ctx), name).isFile
}

/** Moves the fonts an earlier build wrote under Android/media into the working directory, once. */
private fun migrate(ctx: Context) {
    val directory = fontsDir(ctx)
    val legacy = legacyMediaDir(ctx)
    val old = legacy?.listFiles() ?: return
    for (file in old) {
        if (!isFontName(file.name)) continue
        val target = File(directory, file.name)
        if (target.exists() || !file.renameTo(target)) {
            try {
                copyFile(file, target)
            } catch (_: IOException) {
                continue
            }
        }
        deleteQuietly(file)
    }
}

private fun isFontName(name: String): Boolean {
    val lower = lowerAscii(name)
    return hasSuffix(lower, ".ttf") || hasSuffix(lower, ".otf")
}

private fun copyFile(source: File, target: File) {
    var input: FileInputStream? = null
    var output: FileOutputStream? = null
    try {
        input = FileInputStream(source)
        output = FileOutputStream(target)
        val buffer = ByteArray(8192)
        while (true) {
            val read = input.read(buffer)
            if (read <= 0) break
            output.write(buffer, 0, read)
        }
    } finally {
        closeQuietly(input)
        closeQuietly(output)
    }
}

/** The font the feature serves, or null while none picked or the picked one is gone. */
fun selected(ctx: Context?): String? {
    if (ctx == null) return null
    val names = names(ctx)
    if (names.isEmpty()) return null
    val name = prefs(ctx).getString(KEY_SELECTED, null)
    if (name != null && names.contains(name)) return name
    // After an install the selection is gone but the files are not: the newest is used.
    val newest = names[0]
    prefs(ctx).edit().putString(KEY_SELECTED, newest).apply()
    return newest
}

/** The stored name, without the newest-file fallback: what a backup should carry. */
fun storedSelection(ctx: Context?): String? {
    if (ctx == null) return null
    return prefs(ctx).getString(KEY_SELECTED, null)
}

fun select(ctx: Context?, name: String?) {
    if (ctx == null) return
    prefs(ctx).edit().putString(KEY_SELECTED, name).apply()
    invalidateServed()
}

/**
 * Copies a picked font into the working directory and makes it the one in use.
 *
 * A file that is not a working font is deleted again and leaves the list
 * alone, so a bad pick never disables what was imported before it.
 */
fun importFont(ctx: Context?, uri: Uri?): Boolean {
    if (ctx == null || uri == null) return false
    val name = sanitize(displayName(ctx, uri)) ?: return false

    val directory = fontsDir(ctx)
    if (!directory.isDirectory && !directory.mkdirs()) return false
    val target = File(directory, name)
    try {
        copy(ctx, uri, target)
    } catch (_: IOException) {
        deleteQuietly(target)
        return false
    }
    if (load(target) == null) {
        deleteQuietly(target)
        return false
    }

    val names = ArrayList(names(ctx))
    names.remove(name)
    names.add(0, name)
    saveNames(ctx, names)
    select(ctx, name)
    cachedNames = null
    invalidateServed()
    return true
}

/**
 * Writes font bytes a backup carries into the working directory and lists them again. Answers
 * the name it was stored under, or null when the bytes are not a working font, in which case
 * nothing is added.
 */
fun restore(ctx: Context?, name: String?, bytes: ByteArray?): String? {
    if (ctx == null || name == null || bytes == null || bytes.size == 0) return null
    val stored = sanitize(name) ?: return null
    val directory = fontsDir(ctx)
    if (!directory.isDirectory && !directory.mkdirs()) return null
    val target = File(directory, stored)
    try {
        write(target, bytes)
    } catch (_: IOException) {
        deleteQuietly(target)
        return null
    }
    if (load(target) == null) {
        deleteQuietly(target)
        return null
    }
    cachedNames = null
    invalidateServed()
    return stored
}

/** An imported font's bytes, for the settings backup. Null when the name is not a file here. */
fun bytes(ctx: Context?, name: String?): ByteArray? {
    if (ctx == null || name == null) return null
    val file = File(fontsDir(ctx), name)
    if (!file.isFile || file.length() > MAX_BACKUP_BYTES) return null
    var input: FileInputStream? = null
    try {
        input = FileInputStream(file)
        val out = ByteArrayOutputStream(file.length().toInt())
        val buffer = ByteArray(8192)
        while (true) {
            val read = input.read(buffer)
            if (read <= 0) break
            out.write(buffer, 0, read)
        }
        return out.toByteArray()
    } catch (_: IOException) {
        return null
    } catch (_: OutOfMemoryError) {
        return null
    } finally {
        closeQuietly(input)
    }
}

private fun write(target: File, bytes: ByteArray) {
    var out: FileOutputStream? = null
    try {
        out = FileOutputStream(target)
        out.write(bytes)
    } finally {
        closeQuietly(out)
    }
}

/**
 * Removes an imported font, its file, and the selection when it held it;
 * the newest import left becomes the one in use.
 */
fun deleteFont(ctx: Context?, name: String?) {
    if (ctx == null || name == null) return
    val names = ArrayList(names(ctx))
    deleteQuietly(File(fontsDir(ctx), name))
    deleteLegacyCopy(ctx, name)
    if (!names.remove(name)) {
        refresh()
        return
    }
    saveNames(ctx, names)
    if (name.equals(prefs(ctx).getString(KEY_SELECTED, null))) {
        if (names.isEmpty()) {
            prefs(ctx).edit().remove(KEY_SELECTED).apply()
        } else {
            select(ctx, names[0])
        }
    }
    refresh()
}

/** Removes every imported font and its file, and the selection with them. */
fun clearFonts(ctx: Context?) {
    if (ctx == null) return
    val files = fontsDir(ctx).listFiles()
    if (files != null) {
        for (file in files) {
            deleteQuietly(file)
        }
    }
    // A copy an earlier build left under Android/media would be migrated back in on the next
    // launch, so it goes with the rest.
    val legacy = legacyMediaDir(ctx)
    val old = legacy?.listFiles()
    if (old != null) {
        for (file in old) {
            if (isFontName(file.name)) deleteQuietly(file)
        }
    }
    saveNames(ctx, ArrayList())
    prefs(ctx).edit().remove(KEY_SELECTED).apply()
    refresh()
}

private fun deleteLegacyCopy(ctx: Context, name: String) {
    val legacy = legacyMediaDir(ctx)
    if (legacy != null) deleteQuietly(File(legacy, name))
}

/** Drops the listing cache, for a caller that just changed the directory. */
fun refresh() {
    cachedNames = null
    cachedAt = 0L
    invalidateServed()
}

/**
 * Puts the font feature back to nothing: every imported file, the selection and the switch.
 * The reset prompt promises the chosen font goes too, and files are not prefs.
 */
fun reset(ctx: Context?) {
    clearFonts(ctx)
    enabledCache = false
    invalidateServed()
}

private fun invalidateServed() {
    served = null
}

/**
 * The face the patch serves, or null while the switch is off, the context is missing, or
 * nothing is picked.
 */
fun typeface(): Typeface? {
    if (!isEnabled()) return null
    val cached = served
    if (cached != null) return cached
    SERVED_LOCK.lock()
    try {
        val current = served
        if (current != null) return current
        val ctx = appContext() ?: return null
        val name = selected(ctx) ?: return null
        val file = File(fontsDir(ctx), name)
        val loaded = load(file)
        if (loaded != null) served = loaded
        return loaded
    } finally {
        SERVED_LOCK.unlock()
    }
}

/**
 * Whether a path names one of the faces TikTok bundles. The app's own asset
 * loader is handed every asset font it reads, so the path is what tells a
 * TikTok face from a Lynx page's or a sticker's own.
 */
fun isBundledFace(path: String?): Boolean =
    path != null && hasPrefix(path, "font/TikTok")

/**
 * The imported file the feature serves, or null while the switch is off, the
 * context is missing, or nothing is picked. A hybrid (H5) page is served this
 * file's bytes, so it needs the file itself rather than the face.
 */
fun selectedFile(): File? {
    if (!isEnabled()) return null
    val ctx = appContext() ?: return null
    val name = selected(ctx) ?: return null
    val file = File(fontsDir(ctx), name)
    return if (file.isFile) file else null
}

/** A file that is missing or unreadable answers null, and the app keeps its own face. */
private fun load(file: File): Typeface? {
    if (!file.isFile) return null
    try {
        return Typeface.createFromFile(file)
    } catch (_: Throwable) {
        return null
    }
}

private fun deleteQuietly(file: File?) {
    if (file != null && file.exists() && !file.delete()) {
        Debug.print("fonts: failed to delete " + file.name)
    }
}

private fun saveNames(ctx: Context, names: List<String>) {
    val array = JSONArray()
    for (name in names) array.put(name)
    prefs(ctx).edit().putString(KEY_NAMES, array.toString()).apply()
}

/**
 * The working copy the renderer reads: the app's own files directory, which needs no
 * permission and is always writable. A settings backup carries the bytes, so the file does
 * not have to survive an uninstall.
 */
private fun fontsDir(ctx: Context): File {
    val cached = cachedDir
    if (cached != null) return cached
    val dir = File(ctx.filesDir, FONTS_DIRECTORY)
    if (!dir.isDirectory) dir.mkdirs()
    cachedDir = dir
    Debug.mark("font dir resolved")
    return dir
}

/** The directory earlier builds wrote to; read once so its fonts are not stranded. */
private fun legacyMediaDir(ctx: Context): File? {
    try {
        val root = Environment.getExternalStorageDirectory() ?: return null
        val dir = File(File(File(root, "Android"), "media"),
            ctx.packageName + "/" + FONTS_DIRECTORY)
        return if (dir.isDirectory) dir else null
    } catch (_: Throwable) {
        return null
    }
}

/** The names of the font files present, newest first. */
private fun files(ctx: Context): List<String> {
    val found = ArrayList<String>()
    val files = fontsDir(ctx).listFiles() ?: return found
    Arrays.sort(files, object : Comparator<File> {
        override fun compare(a: File, b: File): Int =
            JavaLong.compare(b.lastModified(), a.lastModified())
    })
    for (file in files) {
        if (isFontName(file.name)) found.add(file.name)
    }
    return found
}

/** The picker's name for the file, without the directory it came from. */
private fun displayName(ctx: Context, uri: Uri): String? {
    var cursor: Cursor? = null
    try {
        cursor = ctx.contentResolver
            .query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
        if (cursor != null && cursor.moveToFirst()) {
            val column = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (column >= 0) return cursor.getString(column)
        }
    } catch (_: Throwable) {
        // No display name: the caller falls back to a numbered one.
    } finally {
        closeQuietly(cursor)
    }
    return null
}

/**
 * Flattens a picked name into one the app's files directory can hold. The extension the file
 * came with is kept as it is: only a name without a font extension gets one, because the
 * listing and the H5 response both read the extension. Nothing is ever appended twice.
 */
private fun sanitize(name: String?): String? {
    if (name == null) return null
    val flat = replaceIllegal(name)
    val lower = lowerAscii(flat)
    val font = hasSuffix(lower, ".ttf") || hasSuffix(lower, ".otf")
    var base = if (font) substringText(flat, 0, flat.length - 4) else flat
    if (!font) {
        // A name with another extension or none: the last dot goes, so "x.woff2" becomes
        // "x.ttf" rather than "x.woff2.ttf".
        val dot = lastDot(base)
        if (dot > 0) base = substringText(base, 0, dot)
    }
    if (base.length == 0) base = "font"
    if (base.length > 48) base = substringText(base, 0, 48)
    return base + if (font) substringText(lower, lower.length - 4, lower.length) else ".ttf"
}

private fun replaceIllegal(name: String): String {
    val text: String? = Pattern.compile("[^\\w\\-.]").matcher(name).replaceAll("_")
    return text ?: name
}

private fun lowerAscii(value: String): String {
    val out = StringBuilder(value.length)
    var index = 0
    while (index < value.length) {
        val ch = value[index]
        if (ch >= 'A' && ch <= 'Z') {
            out.append((ch.code + 32).toChar())
        } else {
            out.append(ch)
        }
        index++
    }
    val text: String? = out.toString()
    return text ?: value
}

private fun substringText(value: String, start: Int, end: Int): String {
    val out = StringBuilder(end - start)
    var index = start
    while (index < end) {
        out.append(value[index])
        index++
    }
    val text: String? = out.toString()
    return text ?: ""
}

private fun copy(ctx: Context, uri: Uri, target: File) {
    var input: InputStream? = null
    var output: FileOutputStream? = null
    try {
        input = ctx.contentResolver.openInputStream(uri)
            ?: throw IOException("the picker returned no stream")
        output = FileOutputStream(target)
        val buffer = ByteArray(8192)
        while (true) {
            val read = input.read(buffer)
            if (read <= 0) break
            output.write(buffer, 0, read)
        }
    } finally {
        closeQuietly(input)
        closeQuietly(output)
    }
}

private fun closeQuietly(closeable: Closeable?) {
    if (closeable == null) return
    try {
        closeable.close()
    } catch (_: IOException) {
    }
}

private fun prefs(ctx: Context): SharedPreferences =
    ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

private fun appContext(): Context? = HandleSettings.appContext()

private fun hasSuffix(value: String, suffix: String): Boolean {
    if (suffix.length > value.length) return false
    val start = value.length - suffix.length
    var index = 0
    while (index < suffix.length) {
        if (value[start + index] != suffix[index]) return false
        index++
    }
    return true
}

private fun hasPrefix(value: String, prefix: String): Boolean {
    if (prefix.length > value.length) return false
    var index = 0
    while (index < prefix.length) {
        if (value[index] != prefix[index]) return false
        index++
    }
    return true
}

private fun lastDot(value: String): Int {
    var index = value.length - 1
    while (index >= 0) {
        if (value[index] == '.') return index
        index--
    }
    return -1
}

@file:JvmName("FeatureFlagSettings")

package app.onlynazril.extension.tiktok.settings

import android.content.Context
import android.content.SharedPreferences
import android.os.SystemClock

import org.json.JSONException
import org.json.JSONObject

import java.util.LinkedHashMap
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.locks.ReentrantLock

/**
 * The feature-flag overrides and the list of flags TikTok has asked for.
 *
 * Both live in the same prefs file as every other switch, so the settings screen owns them: an
 * override is set from a row, not from a file on the device. The runtime side
 * ([app.onlynazril.extension.tiktok.flags.FeatureFlags]) reads the map on each getter and writes
 * the seen list back, so the list survives a restart without a per-read disk write.
 *
 * Two strings, each a flat JSON object: `flag_overrides` maps a key to the override text, and
 * `flag_seen` maps a key to `<type>|<last value the app asked for>`. Reading is cached.
 *
 * The seen list grows to thousands of keys, so writing it is not a main-thread job: the map is
 * copied and serialised on one background thread, at most every few seconds and only when
 * something changed. A read of a flag is a map update and never touches the disk.
 */
private const val PREFS = "tiktokHandle_prefs"
private const val KEY_OVERRIDES = "flag_overrides"
private const val KEY_SEEN = "flag_seen"

private val OVERRIDES = LinkedHashMap<String, String>()
private val SEEN = LinkedHashMap<String, String>()
private var loaded = false
private var lastFlushAt = 0L
private var seenDirty = false

/** One writer, so two flushes cannot interleave a longer and an older list. */
private val WRITER: ExecutorService = Executors.newSingleThreadExecutor { runnable ->
    val thread = Thread(runnable, "tiktokhandle-flags")
    thread.isDaemon = true
    thread
}

private val LOCK = ReentrantLock()

/** The map `override` reads. Replaced, never edited, so a reader needs no lock. */
@Volatile
private var OVERRIDE_SNAPSHOT: Map<String, String>? = null

/** The override text for a key, or null when TikTok's own value stands. */
@JvmName("override")
fun overrideFor(key: String?): String? {
    if (key == null) return null
    // The getter that calls this is hooked on TikTok's own AB reads, so the fast path takes no
    // monitor: the map is published whole by `load` and never mutated in place afterwards.
    var snapshot = OVERRIDE_SNAPSHOT
    if (snapshot == null) {
        LOCK.lock()
        try {
            load()
            snapshot = OVERRIDE_SNAPSHOT
        } finally {
            LOCK.unlock()
        }
    }
    return snapshot?.get(key)
}

/** Republishes the read-only view after a change to [OVERRIDES]. */
private fun publishOverrides(): Map<String, String> {
    val snapshot = LinkedHashMap(OVERRIDES)
    OVERRIDE_SNAPSHOT = snapshot
    return snapshot
}

/** Writes an override snapshot off the main thread; the running app already reads the snapshot. */
private fun saveOverridesAsync(ctx: Context?, snapshot: Map<String, String>) {
    if (ctx == null) return
    WRITER.execute(Runnable {
        val json = json(snapshot)
        if (json != null) prefs(ctx).edit().putString(KEY_OVERRIDES, json).apply()
    })
}

/** Stores one override; the running app uses it from the next read on. */
fun setOverride(ctx: Context?, key: String?, value: String?) {
    LOCK.lock()
    try {
        load()
        if (key == null || key.length == 0 || value == null) return
        OVERRIDES[key] = value
        saveOverridesAsync(ctx, publishOverrides())
        lastFlushAt = SystemClock.elapsedRealtime()
    } finally {
        LOCK.unlock()
    }
}

fun removeOverride(ctx: Context?, key: String?) {
    LOCK.lock()
    try {
        load()
        if (key == null || OVERRIDES.remove(key) == null) return
        saveOverridesAsync(ctx, publishOverrides())
    } finally {
        LOCK.unlock()
    }
}

/** Replaces every override at once, which is what a settings import does. */
fun replaceOverrides(ctx: Context?, values: Map<String, String>?) {
    LOCK.lock()
    try {
        load()
        OVERRIDES.clear()
        if (values != null) OVERRIDES.putAll(values)
        saveOverridesAsync(ctx, publishOverrides())
    } finally {
        LOCK.unlock()
    }
}

fun clearOverrides(ctx: Context?) {
    LOCK.lock()
    try {
        load()
        if (OVERRIDES.isEmpty()) return
        OVERRIDES.clear()
        saveOverridesAsync(ctx, publishOverrides())
    } finally {
        LOCK.unlock()
    }
}

fun overrideCount(): Int {
    LOCK.lock()
    try {
        load()
        return OVERRIDES.size
    } finally {
        LOCK.unlock()
    }
}

/** The flags seen this run, or in an earlier one, as `key -> "type|value"`. */
fun seen(): Map<String, String> {
    LOCK.lock()
    try {
        load()
        return LinkedHashMap(SEEN)
    } finally {
        LOCK.unlock()
    }
}

fun seenCount(): Int {
    LOCK.lock()
    try {
        load()
        return SEEN.size
    } finally {
        LOCK.unlock()
    }
}

/** The overrides in force, as `key -> value`, for a picker that renders many rows. */
fun overrides(): Map<String, String> {
    LOCK.lock()
    try {
        load()
        return LinkedHashMap(OVERRIDES)
    } finally {
        LOCK.unlock()
    }
}

/**
 * Records a read for the picker. The map is updated on every call, but written to disk at most
 * every few seconds: a cold start asks for hundreds of flags, and one write per flag would be
 * a burst of disk work on the main thread.
 */
fun recordSeen(ctx: Context?, type: String?, key: String?, value: String?) {
    LOCK.lock()
    try {
        load()
        if (key == null || key.length == 0) return
        seenDirty = true
        SEEN[key] = "$type|$value"
        val now = SystemClock.elapsedRealtime()
        if (now - lastFlushAt < 15000L) return
        lastFlushAt = now
        writeSeenAsync(ctx)
    } finally {
        LOCK.unlock()
    }
}

/** Writes the seen list in the background; the picker reads the map, not the file. */
fun flushSeen(ctx: Context?) {
    LOCK.lock()
    try {
        load()
        writeSeenAsync(ctx)
    } finally {
        LOCK.unlock()
    }
}

fun clearSeen(ctx: Context?) {
    LOCK.lock()
    try {
        load()
        SEEN.clear()
        seenDirty = true
        writeSeenAsync(ctx)
    } finally {
        LOCK.unlock()
    }
}

/**
 * Copies the map and writes it on the writer thread. A flush with nothing new is skipped, so a
 * flap of reads does not rewrite a list of thousands of keys.
 */
private fun writeSeenAsync(ctx: Context?) {
    if (ctx == null || !seenDirty) return
    seenDirty = false
    // Both the copy and the serialisation happen off the caller's thread. The lock is held only
    // for the short map copy, never while JSON is built, so opening the picker never waits for a
    // large background write to finish.
    WRITER.execute(Runnable {
        val snapshot: Map<String, String>
        LOCK.lock()
        try {
            snapshot = LinkedHashMap(SEEN)
        } finally {
            LOCK.unlock()
        }
        val json = json(snapshot)
        if (json != null) prefs(ctx).edit().putString(KEY_SEEN, json).apply()
    })
}

/** Splits a stored entry into its type and value, or null when it has no type. */
fun split(entry: String?): Array<String>? {
    if (entry == null) return null
    val bar = indexOfChar(entry, '|')
    if (bar <= 0) return null
    return arrayOf(substringText(entry, 0, bar), substringText(entry, bar + 1, entry.length))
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

private fun indexOfChar(value: String, ch: Char): Int {
    var index = 0
    while (index < value.length) {
        if (value[index] == ch) return index
        index++
    }
    return -1
}

private fun load() {
    if (loaded) return
    val ctx = appContext() ?: return
    loaded = true
    read(ctx, KEY_OVERRIDES, OVERRIDES)
    publishOverrides()
    read(ctx, KEY_SEEN, SEEN)
}

private fun read(ctx: Context, key: String, into: MutableMap<String, String>) {
    val raw = prefs(ctx).getString(key, "")
    if (raw == null || raw.length == 0) return
    try {
        val obj = JSONObject(raw)
        val names = obj.keys()
        while (names.hasNext()) {
            val name = names.next()
            val value = if (obj.has(name)) obj.optString(name, "") else null
            if (value != null) into[name] = value
        }
    } catch (_: JSONException) {
        // A damaged entry is dropped rather than copied into the next write.
    }
}

/** The map as the one JSON string both entries use; null when it cannot be written. */
private fun json(from: Map<String, String>): String? {
    val obj = JSONObject()
    try {
        for ((key, value) in from) {
            obj.put(key, value)
        }
    } catch (_: JSONException) {
        return null
    }
    return obj.toString()
}

private fun prefs(ctx: Context): SharedPreferences =
    ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

private fun appContext(): Context? = HandleSettings.appContext()

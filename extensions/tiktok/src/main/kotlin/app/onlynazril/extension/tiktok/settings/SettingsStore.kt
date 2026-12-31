package app.onlynazril.extension.tiktok.settings

import android.content.Context
import android.content.SharedPreferences

/** Shared preference file and typed accessors used by every setting descriptor. */
internal object SettingsStore {
    private const val PREFS = "tiktokHandle_prefs"

    fun prefs(ctx: Context): SharedPreferences =
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun boolean(ctx: Context?, key: String, default: Boolean): Boolean =
        ctx?.let { prefs(it).getBoolean(key, default) } ?: default

    fun putBoolean(ctx: Context?, key: String, value: Boolean) {
        ctx?.let { prefs(it).edit().putBoolean(key, value).apply() }
    }

    fun int(ctx: Context?, key: String, default: Int): Int =
        ctx?.let { prefs(it).getInt(key, default) } ?: default

    fun putInt(ctx: Context?, key: String, value: Int) {
        ctx?.let { prefs(it).edit().putInt(key, value).apply() }
    }

    fun long(ctx: Context?, key: String, default: Long): Long =
        ctx?.let { prefs(it).getLong(key, default) } ?: default

    /**
     * Writes synchronously because this backs the fired-day mark; an async apply can be lost
     * when the alarm receiver's process dies right after delivery.
     */
    fun putLong(ctx: Context?, key: String, value: Long) {
        ctx?.let { prefs(it).edit().putLong(key, value).commit() }
    }

    fun string(ctx: Context?, key: String, default: String? = null): String? =
        ctx?.let { prefs(it).getString(key, default) } ?: default

    fun putString(ctx: Context?, key: String, value: String?) {
        ctx?.let {
            val editor = prefs(it).edit()
            if (value == null) editor.remove(key) else editor.putString(key, value)
            editor.apply()
        }
    }

    fun contains(ctx: Context?, key: String): Boolean =
        ctx != null && prefs(ctx).contains(key)

    fun remove(ctx: Context?, key: String) {
        ctx?.let { prefs(it).edit().remove(key).apply() }
    }
}

/** Boolean setting with a lazy process cache for hot-path getters. */
internal class CachedBooleanSetting(
    private val key: String,
    private val default: Boolean,
) {
    @Volatile
    private var cached: Boolean? = null

    fun get(ctx: Context?): Boolean = SettingsStore.boolean(ctx, key, default)

    fun getCached(): Boolean {
        val value = cached
        if (value != null) return value
        val ctx = HandleSettings.appContext() ?: return default
        val loaded = SettingsStore.boolean(ctx, key, default)
        cached = loaded
        return loaded
    }

    fun set(ctx: Context?, value: Boolean) {
        if (ctx == null) return
        cached = value
        SettingsStore.putBoolean(ctx, key, value)
    }

    fun invalidate() {
        cached = null
    }
}

@file:Suppress("PLATFORM_CLASS_MAPPED_TO_KOTLIN")

package app.onlynazril.extension.tiktok.settings

import android.content.Context
import android.content.SharedPreferences

import java.lang.reflect.Method
import java.util.concurrent.ConcurrentHashMap

import app.onlynazril.extension.tiktok.AppLocale
import app.onlynazril.extension.tiktok.Surfaces
import app.onlynazril.extension.tiktok.internal.AppContext

/**
 * Every switch and the gates built from them for the handle, region and post-time elements.
 */
object HandleSettings {
    private const val PREFS = "tiktokHandle_prefs"
    private const val KEY_ENABLED = "handle_enabled"
    private const val KEY_REGION = "region_enabled"
    private const val KEY_REGION_NAME = "region_name"
    private const val KEY_POST_TIME = "post_time_enabled"
    private const val KEY_COMPACT = "post_time_compact"
    private const val KEY_DATE = "date_format"
    private const val KEY_DATE_PATTERN = "date_pattern"
    private const val KEY_CLOCK = "clock"
    private const val KEY_COPY_HOLD = "copy_handle_on_hold"
    private const val KEY_SURFACE = "surface_"

    @Volatile
    private var enabledCache: Boolean? = null

    @Volatile
    private var regionEnabledCache: Boolean? = null

    @Volatile
    private var regionNameCache: Boolean? = null

    @Volatile
    private var postTimeCache: Boolean? = null

    @Volatile
    private var compactCache: Boolean? = null

    @Volatile
    private var clockCache: Boolean? = null

    @Volatile
    private var copyHoldCache: Boolean? = null

    @Volatile
    private var dateFormatCache: Int? = null

    @Volatile
    private var customPatternCache: String? = null

    @Volatile
    private var datePatternLoaded = false

    @Volatile
    private var datePatternCache: String? = null

    private val SURFACE_CACHE: MutableMap<String, Boolean> = ConcurrentHashMap()

    @JvmStatic
    fun isEnabled(ctx: Context?): Boolean {
        if (ctx == null) return true
        return prefs(ctx).getBoolean(KEY_ENABLED, true)
    }

    @JvmStatic
    fun isEnabled(): Boolean {
        val cached = enabledCache
        if (cached != null) return cached
        val c = appContext()
        val value = c == null || prefs(c).getBoolean(KEY_ENABLED, true)
        enabledCache = value
        return value
    }

    @JvmStatic
    fun isRegionEnabled(ctx: Context?): Boolean {
        val cached = regionEnabledCache
        if (cached != null) return cached
        if (ctx == null) return true
        val value = prefs(ctx).getBoolean(KEY_REGION, true)
        regionEnabledCache = value
        return value
    }

    @JvmStatic
    fun isRegionEnabled(): Boolean {
        val cached = regionEnabledCache
        if (cached != null) return cached
        val c = appContext()
        val value = c == null || prefs(c).getBoolean(KEY_REGION, true)
        regionEnabledCache = value
        return value
    }

    @JvmStatic
    fun setEnabled(ctx: Context?, v: Boolean) {
        if (ctx == null) return
        enabledCache = v
        prefs(ctx).edit().putBoolean(KEY_ENABLED, v).apply()
    }

    @JvmStatic
    fun setRegionEnabled(ctx: Context?, v: Boolean) {
        if (ctx == null) return
        regionEnabledCache = v
        prefs(ctx).edit().putBoolean(KEY_REGION, v).apply()
    }

    @JvmStatic
    fun isRegionName(ctx: Context?): Boolean {
        val cached = regionNameCache
        if (cached != null) return cached
        if (ctx == null) return false
        val value = prefs(ctx).getBoolean(KEY_REGION_NAME, false)
        regionNameCache = value
        return value
    }

    @JvmStatic
    fun setRegionName(ctx: Context?, v: Boolean) {
        if (ctx == null) return
        regionNameCache = v
        prefs(ctx).edit().putBoolean(KEY_REGION_NAME, v).apply()
    }

    /** 0 = off, 1 = code, 2 = name. */
    @JvmStatic
    fun regionMode(ctx: Context?): Int {
        if (!isRegionEnabled(ctx)) return 0
        return if (isRegionName(ctx)) 2 else 1
    }

    @JvmStatic
    fun setRegionMode(ctx: Context?, mode: Int) {
        if (ctx == null) return
        setRegionEnabled(ctx, mode != 0)
        setRegionName(ctx, mode == 2)
    }

    @JvmStatic
    fun isCompactEnabled(ctx: Context?): Boolean {
        val cached = compactCache
        if (cached != null) return cached
        if (ctx == null) return true
        val value = prefs(ctx).getBoolean(KEY_COMPACT, true)
        compactCache = value
        return value
    }

    @JvmStatic
    fun setCompactEnabled(ctx: Context?, v: Boolean) {
        if (ctx == null) return
        compactCache = v
        prefs(ctx).edit().putBoolean(KEY_COMPACT, v).apply()
    }

    @JvmStatic
    fun dateFormat(ctx: Context?): PostDateFormat.Format {
        val cached = dateFormatCache
        if (cached != null) return PostDateFormat.fromStored(cached)
        if (ctx == null) return PostDateFormat.AUTO
        val value = prefs(ctx).getInt(KEY_DATE, PostDateFormat.AUTO.stored)
        dateFormatCache = value
        return PostDateFormat.fromStored(value)
    }

    @JvmStatic
    fun setDateFormat(ctx: Context?, mode: PostDateFormat.Format?) {
        if (ctx == null || mode == null) return
        dateFormatCache = mode.stored
        datePatternLoaded = false
        prefs(ctx).edit().putInt(KEY_DATE, mode.stored).apply()
    }

    @JvmStatic
    fun customDatePattern(ctx: Context?): String {
        val cached = customPatternCache
        if (cached != null) return cached
        if (ctx == null) return ""
        val pattern = prefs(ctx).getString(KEY_DATE_PATTERN, "")
        val value = pattern ?: ""
        customPatternCache = value
        return value
    }

    @JvmStatic
    fun setCustomDatePattern(ctx: Context?, pattern: String?) {
        if (ctx == null) return
        val value = if (pattern == null) "" else trimAscii(pattern)
        customPatternCache = value
        datePatternLoaded = false
        prefs(ctx).edit().putString(KEY_DATE_PATTERN, value).apply()
    }

    @JvmStatic
    fun datePattern(ctx: Context?): String? {
        if (ctx == null) return null
        if (datePatternLoaded) return datePatternCache
        val format = dateFormat(ctx)
        val resolved: String? = if (format !== PostDateFormat.CUSTOM) {
            format.pattern
        } else {
            val custom = customDatePattern(ctx)
            if (PostDateFormat.isValidPattern(custom, AppLocale.of(ctx))) trimAscii(custom) else null
        }
        datePatternCache = resolved
        datePatternLoaded = true
        return resolved
    }

    @JvmStatic
    fun isClockEnabled(ctx: Context?): Boolean {
        val cached = clockCache
        if (cached != null) return cached
        if (ctx == null) return true
        val value = prefs(ctx).getBoolean(KEY_CLOCK, true)
        clockCache = value
        return value
    }

    @JvmStatic
    fun setClockEnabled(ctx: Context?, v: Boolean) {
        if (ctx == null) return
        clockCache = v
        prefs(ctx).edit().putBoolean(KEY_CLOCK, v).apply()
    }

    @JvmStatic
    fun isCopyOnHoldEnabled(ctx: Context?): Boolean {
        val cached = copyHoldCache
        if (cached != null) return cached
        if (ctx == null) return true
        val value = prefs(ctx).getBoolean(KEY_COPY_HOLD, true)
        copyHoldCache = value
        return value
    }

    @JvmStatic
    fun setCopyOnHoldEnabled(ctx: Context?, v: Boolean) {
        if (ctx == null) return
        copyHoldCache = v
        prefs(ctx).edit().putBoolean(KEY_COPY_HOLD, v).apply()
    }

    @JvmStatic
    fun isPostTimeEnabled(): Boolean {
        val cached = postTimeCache
        if (cached != null) return cached
        val c = appContext()
        val value = c != null && prefs(c).getBoolean(KEY_POST_TIME, false)
        postTimeCache = value
        return value
    }

    @JvmStatic
    fun isPostTimeEnabled(ctx: Context?): Boolean {
        val cached = postTimeCache
        if (cached != null) return cached
        if (ctx == null) return false
        val value = prefs(ctx).getBoolean(KEY_POST_TIME, false)
        postTimeCache = value
        return value
    }

    @JvmStatic
    fun setPostTimeEnabled(ctx: Context?, v: Boolean) {
        if (ctx == null) return
        postTimeCache = v
        prefs(ctx).edit().putBoolean(KEY_POST_TIME, v).apply()
    }

    @JvmStatic
    fun isSurfaceEnabled(surface: String): Boolean {
        val cached = SURFACE_CACHE.get(surface)
        if (cached != null) return cached
        val c = appContext()
        val fallback = Surfaces.defaultEnabled(surface)
        if (c == null) return fallback
        val value = prefs(c).getBoolean(KEY_SURFACE + surface, fallback)
        SURFACE_CACHE.put(surface, value)
        return value
    }

    @JvmStatic
    fun isSurfaceEnabled(ctx: Context?, surface: String): Boolean {
        val fallback = Surfaces.defaultEnabled(surface)
        if (ctx == null) return fallback
        return prefs(ctx).getBoolean(KEY_SURFACE + surface, fallback)
    }

    @JvmStatic
    fun setSurfaceEnabled(ctx: Context?, surface: String, v: Boolean) {
        if (ctx == null) return
        SURFACE_CACHE.put(surface, v)
        prefs(ctx).edit().putBoolean(KEY_SURFACE + surface, v).apply()
    }

    @JvmStatic
    fun invalidate() {
        enabledCache = null
        regionEnabledCache = null
        regionNameCache = null
        postTimeCache = null
        compactCache = null
        clockCache = null
        copyHoldCache = null
        dateFormatCache = null
        customPatternCache = null
        datePatternLoaded = false
        datePatternCache = null
        SURFACE_CACHE.clear()
    }

    @JvmStatic
    fun surfaceEnabled(surface: String): Boolean = isSurfaceEnabled(surface)

    @JvmStatic
    fun handleOn(surface: String): Boolean = isEnabled() && surfaceEnabled(surface)

    @JvmStatic
    fun regionOn(surface: String): Boolean = isRegionEnabled() && surfaceEnabled(surface)

    @JvmStatic
    fun timeOn(surface: String): Boolean = isPostTimeEnabled() && surfaceEnabled(surface)

    private fun prefs(ctx: Context): SharedPreferences =
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private fun trimAscii(value: String): String {
        var start = 0
        var end = value.length
        while (start < end && value[start] <= ' ') start++
        while (end > start && value[end - 1] <= ' ') end--
        if (start == 0 && end == value.length) return value
        return substringText(value, start, end)
    }

    private fun substringText(value: String, start: Int, end: Int): String {
        if (start == 0 && end == value.length) return value
        if (start == end) return ""
        val out = StringBuilder(end - start)
        var index = start
        while (index < end) {
            out.append(value[index])
            index++
        }
        val text: String? = out.toString()
        return text ?: ""
    }

    @JvmStatic
    fun flush(ctx: Context?) {
        if (ctx == null) return
        prefs(ctx).edit().apply()
    }

    @JvmStatic
    fun appContext(): Context? {
        val c = AppContext.get()
        if (c != null) return c
        try {
            val at = Class.forName("android.app.ActivityThread")
            val m: Method = at.getMethod("currentApplication")
            val app = m.invoke(null)
            if (app is Context) return app
        } catch (_: Exception) {
        }
        return null
    }
}

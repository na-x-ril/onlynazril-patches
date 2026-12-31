package app.onlynazril.extension.tiktok.settings

import android.content.Context
import java.util.concurrent.ConcurrentHashMap

import app.onlynazril.extension.tiktok.AppLocale
import app.onlynazril.extension.tiktok.Surfaces
import app.onlynazril.extension.tiktok.internal.AppContext
import app.onlynazril.extension.tiktok.internal.Reflect

/**
 * Every switch and the gates built from them for the handle, region and post-time elements.
 */
object HandleSettings {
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
        return SettingsStore.boolean(ctx, KEY_ENABLED, true)
    }

    @JvmStatic
    fun isEnabled(): Boolean {
        val cached = enabledCache
        if (cached != null) return cached
        val c = appContext()
        val value = c == null || SettingsStore.boolean(c, KEY_ENABLED, true)
        enabledCache = value
        return value
    }

    @JvmStatic
    fun isRegionEnabled(ctx: Context?): Boolean {
        val cached = regionEnabledCache
        if (cached != null) return cached
        if (ctx == null) return true
        val value = SettingsStore.boolean(ctx, KEY_REGION, true)
        regionEnabledCache = value
        return value
    }

    @JvmStatic
    fun isRegionEnabled(): Boolean {
        val cached = regionEnabledCache
        if (cached != null) return cached
        val c = appContext()
        val value = c == null || SettingsStore.boolean(c, KEY_REGION, true)
        regionEnabledCache = value
        return value
    }

    @JvmStatic
    fun setEnabled(ctx: Context?, v: Boolean) {
        if (ctx == null) return
        enabledCache = v
        SettingsStore.putBoolean(ctx, KEY_ENABLED, v)
    }

    @JvmStatic
    fun setRegionEnabled(ctx: Context?, v: Boolean) {
        if (ctx == null) return
        regionEnabledCache = v
        SettingsStore.putBoolean(ctx, KEY_REGION, v)
    }

    @JvmStatic
    fun isRegionName(ctx: Context?): Boolean {
        val cached = regionNameCache
        if (cached != null) return cached
        if (ctx == null) return false
        val value = SettingsStore.boolean(ctx, KEY_REGION_NAME, false)
        regionNameCache = value
        return value
    }

    @JvmStatic
    fun setRegionName(ctx: Context?, v: Boolean) {
        if (ctx == null) return
        regionNameCache = v
        SettingsStore.putBoolean(ctx, KEY_REGION_NAME, v)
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
        val value = SettingsStore.boolean(ctx, KEY_COMPACT, true)
        compactCache = value
        return value
    }

    @JvmStatic
    fun setCompactEnabled(ctx: Context?, v: Boolean) {
        if (ctx == null) return
        compactCache = v
        SettingsStore.putBoolean(ctx, KEY_COMPACT, v)
    }

    @JvmStatic
    fun dateFormat(ctx: Context?): PostDateFormat.Format {
        val cached = dateFormatCache
        if (cached != null) return PostDateFormat.fromStored(cached)
        if (ctx == null) return PostDateFormat.AUTO
        val value = SettingsStore.int(ctx, KEY_DATE, PostDateFormat.AUTO.stored)
        dateFormatCache = value
        return PostDateFormat.fromStored(value)
    }

    @JvmStatic
    fun setDateFormat(ctx: Context?, mode: PostDateFormat.Format?) {
        if (ctx == null || mode == null) return
        dateFormatCache = mode.stored
        datePatternLoaded = false
        SettingsStore.putInt(ctx, KEY_DATE, mode.stored)
    }

    @JvmStatic
    fun customDatePattern(ctx: Context?): String {
        val cached = customPatternCache
        if (cached != null) return cached
        if (ctx == null) return ""
        val pattern = SettingsStore.string(ctx, KEY_DATE_PATTERN, "")
        val value = pattern ?: ""
        customPatternCache = value
        return value
    }

    @JvmStatic
    fun setCustomDatePattern(ctx: Context?, pattern: String?) {
        if (ctx == null) return
        val value = if (pattern == null) "" else pattern.trim { it <= ' ' }
        customPatternCache = value
        datePatternLoaded = false
        SettingsStore.putString(ctx, KEY_DATE_PATTERN, value)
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
            if (PostDateFormat.isValidPattern(custom, AppLocale.of(ctx))) custom.trim { it <= ' ' } else null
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
        val value = SettingsStore.boolean(ctx, KEY_CLOCK, true)
        clockCache = value
        return value
    }

    @JvmStatic
    fun setClockEnabled(ctx: Context?, v: Boolean) {
        if (ctx == null) return
        clockCache = v
        SettingsStore.putBoolean(ctx, KEY_CLOCK, v)
    }

    @JvmStatic
    fun isCopyOnHoldEnabled(ctx: Context?): Boolean {
        val cached = copyHoldCache
        if (cached != null) return cached
        if (ctx == null) return true
        val value = SettingsStore.boolean(ctx, KEY_COPY_HOLD, true)
        copyHoldCache = value
        return value
    }

    @JvmStatic
    fun setCopyOnHoldEnabled(ctx: Context?, v: Boolean) {
        if (ctx == null) return
        copyHoldCache = v
        SettingsStore.putBoolean(ctx, KEY_COPY_HOLD, v)
    }

    @JvmStatic
    fun isPostTimeEnabled(): Boolean {
        val cached = postTimeCache
        if (cached != null) return cached
        val c = appContext()
        val value = c != null && SettingsStore.boolean(c, KEY_POST_TIME, false)
        postTimeCache = value
        return value
    }

    @JvmStatic
    fun isPostTimeEnabled(ctx: Context?): Boolean {
        val cached = postTimeCache
        if (cached != null) return cached
        if (ctx == null) return false
        val value = SettingsStore.boolean(ctx, KEY_POST_TIME, false)
        postTimeCache = value
        return value
    }

    @JvmStatic
    fun setPostTimeEnabled(ctx: Context?, v: Boolean) {
        if (ctx == null) return
        postTimeCache = v
        SettingsStore.putBoolean(ctx, KEY_POST_TIME, v)
    }

    @JvmStatic
    fun isSurfaceEnabled(surface: String): Boolean {
        val cached = SURFACE_CACHE.get(surface)
        if (cached != null) return cached
        val c = appContext()
        val fallback = Surfaces.defaultEnabled(surface)
        if (c == null) return fallback
        val value = SettingsStore.boolean(c, KEY_SURFACE + surface, fallback)
        SURFACE_CACHE.put(surface, value)
        return value
    }

    @JvmStatic
    fun isSurfaceEnabled(ctx: Context?, surface: String): Boolean {
        val fallback = Surfaces.defaultEnabled(surface)
        if (ctx == null) return fallback
        return SettingsStore.boolean(ctx, KEY_SURFACE + surface, fallback)
    }

    @JvmStatic
    fun setSurfaceEnabled(ctx: Context?, surface: String, v: Boolean) {
        if (ctx == null) return
        SURFACE_CACHE.put(surface, v)
        SettingsStore.putBoolean(ctx, KEY_SURFACE + surface, v)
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



    @JvmStatic
    fun flush(ctx: Context?) {
        if (ctx == null) return
        SettingsStore.prefs(ctx).edit().apply()
    }

    @JvmStatic
    fun appContext(): Context? {
        val c = AppContext.get()
        if (c != null) return c
        try {
            val activityThread = Reflect.findClass("android.app.ActivityThread") ?: return null
            val method = Reflect.method(activityThread, "currentApplication") ?: return null
            val app = method.invoke(null)
            if (app is Context) return app
        } catch (_: Exception) {
        }
        return null
    }
}

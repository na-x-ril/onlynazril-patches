package app.onlynazril.extension.tiktok.settings

import android.content.Context
import android.content.SharedPreferences

/**
 * The feed search suggestion switch and the More tweaks flags.
 */
object FeedSearchSettings {
    private const val PREFS = "tiktokHandle_prefs"
    private const val KEY_HIDDEN = "feed_search_hidden"
    private const val KEY_SEAMLESS = "seamless_search_enabled"
    private const val KEY_QUICK_OPEN = "quick_video_opening_enabled"
    private const val KEY_AVATAR_LEFT = "profile_avatar_left"

    @Volatile
    private var seamlessCache: Boolean? = null

    @Volatile
    private var quickOpenCache: Boolean? = null

    @Volatile
    private var avatarLeftCache: Boolean? = null

    @JvmStatic
    fun isHidden(ctx: Context?): Boolean {
        if (ctx == null) return true
        return prefs(ctx).getBoolean(KEY_HIDDEN, true)
    }

    @JvmStatic
    fun isHidden(): Boolean = isHidden(HandleSettings.appContext())

    @JvmStatic
    fun setHidden(ctx: Context?, value: Boolean) {
        if (ctx == null) return
        prefs(ctx).edit().putBoolean(KEY_HIDDEN, value).apply()
    }

    /** Whether the seamless search transition flag is forced on. On by default. */
    @JvmStatic
    fun isSeamlessEnabled(ctx: Context?): Boolean {
        if (ctx == null) return true
        return prefs(ctx).getBoolean(KEY_SEAMLESS, true)
    }

    /** Hot-path read for the flag hook; cached until the switch changes or settings reset. */
    @JvmStatic
    fun isSeamlessEnabled(): Boolean {
        val cached = seamlessCache
        if (cached != null) return cached
        val ctx = HandleSettings.appContext() ?: return true
        val loaded = prefs(ctx).getBoolean(KEY_SEAMLESS, true)
        seamlessCache = loaded
        return loaded
    }

    @JvmStatic
    fun setSeamlessEnabled(ctx: Context?, value: Boolean) {
        if (ctx == null) return
        seamlessCache = value
        prefs(ctx).edit().putBoolean(KEY_SEAMLESS, value).apply()
    }

    @JvmStatic
    fun invalidateSeamless() {
        seamlessCache = null
    }

    /** Whether the shorter video-opening transition flag is forced on. On by default. */
    @JvmStatic
    fun isQuickVideoOpeningEnabled(ctx: Context?): Boolean {
        if (ctx == null) return true
        return prefs(ctx).getBoolean(KEY_QUICK_OPEN, true)
    }

    /** Hot-path read for the flag hook; cached until the switch changes or settings reset. */
    @JvmStatic
    fun isQuickVideoOpeningEnabled(): Boolean {
        val cached = quickOpenCache
        if (cached != null) return cached
        val ctx = HandleSettings.appContext() ?: return true
        val loaded = prefs(ctx).getBoolean(KEY_QUICK_OPEN, true)
        quickOpenCache = loaded
        return loaded
    }

    @JvmStatic
    fun setQuickVideoOpeningEnabled(ctx: Context?, value: Boolean) {
        if (ctx == null) return
        quickOpenCache = value
        prefs(ctx).edit().putBoolean(KEY_QUICK_OPEN, value).apply()
    }

    @JvmStatic
    fun invalidateQuickVideoOpening() {
        quickOpenCache = null
    }

    /** Whether the profile header is forced to place the avatar and info block on the left. On by default. */
    @JvmStatic
    fun isProfileAvatarLeftEnabled(ctx: Context?): Boolean {
        if (ctx == null) return true
        return prefs(ctx).getBoolean(KEY_AVATAR_LEFT, true)
    }

    /** Hot-path read for the flag hook; cached until the switch changes or settings reset. */
    @JvmStatic
    fun isProfileAvatarLeftEnabled(): Boolean {
        val cached = avatarLeftCache
        if (cached != null) return cached
        val ctx = HandleSettings.appContext() ?: return true
        val loaded = prefs(ctx).getBoolean(KEY_AVATAR_LEFT, true)
        avatarLeftCache = loaded
        return loaded
    }

    @JvmStatic
    fun setProfileAvatarLeftEnabled(ctx: Context?, value: Boolean) {
        if (ctx == null) return
        avatarLeftCache = value
        prefs(ctx).edit().putBoolean(KEY_AVATAR_LEFT, value).apply()
    }

    @JvmStatic
    fun invalidateProfileAvatarLeft() {
        avatarLeftCache = null
    }

    private fun prefs(ctx: Context): SharedPreferences =
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}

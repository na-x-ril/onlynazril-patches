package app.onlynazril.extension.tiktok.settings

import android.content.Context
import android.content.SharedPreferences

/**
 * The feed search suggestion switch and the More tweaks flags.
 */
object FeedSearchSettings {
    private const val PREFS = "tiktokHandle_prefs"
    private const val KEY_HIDDEN = "feed_search_hidden"
    private const val KEY_SEARCH_ANIMATION = "search_animation_enabled"
    private const val KEY_SEAMLESS_LEGACY = "seamless_search_enabled"
    private const val KEY_QUICK_OPEN_LEGACY = "quick_video_opening_enabled"
    private const val KEY_AVATAR_LEFT = "profile_avatar_left"

    @Volatile
    private var searchAnimationCache: Boolean? = null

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

    /** Whether the improved search animation flags are forced on. On by default. */
    @JvmStatic
    fun isSearchAnimationEnabled(ctx: Context?): Boolean {
        if (ctx == null) return true
        return searchAnimationEnabledIn(ctx)
    }

    /** Hot-path read for the flag hook; cached until the switch changes or settings reset. */
    @JvmStatic
    fun isSearchAnimationEnabled(): Boolean {
        val cached = searchAnimationCache
        if (cached != null) return cached
        val ctx = HandleSettings.appContext() ?: return true
        val loaded = searchAnimationEnabledIn(ctx)
        searchAnimationCache = loaded
        return loaded
    }

    @JvmStatic
    fun setSearchAnimationEnabled(ctx: Context?, value: Boolean) {
        if (ctx == null) return
        searchAnimationCache = value
        prefs(ctx).edit()
            .putBoolean(KEY_SEARCH_ANIMATION, value)
            .remove(KEY_SEAMLESS_LEGACY)
            .remove(KEY_QUICK_OPEN_LEGACY)
            .apply()
    }

    @JvmStatic
    fun invalidateSearchAnimation() {
        searchAnimationCache = null
    }

    // Legacy split switches: the combined switch stays on only if both were on.
    private fun searchAnimationEnabledIn(ctx: Context): Boolean {
        val prefs = prefs(ctx)
        if (prefs.contains(KEY_SEARCH_ANIMATION)) {
            return prefs.getBoolean(KEY_SEARCH_ANIMATION, true)
        }
        return prefs.getBoolean(KEY_SEAMLESS_LEGACY, true) &&
            prefs.getBoolean(KEY_QUICK_OPEN_LEGACY, true)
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

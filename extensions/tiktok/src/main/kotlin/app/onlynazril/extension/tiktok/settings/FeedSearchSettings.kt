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
    private const val KEY_APP_STARTUP = "improve_app_startup_enabled"
    private const val KEY_LITE_MODE = "lite_mode_startup_enabled"
    private const val KEY_COMMENT_MEDIA = "comment_media_enabled"
    private const val KEY_SPEED_3X = "speed_3x_enabled"
    private const val KEY_BACKGROUND_PLAY = "background_play_enabled"
    private const val KEY_CREATOR_HD = "creator_hd_enabled"

    @Volatile
    private var searchAnimationCache: Boolean? = null

    @Volatile
    private var avatarLeftCache: Boolean? = null

    @Volatile
    private var appStartupCache: Boolean? = null

    @Volatile
    private var liteModeCache: Boolean? = null

    @Volatile
    private var commentMediaCache: Boolean? = null

    @Volatile
    private var speed3xCache: Boolean? = null

    @Volatile
    private var backgroundPlayCache: Boolean? = null

    @Volatile
    private var creatorHdCache: Boolean? = null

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

    /** Whether the startup and splash flags are forced for a faster launch. On by default. */
    @JvmStatic
    fun isAppStartupEnabled(ctx: Context?): Boolean {
        if (ctx == null) return true
        return prefs(ctx).getBoolean(KEY_APP_STARTUP, true)
    }

    /** Hot-path read for the flag hook; cached until the switch changes or settings reset. */
    @JvmStatic
    fun isAppStartupEnabled(): Boolean {
        val cached = appStartupCache
        if (cached != null) return cached
        val ctx = HandleSettings.appContext() ?: return true
        val loaded = prefs(ctx).getBoolean(KEY_APP_STARTUP, true)
        appStartupCache = loaded
        return loaded
    }

    @JvmStatic
    fun setAppStartupEnabled(ctx: Context?, value: Boolean) {
        if (ctx == null) return
        appStartupCache = value
        prefs(ctx).edit().putBoolean(KEY_APP_STARTUP, value).apply()
    }

    @JvmStatic
    fun invalidateAppStartup() {
        appStartupCache = null
    }

    /** Whether exp_lite_mode_config is forced to 511. Off by default. */
    @JvmStatic
    fun isLiteModeEnabled(ctx: Context?): Boolean {
        if (ctx == null) return false
        return prefs(ctx).getBoolean(KEY_LITE_MODE, false)
    }

    /** Hot-path read for the flag hook; cached until the switch changes or settings reset. */
    @JvmStatic
    fun isLiteModeEnabled(): Boolean {
        val cached = liteModeCache
        if (cached != null) return cached
        val ctx = HandleSettings.appContext() ?: return false
        val loaded = prefs(ctx).getBoolean(KEY_LITE_MODE, false)
        liteModeCache = loaded
        return loaded
    }

    @JvmStatic
    fun setLiteModeEnabled(ctx: Context?, value: Boolean) {
        if (ctx == null) return
        liteModeCache = value
        prefs(ctx).edit().putBoolean(KEY_LITE_MODE, value).apply()
    }

    @JvmStatic
    fun invalidateLiteMode() {
        liteModeCache = null
    }

    /** Whether TikTok's comment photo, live photo, multi-photo and sticker flags are forced. */
    @JvmStatic
    fun isCommentMediaEnabled(ctx: Context?): Boolean {
        if (ctx == null) return false
        return prefs(ctx).getBoolean(KEY_COMMENT_MEDIA, false)
    }

    /** Hot-path read for the flag hook; cached until the switch changes or settings reset. */
    @JvmStatic
    fun isCommentMediaEnabled(): Boolean {
        val cached = commentMediaCache
        if (cached != null) return cached
        val ctx = HandleSettings.appContext() ?: return false
        val loaded = prefs(ctx).getBoolean(KEY_COMMENT_MEDIA, false)
        commentMediaCache = loaded
        return loaded
    }

    @JvmStatic
    fun setCommentMediaEnabled(ctx: Context?, value: Boolean) {
        if (ctx == null) return
        commentMediaCache = value
        prefs(ctx).edit().putBoolean(KEY_COMMENT_MEDIA, value).apply()
    }

    @JvmStatic
    fun invalidateCommentMedia() {
        commentMediaCache = null
    }

    /** Whether TikTok's 3x speed and long-press speed-up flags are forced. */
    @JvmStatic
    fun isSpeed3xEnabled(ctx: Context?): Boolean {
        if (ctx == null) return false
        return prefs(ctx).getBoolean(KEY_SPEED_3X, false)
    }

    /** Hot-path read for the flag hook; cached until the switch changes or settings reset. */
    @JvmStatic
    fun isSpeed3xEnabled(): Boolean {
        val cached = speed3xCache
        if (cached != null) return cached
        val ctx = HandleSettings.appContext() ?: return false
        val loaded = prefs(ctx).getBoolean(KEY_SPEED_3X, false)
        speed3xCache = loaded
        return loaded
    }

    @JvmStatic
    fun setSpeed3xEnabled(ctx: Context?, value: Boolean) {
        if (ctx == null) return
        speed3xCache = value
        prefs(ctx).edit().putBoolean(KEY_SPEED_3X, value).apply()
    }

    @JvmStatic
    fun invalidateSpeed3x() {
        speed3xCache = null
    }

    /** Whether background and picture-in-picture feed playback flags are forced. */
    @JvmStatic
    fun isBackgroundPlayEnabled(ctx: Context?): Boolean {
        if (ctx == null) return false
        return prefs(ctx).getBoolean(KEY_BACKGROUND_PLAY, false)
    }

    /** Hot-path read for the flag hook; cached until the switch changes or settings reset. */
    @JvmStatic
    fun isBackgroundPlayEnabled(): Boolean {
        val cached = backgroundPlayCache
        if (cached != null) return cached
        val ctx = HandleSettings.appContext() ?: return false
        val loaded = prefs(ctx).getBoolean(KEY_BACKGROUND_PLAY, false)
        backgroundPlayCache = loaded
        return loaded
    }

    @JvmStatic
    fun setBackgroundPlayEnabled(ctx: Context?, value: Boolean) {
        if (ctx == null) return
        backgroundPlayCache = value
        prefs(ctx).edit().putBoolean(KEY_BACKGROUND_PLAY, value).apply()
    }

    @JvmStatic
    fun invalidateBackgroundPlay() {
        backgroundPlayCache = null
    }

    /** Whether HD/4K import, recording and high-quality creator upload flags are forced. */
    @JvmStatic
    fun isCreatorHdEnabled(ctx: Context?): Boolean {
        if (ctx == null) return false
        return prefs(ctx).getBoolean(KEY_CREATOR_HD, false)
    }

    /** Hot-path read for the flag hook; cached until the switch changes or settings reset. */
    @JvmStatic
    fun isCreatorHdEnabled(): Boolean {
        val cached = creatorHdCache
        if (cached != null) return cached
        val ctx = HandleSettings.appContext() ?: return false
        val loaded = prefs(ctx).getBoolean(KEY_CREATOR_HD, false)
        creatorHdCache = loaded
        return loaded
    }

    @JvmStatic
    fun setCreatorHdEnabled(ctx: Context?, value: Boolean) {
        if (ctx == null) return
        creatorHdCache = value
        prefs(ctx).edit().putBoolean(KEY_CREATOR_HD, value).apply()
    }

    @JvmStatic
    fun invalidateCreatorHd() {
        creatorHdCache = null
    }

    private fun prefs(ctx: Context): SharedPreferences =
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}

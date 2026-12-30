package app.onlynazril.extension.tiktok.settings

import android.content.Context

/**
 * The feed search suggestion switch and the More tweaks flags.
 */
object FeedSearchSettings {
    private const val KEY_HIDDEN = "feed_search_hidden"
    private const val KEY_SEARCH_ANIMATION = "search_animation_enabled"
    private const val KEY_SEAMLESS_LEGACY = "seamless_search_enabled"
    private const val KEY_QUICK_OPEN_LEGACY = "quick_video_opening_enabled"
    private const val KEY_AVATAR_LEFT = "profile_avatar_left"
    private const val KEY_APP_STARTUP = "improve_app_startup_enabled"
    private const val KEY_LITE_MODE = "lite_mode_startup_enabled"
    private const val KEY_COMMENT_MEDIA = "comment_media_enabled"
    private const val KEY_SPEED_3X = "speed_3x_enabled"
    private const val KEY_CREATOR_HD = "creator_hd_enabled"

    private val searchAnimation = CachedBooleanSetting(KEY_SEARCH_ANIMATION, true)
    private val avatarLeft = CachedBooleanSetting(KEY_AVATAR_LEFT, true)
    private val appStartup = CachedBooleanSetting(KEY_APP_STARTUP, true)
    private val liteMode = CachedBooleanSetting(KEY_LITE_MODE, false)
    private val commentMedia = CachedBooleanSetting(KEY_COMMENT_MEDIA, false)
    private val speed3x = CachedBooleanSetting(KEY_SPEED_3X, false)
    private val creatorHd = CachedBooleanSetting(KEY_CREATOR_HD, false)

    @JvmStatic
    fun isHidden(ctx: Context?): Boolean = SettingsStore.boolean(ctx, KEY_HIDDEN, true)

    @JvmStatic
    fun isHidden(): Boolean = isHidden(HandleSettings.appContext())

    @JvmStatic
    fun setHidden(ctx: Context?, value: Boolean) {
        SettingsStore.putBoolean(ctx, KEY_HIDDEN, value)
    }

    /** Whether the improved search animation flags are forced on. On by default. */
    @JvmStatic
    fun isSearchAnimationEnabled(ctx: Context?): Boolean {
        if (ctx == null) return true
        return searchAnimationEnabledIn(ctx)
    }

    /** Hot-path read for the flag hook; cached until the switch changes or settings reset. */
    @JvmStatic
    fun isSearchAnimationEnabled(): Boolean = searchAnimation.getCached()

    @JvmStatic
    fun setSearchAnimationEnabled(ctx: Context?, value: Boolean) {
        if (ctx == null) return
        searchAnimation.set(ctx, value)
        SettingsStore.prefs(ctx).edit()
            .remove(KEY_SEAMLESS_LEGACY)
            .remove(KEY_QUICK_OPEN_LEGACY)
            .apply()
    }

    @JvmStatic
    fun invalidateSearchAnimation() {
        searchAnimation.invalidate()
    }

    // Legacy split switches: the combined switch stays on only if both were on.
    private fun searchAnimationEnabledIn(ctx: Context): Boolean {
        val prefs = SettingsStore.prefs(ctx)
        if (prefs.contains(KEY_SEARCH_ANIMATION)) {
            return prefs.getBoolean(KEY_SEARCH_ANIMATION, true)
        }
        return prefs.getBoolean(KEY_SEAMLESS_LEGACY, true) &&
            prefs.getBoolean(KEY_QUICK_OPEN_LEGACY, true)
    }

    /** Whether the profile header is forced to place the avatar and info block on the left. On by default. */
    @JvmStatic
    fun isProfileAvatarLeftEnabled(ctx: Context?): Boolean = avatarLeft.get(ctx)

    /** Hot-path read for the flag hook; cached until the switch changes or settings reset. */
    @JvmStatic
    fun isProfileAvatarLeftEnabled(): Boolean = avatarLeft.getCached()

    @JvmStatic
    fun setProfileAvatarLeftEnabled(ctx: Context?, value: Boolean) {
        avatarLeft.set(ctx, value)
    }

    @JvmStatic
    fun invalidateProfileAvatarLeft() {
        avatarLeft.invalidate()
    }

    /** Whether the startup and splash flags are forced for a faster launch. On by default. */
    @JvmStatic
    fun isAppStartupEnabled(ctx: Context?): Boolean = appStartup.get(ctx)

    /** Hot-path read for the flag hook; cached until the switch changes or settings reset. */
    @JvmStatic
    fun isAppStartupEnabled(): Boolean = appStartup.getCached()

    @JvmStatic
    fun setAppStartupEnabled(ctx: Context?, value: Boolean) {
        appStartup.set(ctx, value)
    }

    @JvmStatic
    fun invalidateAppStartup() {
        appStartup.invalidate()
    }

    /** Whether exp_lite_mode_config is forced to 511. Off by default. */
    @JvmStatic
    fun isLiteModeEnabled(ctx: Context?): Boolean = liteMode.get(ctx)

    /** Hot-path read for the flag hook; cached until the switch changes or settings reset. */
    @JvmStatic
    fun isLiteModeEnabled(): Boolean = liteMode.getCached()

    @JvmStatic
    fun setLiteModeEnabled(ctx: Context?, value: Boolean) {
        liteMode.set(ctx, value)
    }

    @JvmStatic
    fun invalidateLiteMode() {
        liteMode.invalidate()
    }

    /** Whether TikTok's comment photo, live photo, multi-photo and sticker flags are forced. */
    @JvmStatic
    fun isCommentMediaEnabled(ctx: Context?): Boolean = commentMedia.get(ctx)

    /** Hot-path read for the flag hook; cached until the switch changes or settings reset. */
    @JvmStatic
    fun isCommentMediaEnabled(): Boolean = commentMedia.getCached()

    @JvmStatic
    fun setCommentMediaEnabled(ctx: Context?, value: Boolean) {
        commentMedia.set(ctx, value)
    }

    @JvmStatic
    fun invalidateCommentMedia() {
        commentMedia.invalidate()
    }

    /** Whether TikTok's 3x speed and long-press speed-up flags are forced. */
    @JvmStatic
    fun isSpeed3xEnabled(ctx: Context?): Boolean = speed3x.get(ctx)

    /** Hot-path read for the flag hook; cached until the switch changes or settings reset. */
    @JvmStatic
    fun isSpeed3xEnabled(): Boolean = speed3x.getCached()

    @JvmStatic
    fun setSpeed3xEnabled(ctx: Context?, value: Boolean) {
        speed3x.set(ctx, value)
    }

    @JvmStatic
    fun invalidateSpeed3x() {
        speed3x.invalidate()
    }

    /** Whether HD/4K import, recording and high-quality creator upload flags are forced. */
    @JvmStatic
    fun isCreatorHdEnabled(ctx: Context?): Boolean = creatorHd.get(ctx)

    /** Hot-path read for the flag hook; cached until the switch changes or settings reset. */
    @JvmStatic
    fun isCreatorHdEnabled(): Boolean = creatorHd.getCached()

    @JvmStatic
    fun setCreatorHdEnabled(ctx: Context?, value: Boolean) {
        creatorHd.set(ctx, value)
    }

    @JvmStatic
    fun invalidateCreatorHd() {
        creatorHd.invalidate()
    }

    /** Drops every hot-path cache after a full settings reset. */
    @JvmStatic
    fun invalidateAll() {
        searchAnimation.invalidate()
        avatarLeft.invalidate()
        appStartup.invalidate()
        liteMode.invalidate()
        commentMedia.invalidate()
        speed3x.invalidate()
        creatorHd.invalidate()
    }
}

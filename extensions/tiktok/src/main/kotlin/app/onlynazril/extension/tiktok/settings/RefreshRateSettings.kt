package app.onlynazril.extension.tiktok.settings

import android.content.Context

/**
 * The app-refresh-rate choice.
 *
 * 0 means the system default: Android and TikTok keep their own decision. The other values are the
 * fixed rates the Tweaks screen offers. Anything else falls back to the default, so a bad stored
 * value can never make the app ask for a rate the screen does not show.
 */
object RefreshRateSettings {
    private const val KEY_FPS = "refresh_rate_fps"
    private const val KEY_KEEP = "keep_refresh_rate"

    @JvmField
    val DEFAULT_FPS: Int = 0

    @JvmField
    val CHOICES: IntArray = intArrayOf(DEFAULT_FPS, 60, 90, 120)

    @JvmStatic
    fun fps(ctx: Context?): Int {
        val value = SettingsStore.int(ctx, KEY_FPS, DEFAULT_FPS)
        return if (value in CHOICES) value else DEFAULT_FPS
    }

    @JvmStatic
    fun fps(): Int = fps(HandleSettings.appContext())

    @JvmStatic
    fun setFps(ctx: Context?, fps: Int) {
        val value = if (fps in CHOICES) fps else DEFAULT_FPS
        SettingsStore.putInt(ctx, KEY_FPS, value)
    }

    @JvmStatic
    fun isKeepRefreshRateEnabled(ctx: Context?): Boolean =
        SettingsStore.boolean(ctx, KEY_KEEP, false)

    @JvmStatic
    fun isKeepRefreshRateEnabled(): Boolean =
        isKeepRefreshRateEnabled(HandleSettings.appContext())

    @JvmStatic
    fun setKeepRefreshRateEnabled(ctx: Context?, value: Boolean) {
        SettingsStore.putBoolean(ctx, KEY_KEEP, value)
    }
}

package app.onlynazril.extension.tiktok.settings

import android.content.Context
import android.content.SharedPreferences

/**
 * The app-refresh-rate choice.
 *
 * 0 means the system default: Android and TikTok keep their own decision. The other values are the
 * fixed rates the Tweaks screen offers. Anything else falls back to the default, so a bad stored
 * value can never make the app ask for a rate the screen does not show.
 */
object RefreshRateSettings {
    private const val PREFS = "tiktokHandle_prefs"
    private const val KEY_FPS = "refresh_rate_fps"
    private const val KEY_KEEP = "keep_refresh_rate"

    @JvmField
    val DEFAULT_FPS: Int = 0

    @JvmField
    val CHOICES: IntArray = intArrayOf(DEFAULT_FPS, 60, 90, 120)

    @JvmStatic
    fun fps(ctx: Context?): Int {
        if (ctx == null) return DEFAULT_FPS
        val value = prefs(ctx).getInt(KEY_FPS, DEFAULT_FPS)
        var index = 0
        while (index < CHOICES.size) {
            if (CHOICES[index] == value) return value
            index++
        }
        return DEFAULT_FPS
    }

    @JvmStatic
    fun fps(): Int = fps(HandleSettings.appContext())

    @JvmStatic
    fun setFps(ctx: Context?, fps: Int) {
        if (ctx == null) return
        var value = DEFAULT_FPS
        var index = 0
        while (index < CHOICES.size) {
            if (CHOICES[index] == fps) {
                value = fps
                break
            }
            index++
        }
        prefs(ctx).edit().putInt(KEY_FPS, value).apply()
    }

    @JvmStatic
    fun isKeepRefreshRateEnabled(ctx: Context?): Boolean {
        if (ctx == null) return false
        return prefs(ctx).getBoolean(KEY_KEEP, false)
    }

    @JvmStatic
    fun isKeepRefreshRateEnabled(): Boolean = isKeepRefreshRateEnabled(HandleSettings.appContext())

    @JvmStatic
    fun setKeepRefreshRateEnabled(ctx: Context?, value: Boolean) {
        if (ctx == null) return
        prefs(ctx).edit().putBoolean(KEY_KEEP, value).apply()
    }

    private fun prefs(ctx: Context): SharedPreferences =
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}

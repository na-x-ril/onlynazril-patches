package app.onlynazril.extension.tiktok.settings

import android.content.Context
import android.content.SharedPreferences

/**
 * The switch behind the speed-up-only touch guard.
 *
 * The value is read once per process: the guard runs on every touch event of the feed, and the
 * switch is only changed from the Tweaks screen, which asks for a restart.
 */
object SpeedOnlySettings {
    private const val PREFS = "tiktokHandle_prefs"
    private const val KEY_ENABLED = "speed_up_only"

    @Volatile
    private var cached: Boolean? = null

    @JvmStatic
    fun isEnabled(ctx: Context?): Boolean {
        if (ctx == null) return false
        val value = cached
        if (value != null) return value
        val loaded = prefs(ctx).getBoolean(KEY_ENABLED, true)
        cached = loaded
        return loaded
    }

    @JvmStatic
    fun setEnabled(ctx: Context?, value: Boolean) {
        cached = value
        if (ctx != null) prefs(ctx).edit().putBoolean(KEY_ENABLED, value).apply()
    }

    /** Drops the cached answer, so a reset is visible in this process too. */
    @JvmStatic
    fun invalidate() {
        cached = null
    }

    private fun prefs(ctx: Context): SharedPreferences =
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}

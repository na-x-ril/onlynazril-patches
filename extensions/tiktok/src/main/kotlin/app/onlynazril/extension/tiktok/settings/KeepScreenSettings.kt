package app.onlynazril.extension.tiktok.settings

import android.content.Context
import android.content.SharedPreferences

/**
 * The keep-screen switch.
 *
 * One flag, on out of the box. It only holds a window awake while that screen is resumed, so the
 * cost is limited to the time TikTok is actually in front; off returns the system timeout.
 */
object KeepScreenSettings {
    private const val PREFS = "tiktokHandle_prefs"
    private const val KEY = "keep_screen_enabled"

    @JvmStatic
    fun isEnabled(ctx: Context?): Boolean {
        if (ctx == null) return true
        return prefs(ctx).getBoolean(KEY, true)
    }

    @JvmStatic
    fun setEnabled(ctx: Context?, value: Boolean) {
        if (ctx == null) return
        prefs(ctx).edit().putBoolean(KEY, value).apply()
    }

    private fun prefs(ctx: Context): SharedPreferences =
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}

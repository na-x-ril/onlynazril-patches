package app.onlynazril.extension.tiktok.settings

import android.content.Context
import android.content.SharedPreferences

/**
 * The diagnostics switch. Off, the extension keeps the cheap lines and skips every stack walk; on,
 * it logs everything, including the app frames that name a caller.
 */
object DebugSettings {
    private const val PREFS = "tiktokHandle_prefs"
    private const val KEY = "debug_verbose"

    @JvmStatic
    fun isVerbose(ctx: Context?): Boolean =
        ctx != null && prefs(ctx).getBoolean(KEY, false)

    @JvmStatic
    fun setVerbose(ctx: Context?, value: Boolean) {
        if (ctx == null) return
        prefs(ctx).edit().putBoolean(KEY, value).apply()
    }

    private fun prefs(ctx: Context): SharedPreferences =
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}

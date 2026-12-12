package app.onlynazril.extension.tiktok.settings

import android.content.Context
import android.content.SharedPreferences

/**
 * The pause-panel image-search switch.
 */
object PauseImageSearchSettings {
    private const val PREFS = "tiktokHandle_prefs"
    private const val KEY_DISABLED = "pause_image_search_disabled"

    @JvmStatic
    fun isDisabled(ctx: Context?): Boolean {
        if (ctx == null) return true
        return prefs(ctx).getBoolean(KEY_DISABLED, true)
    }

    @JvmStatic
    fun isDisabled(): Boolean = isDisabled(HandleSettings.appContext())

    @JvmStatic
    fun setDisabled(ctx: Context?, value: Boolean) {
        if (ctx == null) return
        prefs(ctx).edit().putBoolean(KEY_DISABLED, value).apply()
    }

    private fun prefs(ctx: Context): SharedPreferences =
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}

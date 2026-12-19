package app.onlynazril.extension.tiktok.settings

import android.content.Context
import android.content.SharedPreferences

/** The always-auto-translate-comments switch. On by default. */
object CommentTranslateSettings {
    private const val PREFS = "tiktokHandle_prefs"
    private const val KEY = "comment_translate_enabled"

    @JvmStatic
    fun isEnabled(ctx: Context?): Boolean {
        if (ctx == null) return true
        return prefs(ctx).getBoolean(KEY, true)
    }

    @JvmStatic
    fun isEnabled(): Boolean = isEnabled(HandleSettings.appContext())

    @JvmStatic
    fun setEnabled(ctx: Context?, value: Boolean) {
        if (ctx == null) return
        prefs(ctx).edit().putBoolean(KEY, value).apply()
    }

    private fun prefs(ctx: Context): SharedPreferences =
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}

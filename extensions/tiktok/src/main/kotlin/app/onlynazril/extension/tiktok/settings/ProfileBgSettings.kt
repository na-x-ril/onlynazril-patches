package app.onlynazril.extension.tiktok.settings

import android.content.Context
import android.content.SharedPreferences

/**
 * The profile-background switch.
 *
 * The app ships the feature behind an AB-test allow list (profile_bg_in_allow_list), so the switch
 * answers that gate for accounts the server has not rolled out to. Off out of the box.
 */
object ProfileBgSettings {
    private const val PREFS = "tiktokHandle_prefs"
    private const val KEY_ENABLED = "profile_bg_enabled"

    @JvmStatic
    fun isEnabled(ctx: Context?): Boolean =
        ctx != null && prefs(ctx).getBoolean(KEY_ENABLED, false)

    @JvmStatic
    fun isEnabled(): Boolean = isEnabled(appContext())

    @JvmStatic
    fun setEnabled(ctx: Context?, value: Boolean) {
        if (ctx == null) return
        prefs(ctx).edit().putBoolean(KEY_ENABLED, value).apply()
    }

    /** The gate the patch asks: the master there is the switch itself. */
    @JvmStatic
    fun forceOn(): Boolean = isEnabled(appContext())

    private fun prefs(ctx: Context): SharedPreferences =
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private fun appContext(): Context? = HandleSettings.appContext()
}

package app.onlynazril.extension.tiktok.settings

import android.content.Context

/**
 * The profile-background switch.
 *
 * The app ships the feature behind an AB-test allow list (profile_bg_in_allow_list), so the switch
 * answers that gate for accounts the server has not rolled out to. Off out of the box.
 */
object ProfileBgSettings {
    private const val KEY_ENABLED = "profile_bg_enabled"

    @JvmStatic
    fun isEnabled(ctx: Context?): Boolean = SettingsStore.boolean(ctx, KEY_ENABLED, false)

    @JvmStatic
    fun isEnabled(): Boolean = isEnabled(HandleSettings.appContext())

    @JvmStatic
    fun setEnabled(ctx: Context?, value: Boolean) {
        SettingsStore.putBoolean(ctx, KEY_ENABLED, value)
    }

    /** The gate the patch asks: the master there is the switch itself. */
    @JvmStatic
    fun forceOn(): Boolean = isEnabled(HandleSettings.appContext())
}

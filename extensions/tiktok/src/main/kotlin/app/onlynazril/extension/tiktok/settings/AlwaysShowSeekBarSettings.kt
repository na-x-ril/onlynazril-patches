package app.onlynazril.extension.tiktok.settings

import android.content.Context

/** The always-show-seekbar switch. On by default. */
object AlwaysShowSeekBarSettings {
    private const val KEY = "always_show_seekbar"

    @JvmStatic
    fun isEnabled(ctx: Context?): Boolean = SettingsStore.boolean(ctx, KEY, true)

    @JvmStatic
    fun isEnabled(): Boolean = isEnabled(HandleSettings.appContext())

    @JvmStatic
    fun setEnabled(ctx: Context?, value: Boolean) {
        SettingsStore.putBoolean(ctx, KEY, value)
    }
}

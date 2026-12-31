package app.onlynazril.extension.tiktok.settings

import android.content.Context

/**
 * The keep-screen switch.
 *
 * One flag, on out of the box. It only holds a window awake while that screen is resumed, so the
 * cost is limited to the time TikTok is actually in front; off returns the system timeout.
 */
object KeepScreenSettings {
    private const val KEY = "keep_screen_enabled"

    @JvmStatic
    fun isEnabled(ctx: Context?): Boolean = SettingsStore.boolean(ctx, KEY, true)

    @JvmStatic
    fun setEnabled(ctx: Context?, value: Boolean) {
        SettingsStore.putBoolean(ctx, KEY, value)
    }
}

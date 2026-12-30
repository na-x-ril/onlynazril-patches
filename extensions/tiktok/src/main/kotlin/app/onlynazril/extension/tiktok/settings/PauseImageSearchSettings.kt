package app.onlynazril.extension.tiktok.settings

import android.content.Context

/**
 * The pause-panel image-search switch.
 */
object PauseImageSearchSettings {
    private const val KEY_DISABLED = "pause_image_search_disabled"

    @JvmStatic
    fun isDisabled(ctx: Context?): Boolean = SettingsStore.boolean(ctx, KEY_DISABLED, true)

    @JvmStatic
    fun isDisabled(): Boolean = isDisabled(HandleSettings.appContext())

    @JvmStatic
    fun setDisabled(ctx: Context?, value: Boolean) {
        SettingsStore.putBoolean(ctx, KEY_DISABLED, value)
    }
}

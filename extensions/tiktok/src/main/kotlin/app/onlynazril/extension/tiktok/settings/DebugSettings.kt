package app.onlynazril.extension.tiktok.settings

import android.content.Context

/**
 * The diagnostics switch. Off, the extension keeps the cheap lines and skips every stack walk; on,
 * it logs everything, including the app frames that name a caller.
 */
object DebugSettings {
    private const val KEY = "debug_verbose"

    @JvmStatic
    fun isVerbose(ctx: Context?): Boolean = SettingsStore.boolean(ctx, KEY, false)

    @JvmStatic
    fun setVerbose(ctx: Context?, value: Boolean) {
        SettingsStore.putBoolean(ctx, KEY, value)
    }
}

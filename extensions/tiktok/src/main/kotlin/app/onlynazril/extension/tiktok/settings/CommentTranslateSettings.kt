package app.onlynazril.extension.tiktok.settings

import android.content.Context

/** The always-auto-translate-comments switch. On by default. */
object CommentTranslateSettings {
    private const val KEY = "comment_translate_enabled"

    @JvmStatic
    fun isEnabled(ctx: Context?): Boolean = SettingsStore.boolean(ctx, KEY, true)

    @JvmStatic
    fun isEnabled(): Boolean = isEnabled(HandleSettings.appContext())

    @JvmStatic
    fun setEnabled(ctx: Context?, value: Boolean) {
        SettingsStore.putBoolean(ctx, KEY, value)
    }
}

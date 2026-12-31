package app.onlynazril.extension.tiktok.settings

import android.content.Context

/**
 * The hide-captcha switch.
 *
 * One switch, on out of the box. Off leaves every risk-control puzzle exactly as TikTok raised it.
 * Account verification is never hidden by the bridge whatever this says, so the switch only governs
 * the puzzle that interrupts browsing.
 */
object CaptchaSettings {
    private const val KEY_HIDE = "captcha_hide_enabled"

    @JvmStatic
    fun isEnabled(ctx: Context?): Boolean = SettingsStore.boolean(ctx, KEY_HIDE, true)

    @JvmStatic
    fun isEnabled(): Boolean = isEnabled(HandleSettings.appContext())

    @JvmStatic
    fun setEnabled(ctx: Context?, value: Boolean) {
        SettingsStore.putBoolean(ctx, KEY_HIDE, value)
    }
}

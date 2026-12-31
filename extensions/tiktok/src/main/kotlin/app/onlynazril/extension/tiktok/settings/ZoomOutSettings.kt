package app.onlynazril.extension.tiktok.settings

import android.content.Context

/** The zoom-out switch, fitted-frame scale, and vertical anchor. On by default. */
object ZoomOutSettings {
    const val ENABLED_KEY = "zoom_out_video_enabled"
    const val SCALE_KEY = "zoom_out_scale_percent"
    const val POSITION_KEY = "zoom_out_vertical_position"

    const val DEFAULT_SCALE_PERCENT = 100
    const val MIN_SCALE_PERCENT = 90
    const val MAX_SCALE_PERCENT = 100

    const val POSITION_TOP = 0
    const val POSITION_CENTER = 1
    const val POSITION_BOTTOM = 2
    const val POSITION_TIKTOK_DEFAULT = 3
    const val DEFAULT_POSITION = POSITION_TOP

    @JvmStatic
    fun isEnabled(ctx: Context?): Boolean = SettingsStore.boolean(ctx, ENABLED_KEY, true)

    @JvmStatic
    fun isEnabled(): Boolean = isEnabled(HandleSettings.appContext())

    @JvmStatic
    fun setEnabled(ctx: Context?, value: Boolean) {
        SettingsStore.putBoolean(ctx, ENABLED_KEY, value)
    }

    /** Size of the fitted frame in percent: 100 keeps the fit, 90 makes it 0.9x that size. */
    @JvmStatic
    fun scalePercent(ctx: Context?): Int {
        val stored = SettingsStore.int(ctx, SCALE_KEY, DEFAULT_SCALE_PERCENT)
        return clampScale(stored)
    }

    @JvmStatic
    fun scalePercent(): Int = scalePercent(HandleSettings.appContext())

    @JvmStatic
    fun setScalePercent(ctx: Context?, value: Int) {
        SettingsStore.putInt(ctx, SCALE_KEY, clampScale(value))
    }

    /** Vertical anchor inside the player: top (default), center, bottom, or TikTok default. */
    @JvmStatic
    fun verticalPosition(ctx: Context?): Int {
        val stored = SettingsStore.int(ctx, POSITION_KEY, DEFAULT_POSITION)
        return clampPosition(stored)
    }

    /** True when vertical placement is left to TikTok instead of being overridden. */
    @JvmStatic
    fun delegatesVerticalPosition(): Boolean =
        verticalPosition() == POSITION_TIKTOK_DEFAULT

    @JvmStatic
    fun verticalPosition(): Int = verticalPosition(HandleSettings.appContext())

    @JvmStatic
    fun setVerticalPosition(ctx: Context?, value: Int) {
        SettingsStore.putInt(ctx, POSITION_KEY, clampPosition(value))
    }

    private fun clampScale(value: Int): Int =
        value.coerceIn(MIN_SCALE_PERCENT, MAX_SCALE_PERCENT)

    private fun clampPosition(value: Int): Int =
        value.coerceIn(POSITION_TOP, POSITION_TIKTOK_DEFAULT)
}

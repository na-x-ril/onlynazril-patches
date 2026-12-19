package app.onlynazril.extension.tiktok.settings

import android.content.Context
import android.content.SharedPreferences

/** The zoom-out switch, fitted-frame scale, and vertical anchor. On by default. */
object ZoomOutSettings {
    private const val PREFS = "tiktokHandle_prefs"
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
    fun isEnabled(ctx: Context?): Boolean {
        if (ctx == null) return true
        return prefs(ctx).getBoolean(ENABLED_KEY, true)
    }

    @JvmStatic
    fun isEnabled(): Boolean = isEnabled(HandleSettings.appContext())

    @JvmStatic
    fun setEnabled(ctx: Context?, value: Boolean) {
        if (ctx == null) return
        prefs(ctx).edit().putBoolean(ENABLED_KEY, value).apply()
    }

    /** Size of the fitted frame in percent: 100 keeps the fit, 90 makes it 0.9x that size. */
    @JvmStatic
    fun scalePercent(ctx: Context?): Int {
        if (ctx == null) return DEFAULT_SCALE_PERCENT
        val stored = prefs(ctx).getInt(SCALE_KEY, DEFAULT_SCALE_PERCENT)
        return clampScale(stored)
    }

    @JvmStatic
    fun scalePercent(): Int = scalePercent(HandleSettings.appContext())

    @JvmStatic
    fun setScalePercent(ctx: Context?, value: Int) {
        if (ctx == null) return
        prefs(ctx).edit().putInt(SCALE_KEY, clampScale(value)).apply()
    }

    /** Vertical anchor inside the player: top (default), center, bottom, or TikTok default. */
    @JvmStatic
    fun verticalPosition(ctx: Context?): Int {
        if (ctx == null) return DEFAULT_POSITION
        val stored = prefs(ctx).getInt(POSITION_KEY, DEFAULT_POSITION)
        return Math.max(POSITION_TOP, Math.min(POSITION_TIKTOK_DEFAULT, stored))
    }

    /** True when vertical placement is left to TikTok instead of being overridden. */
    @JvmStatic
    fun delegatesVerticalPosition(): Boolean =
        verticalPosition() == POSITION_TIKTOK_DEFAULT

    @JvmStatic
    fun verticalPosition(): Int = verticalPosition(HandleSettings.appContext())

    @JvmStatic
    fun setVerticalPosition(ctx: Context?, value: Int) {
        if (ctx == null) return
        val clamped = Math.max(POSITION_TOP, Math.min(POSITION_TIKTOK_DEFAULT, value))
        prefs(ctx).edit().putInt(POSITION_KEY, clamped).apply()
    }

    private fun clampScale(value: Int): Int =
        Math.max(MIN_SCALE_PERCENT, Math.min(MAX_SCALE_PERCENT, value))

    private fun prefs(ctx: Context): SharedPreferences =
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}

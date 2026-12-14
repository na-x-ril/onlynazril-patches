package app.onlynazril.extension.tiktok.settings

import android.content.Context
import android.content.SharedPreferences

/**
 * The download switches.
 *
 * The master is off out of the box, so a fresh install downloads nothing until it is asked to. Once
 * it is on, the three below say how: whether the file is fetched without the watermark, whether the
 * entry is offered in every share sheet (not only a photo post's), and whether the highest bitrate
 * variant is taken instead of the default one.
 */
object DownloadSettings {
    private const val PREFS = "tiktokHandle_prefs"
    private const val KEY_ENABLED = "download_enabled"
    private const val KEY_NO_WATERMARK = "download_no_watermark"
    private const val KEY_EVERY_SHEET = "download_every_sheet"
    private const val KEY_BEST_QUALITY = "download_best_quality"

    @JvmStatic
    fun isEnabled(ctx: Context?): Boolean =
        ctx != null && prefs(ctx).getBoolean(KEY_ENABLED, false)

    @JvmStatic
    fun isEnabled(): Boolean = isEnabled(appContext())

    @JvmStatic
    fun isNoWatermarkEnabled(ctx: Context?): Boolean =
        ctx == null || prefs(ctx).getBoolean(KEY_NO_WATERMARK, true)

    @JvmStatic
    fun isEverySheetEnabled(ctx: Context?): Boolean =
        ctx == null || prefs(ctx).getBoolean(KEY_EVERY_SHEET, true)

    @JvmStatic
    fun isBestQualityEnabled(ctx: Context?): Boolean =
        ctx == null || prefs(ctx).getBoolean(KEY_BEST_QUALITY, true)

    @JvmStatic
    fun setEnabled(ctx: Context?, value: Boolean) {
        if (ctx == null) return
        prefs(ctx).edit().putBoolean(KEY_ENABLED, value).apply()
    }

    @JvmStatic
    fun setNoWatermarkEnabled(ctx: Context?, value: Boolean) {
        if (ctx == null) return
        prefs(ctx).edit().putBoolean(KEY_NO_WATERMARK, value).apply()
    }

    @JvmStatic
    fun setEverySheetEnabled(ctx: Context?, value: Boolean) {
        if (ctx == null) return
        prefs(ctx).edit().putBoolean(KEY_EVERY_SHEET, value).apply()
    }

    @JvmStatic
    fun setBestQualityEnabled(ctx: Context?, value: Boolean) {
        if (ctx == null) return
        prefs(ctx).edit().putBoolean(KEY_BEST_QUALITY, value).apply()
    }

    /** The gate the hooks ask: the master, and the one that decides where the entry appears. */
    @JvmStatic
    fun everySheetOn(): Boolean {
        val ctx = appContext() ?: return false
        return isEnabled(ctx) && isEverySheetEnabled(ctx)
    }

    /** The gate the URL substitution asks. */
    @JvmStatic
    fun noWatermarkOn(): Boolean {
        val ctx = appContext() ?: return false
        return isEnabled(ctx) && isNoWatermarkEnabled(ctx)
    }

    /** The gate the quality resolver asks. */
    @JvmStatic
    fun bestQualityOn(): Boolean {
        val ctx = appContext() ?: return false
        return isEnabled(ctx) && isBestQualityEnabled(ctx)
    }

    private fun prefs(ctx: Context): SharedPreferences =
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private fun appContext(): Context? = HandleSettings.appContext()
}

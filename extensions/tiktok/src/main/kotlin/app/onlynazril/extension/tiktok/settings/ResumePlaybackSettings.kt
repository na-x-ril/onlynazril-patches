package app.onlynazril.extension.tiktok.settings

import android.content.Context
import android.content.SharedPreferences

/**
 * Resume playback's own switches: whether the feature runs, and the two thresholds that decide
 * which positions are worth keeping.
 *
 * A position is saved only when it is past the start threshold and still at least the end
 * threshold away from the video's end. The defaults are 4 seconds on each side.
 */
object ResumePlaybackSettings {
    private const val PREFS = "tiktokHandle_prefs"
    private const val KEY_ENABLED = "resume_playback_enabled"
    private const val KEY_START = "resume_playback_start_s"
    private const val KEY_END = "resume_playback_end_s"

    private const val DEFAULT_ENABLED = false
    private const val DEFAULT_THRESHOLD_S = 4
    private const val MAX_THRESHOLD_S = 24 * 60 * 60

    @JvmStatic
    fun isEnabled(ctx: Context?): Boolean =
        ctx != null && prefs(ctx).getBoolean(KEY_ENABLED, DEFAULT_ENABLED)

    @JvmStatic
    fun isEnabled(): Boolean = isEnabled(appContext())

    @JvmStatic
    fun setEnabled(ctx: Context?, value: Boolean) {
        if (ctx == null) return
        prefs(ctx).edit().putBoolean(KEY_ENABLED, value).apply()
    }

    /** Seconds skipped at the start: no position is saved before this. */
    @JvmStatic
    fun startSeconds(ctx: Context?): Int = seconds(ctx, KEY_START)

    /** Seconds kept clear at the end: no position is saved when less than this remains. */
    @JvmStatic
    fun endSeconds(ctx: Context?): Int = seconds(ctx, KEY_END)

    @JvmStatic
    fun setStartSeconds(ctx: Context?, value: Long) {
        putSeconds(ctx, KEY_START, value)
    }

    @JvmStatic
    fun setEndSeconds(ctx: Context?, value: Long) {
        putSeconds(ctx, KEY_END, value)
    }

    private fun seconds(ctx: Context?, key: String): Int {
        if (ctx == null) return DEFAULT_THRESHOLD_S
        val value = prefs(ctx).getInt(key, DEFAULT_THRESHOLD_S)
        if (value < 0) return 0
        return Math.min(value, MAX_THRESHOLD_S)
    }

    private fun putSeconds(ctx: Context?, key: String, value: Long) {
        if (ctx == null) return
        val clamped = Math.max(0L, Math.min(value, MAX_THRESHOLD_S.toLong())).toInt()
        prefs(ctx).edit().putInt(key, clamped).apply()
    }

    private fun prefs(ctx: Context): SharedPreferences =
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** The process context, also used by the playback side which lives in another package. */
    @JvmStatic
    fun appContext(): Context? = HandleSettings.appContext()
}

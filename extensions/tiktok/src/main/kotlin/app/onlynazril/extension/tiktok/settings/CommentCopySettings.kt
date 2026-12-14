package app.onlynazril.extension.tiktok.settings

import android.content.Context
import android.content.SharedPreferences

/**
 * The copy-comment switch.
 *
 * One switch, and it is on out of the box: copying a comment gives the comment's own text and
 * leaves the username out. Off restores TikTok's own copied string, username and all.
 *
 * It is not part of the @handle stamp and takes no surface switch: what the clipboard receives has
 * nothing to do with what a name is drawn with, so no other switch may change it.
 */
object CommentCopySettings {
    private const val PREFS = "tiktokHandle_prefs"
    private const val KEY_WITHOUT_USERNAME = "comment_copy_without_username"

    @JvmStatic
    fun isEnabled(ctx: Context?): Boolean {
        if (ctx == null) return true
        return prefs(ctx).getBoolean(KEY_WITHOUT_USERNAME, true)
    }

    @JvmStatic
    fun isEnabled(): Boolean = isEnabled(appContext())

    @JvmStatic
    fun setEnabled(ctx: Context?, value: Boolean) {
        if (ctx == null) return
        prefs(ctx).edit().putBoolean(KEY_WITHOUT_USERNAME, value).apply()
    }

    private fun prefs(ctx: Context): SharedPreferences =
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private fun appContext(): Context? = HandleSettings.appContext()
}

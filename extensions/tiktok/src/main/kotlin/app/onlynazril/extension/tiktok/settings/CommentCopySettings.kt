package app.onlynazril.extension.tiktok.settings

import android.content.Context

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
    private const val KEY_WITHOUT_USERNAME = "comment_copy_without_username"

    @JvmStatic
    fun isEnabled(ctx: Context?): Boolean = SettingsStore.boolean(ctx, KEY_WITHOUT_USERNAME, true)

    @JvmStatic
    fun isEnabled(): Boolean = isEnabled(HandleSettings.appContext())

    @JvmStatic
    fun setEnabled(ctx: Context?, value: Boolean) {
        SettingsStore.putBoolean(ctx, KEY_WITHOUT_USERNAME, value)
    }
}

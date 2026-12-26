package app.onlynazril.extension.tiktok.settings

import android.content.Context
import android.content.SharedPreferences

import app.onlynazril.extension.tiktok.internal.Debug
import app.onlynazril.extension.tiktok.settings.reset as resetCustomFont

/**
 * Puts every switch back to its default.
 *
 * All the settings of this bundle live in one private prefs file, so a reset is a clear of that
 * file. The install-prompt marker is carried across: it only says that the setup prompt was shown,
 * and clearing it would ask for the same restart again without anything having changed.
 */
object SettingsReset {
    private const val PREFS = "tiktokHandle_prefs"
    /** Mirrors RestartPrompt's key; it stays private there, so the name is repeated here. */
    private const val KEY_INSTALL = "restart_prompt_install"

    @JvmStatic
    fun reset(ctx: Context?) {
        if (ctx == null) return
        // The imported fonts are files, not prefs, and the prompt promises they go too.
        resetCustomFont(ctx)
        SpeedOnlySettings.invalidate()
        FeedSearchSettings.invalidateSearchAnimation()
        FeedSearchSettings.invalidateProfileAvatarLeft()
        FeedSearchSettings.invalidateAppStartup()
        FeedSearchSettings.invalidateLiteMode()
        FeedSearchSettings.invalidateCommentMedia()
        FeedSearchSettings.invalidateSpeed3x()
        FeedSearchSettings.invalidateBackgroundPlay()
        FeedSearchSettings.invalidateCreatorHd()

        val prefs: SharedPreferences = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val asked = prefs.contains(KEY_INSTALL)
        val installed = prefs.getLong(KEY_INSTALL, 0L)

        // commit, not apply: a restart follows this call and must not race the write.
        prefs.edit().clear().commit()
        if (asked) prefs.edit().putLong(KEY_INSTALL, installed).commit()
        HandleSettings.invalidate()
        Debug.print("settings: reset to defaults" + Debug.by(4))
    }
}

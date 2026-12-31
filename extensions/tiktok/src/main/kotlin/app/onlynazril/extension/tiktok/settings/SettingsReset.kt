package app.onlynazril.extension.tiktok.settings

import android.content.Context

import app.onlynazril.extension.tiktok.internal.Debug
import app.onlynazril.extension.tiktok.internal.RestartPrompt
import app.onlynazril.extension.tiktok.settings.reset as resetCustomFont

/**
 * Puts every switch back to its default.
 *
 * All the settings of this bundle live in one private prefs file, so a reset is a clear of that
 * file. The install-prompt marker is carried across: it only says that the setup prompt was shown,
 * and clearing it would ask for the same restart again without anything having changed.
 */
object SettingsReset {
    @JvmStatic
    fun reset(ctx: Context?) {
        if (ctx == null) return
        // The imported fonts are files, not prefs, and the prompt promises they go too.
        resetCustomFont(ctx)
        SpeedOnlySettings.invalidate()
        FeedSearchSettings.invalidateAll()

        val prefs = SettingsStore.prefs(ctx)
        val installKey = RestartPrompt.KEY_INSTALL
        val asked = prefs.contains(installKey)
        val installed = prefs.getLong(installKey, 0L)

        // commit, not apply: a restart follows this call and must not race the write.
        prefs.edit().clear().commit()
        if (asked) prefs.edit().putLong(installKey, installed).commit()
        HandleSettings.invalidate()
        Debug.print("settings: reset to defaults" + Debug.by(4))
    }
}

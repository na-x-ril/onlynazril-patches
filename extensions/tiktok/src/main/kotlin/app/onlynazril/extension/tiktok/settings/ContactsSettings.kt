package app.onlynazril.extension.tiktok.settings

import android.content.Context

/** The remove-contacts-access-popup switch. On by default. */
object ContactsSettings {
    private const val KEY = "remove_contacts_popup"

    @JvmStatic
    fun isEnabled(ctx: Context?): Boolean = SettingsStore.boolean(ctx, KEY, true)

    @JvmStatic
    fun isEnabled(): Boolean = isEnabled(HandleSettings.appContext())

    @JvmStatic
    fun setEnabled(ctx: Context?, value: Boolean) {
        SettingsStore.putBoolean(ctx, KEY, value)
    }
}

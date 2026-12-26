package app.onlynazril.extension.tiktok

import android.app.Activity
import android.content.Intent

import app.onlynazril.extension.tiktok.onActivityResult as fontOnActivityResult
import app.onlynazril.extension.tiktok.settings.SettingsBackup

/** One activity-result entry for the Tweaks screen: settings backup and the font picker. */
object ActivityResults {
    @JvmStatic
    fun onActivityResult(
        activity: Activity?,
        requestCode: Int,
        resultCode: Int,
        data: Intent?,
    ) {
        if (SettingsBackup.onActivityResult(activity, requestCode, resultCode, data)) return
        fontOnActivityResult(activity, requestCode, resultCode, data)
    }
}

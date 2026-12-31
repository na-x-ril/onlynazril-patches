package app.onlynazril.extension.tiktok.streakrenew

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings

import app.onlynazril.extension.tiktok.internal.Activities
import app.onlynazril.extension.tiktok.internal.Debug
import app.onlynazril.extension.tiktok.settings.SettingsStore
import app.onlynazril.extension.tiktok.settings.StreakRenewSettings
import app.onlynazril.extension.tiktok.ui.dialogs.Prompt

import java.time.ZoneId

/**
 * Prompts once per day when the daily streak is enabled but the app is still battery optimized.
 *
 * Android and vendor power savers freeze a background app, which holds its alarm broadcast until
 * the app or screen is active again. The prompt opens the system battery-optimization request;
 * vendor autostart still has to be allowed in the system settings manually.
 */
object BackgroundPowerPrompt {
    private const val KEY_PROMPT_DAY = "streak_renew_power_prompt_day"
    private const val TITLE = "Allow background power"
    private const val MESSAGE = "Daily streak runs while TikTok is closed. Set Battery to " +
        "Unrestricted and enable Autostart, or the system may delay the send."
    private const val CONFIRM = "Open settings"

    @JvmStatic
    fun isIgnoringRestrictions(context: Context): Boolean {
        val power = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
            ?: return true
        return power.isIgnoringBatteryOptimizations(context.packageName)
    }

    /** Clears the once-per-day mark so the next resume can ask again after a settings restore. */
    @JvmStatic
    fun resetPrompt(context: Context?) {
        val app = context?.applicationContext ?: return
        SettingsStore.putLong(app, KEY_PROMPT_DAY, -1L)
    }

    @JvmStatic
    @JvmOverloads
    fun maybePrompt(context: Context?, force: Boolean = false) {
        val app = context?.applicationContext ?: return
        if (isIgnoringRestrictions(app)) return
        if (!force && !StreakRenewSettings.isEnabled(app)) return
        val today = StreakRenewSettings.epochDay(
            System.currentTimeMillis(),
            ZoneId.systemDefault(),
        )
        if (!force && SettingsStore.long(app, KEY_PROMPT_DAY, -1L) == today) return
        val activity = validActivity(context) ?: return
        SettingsStore.putLong(app, KEY_PROMPT_DAY, today)
        Prompt.show(activity, TITLE, MESSAGE, CONFIRM, Runnable { openSettings(activity) })
    }

    private fun validActivity(context: Context?): Activity? {
        val activity = Activities.of(context) ?: return null
        if (activity.isFinishing || activity.isDestroyed) return null
        return activity
    }

    private fun openSettings(activity: Activity) {
        try {
            val uri = Uri.parse("package:" + activity.packageName)
            activity.startActivity(
                Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, uri),
            )
            return
        } catch (failure: Throwable) {
            Debug.warn("streak renew: battery optimization request unavailable", failure)
        }
        try {
            activity.startActivity(
                Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS),
            )
        } catch (failure: Throwable) {
            Debug.warn("streak renew: battery optimization settings unavailable", failure)
        }
    }
}

package app.onlynazril.extension.tiktok

import android.app.Activity
import android.view.WindowManager

import app.onlynazril.extension.tiktok.settings.KeepScreenSettings

/**
 * Keeps the display awake while a TikTok screen is resumed.
 *
 * The flag lives on the window, so every activity sets it on its own resume and clears it on pause.
 * Nothing is tracked app-wide, and a screen that is not in front cannot hold the display. The
 * switch is read on every resume, so changing it takes effect the next time a screen comes forward;
 * the Tweaks row also applies it to its own window immediately.
 *
 * The hook runs at the first instruction of the app's own onResume/onPause, before TikTok has done
 * anything, so neither method may throw: a failure here would break the lifecycle method it was
 * injected into. A missing window or a failed flag call leaves the screen as the app left it.
 */
object KeepScreenBridge {
    @JvmStatic
    fun onResume(activity: Activity?) {
        apply(activity)
    }

    @JvmStatic
    fun onPause(activity: Activity?) {
        if (activity == null) return
        try {
            activity.window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } catch (_: Throwable) {
            // A window already torn down has no flags left to clear.
        }
    }

    /** Applies the current switch to one window, for a resume and for the Tweaks row. */
    @JvmStatic
    fun apply(activity: Activity?) {
        if (activity == null) return
        val flag = WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
        try {
            if (KeepScreenSettings.isEnabled(activity)) {
                activity.window.addFlags(flag)
            } else {
                activity.window.clearFlags(flag)
            }
        } catch (_: Throwable) {
            // No window, or no preferences: the screen keeps the app's own timeout.
        }
    }
}

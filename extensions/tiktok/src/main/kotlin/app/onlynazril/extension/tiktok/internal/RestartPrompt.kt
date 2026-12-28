@file:Suppress("PLATFORM_CLASS_MAPPED_TO_KOTLIN")

package app.onlynazril.extension.tiktok.internal

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import android.view.View

import app.onlynazril.extension.tiktok.ui.dialogs.Prompt

/**
 * Asks for a restart, for either reason the extension has one.
 * <p>
 * The installation reason: a freshly patched install can render a name from values the app cached before
 * this extension was there, and the extension cannot clear that cache. The app's own
 * `lastUpdateTime` is remembered, and a newer one means the APK changed since it last asked.
 * <p>
 * The change reason: the background color is applied where the app builds its views, so a screen
 * already on the display keeps the color it was built with. Every change in the Background section
 * asks, and that ask is not tied to an installation.
 * <p>
 * Both are the same prompt, built once in {@link Prompt}; only the copy and the moment differ.
 */
object RestartPrompt {
    private const val TAG = "tiktokHandle"
    private const val PREFS = "tiktokHandle_prefs"
    private const val KEY_INSTALL = "restart_prompt_install"

    private const val INSTALL_TITLE = "Restart TikTok once"
    private const val INSTALL_MESSAGE = "Restart to finish setting up."

    private const val CHANGE_TITLE = "Restart app to apply changes."

    @Volatile
    private var handled = false

    private class RestartAction(private val activity: Activity) : Runnable {
        override fun run() {
            restart(activity)
        }
    }

    /** Called where a view is in hand; does nothing when this installation has already been asked. */
    @JvmStatic
    fun maybeShow(view: View?) {
        if (view == null || handled) return
        try {
            val context = view.context
            if (context == null) return

            val appContext = context.applicationContext
            if (appContext == null) return
            val prefs = appContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            val installed = installedAt(appContext)

            if (installed <= 0 || prefs.getLong(KEY_INSTALL, 0L) >= installed) {
                handled = true
                return
            }

            val activity = validActivity(context)
            if (activity == null) return

            handled = true
            prefs.edit().putLong(KEY_INSTALL, installed).apply()
            Debug.mark("restart prompt asked")
            Debug.print("restart prompt: asked, install=" + installed + Debug.by(4))
            Prompt.show(activity, INSTALL_TITLE, INSTALL_MESSAGE, RestartAction(activity))
        } catch (t: Throwable) {
            if (Debug.verbose()) Log.w(TAG, "restart prompt failed", t)
        }
    }

    /**
     * Asks on purpose, after a setting that only a fresh process can pick up. Not tied to an
     * installation, and dropped by the prompt itself when one is already on screen.
     */
    @JvmStatic
    fun askNow(context: Context?) {
        try {
            val activity = validActivity(context)
            if (activity == null) return
            Prompt.show(activity, CHANGE_TITLE, null, RestartAction(activity))
        } catch (t: Throwable) {
            if (Debug.verbose()) Log.w(TAG, "restart prompt failed", t)
        }
    }

    /** Restarts now, from any context that leads to an Activity. */
    @JvmStatic
    fun restartNow(context: Context?) {
        try {
            val activity = validActivity(context)
            if (activity == null) return
            restart(activity)
        } catch (t: Throwable) {
            if (Debug.verbose()) Log.w(TAG, "restart failed", t)
        }
    }

    private fun validActivity(context: Context?): Activity? {
        if (context == null) return null
        val activity = Activities.of(context)
        if (activity == null || activity.isFinishing || activity.isDestroyed) {
            return null
        }
        return activity
    }

    /**
     * Restarts the app rather than only closing it: the launcher activity is put in a fresh task and
     * this process is ended, so the app comes back on its own with the state a fresh installation left
     * behind cleared.
     */
    private fun restart(activity: Activity) {
        val appContext = activity.applicationContext
        val launch = appContext.packageManager.getLaunchIntentForPackage(appContext.packageName)

        if (launch == null || launch.component == null) {
            Debug.print("restart: the launcher activity could not be resolved" + Debug.by(4))
            close(activity)
            return
        }

        try {
            val restartIntent = Intent.makeRestartActivityTask(launch.component)
            activity.startActivity(restartIntent)
            Debug.print("restart: a fresh task was started, ending this process now" + Debug.by(4))
            activity.finishAffinity()
        } catch (t: Throwable) {
            Debug.print("restart: the fresh task did not start (" + t + ")" + Debug.by(4))
            close(activity)
            return
        }

        Runtime.getRuntime().exit(0)
    }

    /** The fallback: close what is open and end the process, without bringing anything back. */
    private fun close(activity: Activity) {
        try {
            activity.finishAffinity()
        } catch (_: Throwable) {
        }
        Debug.print("restart: ending this process" + Debug.by(4))
        Runtime.getRuntime().exit(0)
    }

    private fun installedAt(context: Context): Long {
        try {
            val pm = context.packageManager
            val pkg = context.packageName
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                return pm.getPackageInfo(pkg, PackageManager.PackageInfoFlags.of(0)).lastUpdateTime
            }
            return pm.getPackageInfo(pkg, 0).lastUpdateTime
        } catch (_: Throwable) {
            return 0L
        }
    }
}

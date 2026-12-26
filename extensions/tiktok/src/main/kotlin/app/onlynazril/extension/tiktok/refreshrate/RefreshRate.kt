package app.onlynazril.extension.tiktok.refreshrate

import android.app.Activity
import android.app.Application
import android.content.Context
import android.os.Bundle
import android.view.Window
import android.view.WindowManager

import java.util.concurrent.locks.ReentrantLock

import app.onlynazril.extension.tiktok.internal.Activities
import app.onlynazril.extension.tiktok.internal.Debug
import app.onlynazril.extension.tiktok.settings.RefreshRateSettings

/**
 * Applies the refresh-rate choice to every activity.
 *
 * One lifecycle callback is installed at process start. On each resume the saved rate is put on
 * the activity's window as preferredRefreshRate, which is the public request the window manager
 * uses to pick a matching display mode. The default choice writes zero, which clears a rate chosen
 * earlier.
 *
 * A rate the panel does not support stays a request: the platform picks the closest mode it has.
 * Nothing here forces a mode id, so the app cannot be left on a mode the display did not offer.
 */
object RefreshRate {
    private val LOCK = ReentrantLock()

    @Volatile
    private var installed = false

    /** Registers the lifecycle callback once, at the earliest point a process has an Application. */
    @JvmStatic
    fun install(context: Context?) {
        if (installed || context !is Application) return
        LOCK.lock()
        try {
            if (installed) return
            context.registerActivityLifecycleCallbacks(Lifecycle())
            installed = true
        } finally {
            LOCK.unlock()
        }
    }

    /** Whether the patch installed the callback; the Tweaks selector only applies live when it did. */
    @JvmStatic
    fun isInstalled(): Boolean = installed

    /** Applies the saved rate to the activity behind this context, if any. */
    @JvmStatic
    fun applyNow(context: Context?) {
        apply(Activities.of(context))
    }

    /**
     * TikTok's own window attribute update, with the chosen app rate winning over keep while it
     * is set. When the user keeps the refresh rate, the app's preferred rate is cleared instead of
     * letting TikTok lower it.
     */
    @JvmStatic
    fun setAttributes(window: Window?, attributes: WindowManager.LayoutParams?) {
        if (window == null || attributes == null) return
        try {
            val fps = RefreshRateSettings.fps()
            if (fps > 0) {
                attributes.preferredRefreshRate = fps.toFloat()
            } else if (RefreshRateSettings.isKeepRefreshRateEnabled()) {
                attributes.preferredRefreshRate = 0f
            }
            window.attributes = attributes
        } catch (t: Throwable) {
            Debug.print("refresh rate: setAttributes failed (" + t + ")" + Debug.by(4))
        }
    }

    /** Applies the saved rate to one activity; safe to call on every resume. */
    @JvmStatic
    fun apply(activity: Activity?) {
        if (activity == null || activity.isFinishing) return

        val fps = RefreshRateSettings.fps(activity)
        try {
            val window: Window = activity.window ?: return
            val attributes: WindowManager.LayoutParams = window.attributes
            val requested = if (fps > 0) fps.toFloat() else 0f
            if (attributes.preferredRefreshRate != requested) {
                attributes.preferredRefreshRate = requested
                window.attributes = attributes
                Debug.mark("refresh rate " + (if (fps > 0) fps.toString() else "default"))
                Debug.print(
                    "refresh rate: " + (if (fps > 0) fps.toString() + " fps" else "default")
                        + Debug.by(4),
                )
            }
        } catch (t: Throwable) {
            Debug.print("refresh rate: " + t + Debug.by(4))
        }
    }

    private class Lifecycle : Application.ActivityLifecycleCallbacks {
        override fun onActivityCreated(activity: Activity, state: Bundle?) {}

        override fun onActivityStarted(activity: Activity) {}

        override fun onActivityResumed(activity: Activity) {
            apply(activity)
        }

        override fun onActivityPaused(activity: Activity) {}

        override fun onActivityStopped(activity: Activity) {}

        override fun onActivitySaveInstanceState(activity: Activity, state: Bundle) {}

        override fun onActivityDestroyed(activity: Activity) {}
    }
}

package app.onlynazril.extension.tiktok.settings

import android.app.Activity
import android.content.Intent
import android.graphics.Insets
import android.os.Build
import android.os.Bundle
import android.view.View
import android.view.WindowInsets


import java.lang.ref.WeakReference

import app.onlynazril.extension.tiktok.internal.AppContext
import app.onlynazril.extension.tiktok.ui.TweaksScreen

import com.bytedance.ies.ugc.aweme.commercialize.compliance.personalization.AdPersonalizationActivity

/**
 * Hosts the Tweaks screen in TikTok's ad-personalization activity, reached from the Home tab.
 *
 * The screen is built directly into the activity instead of through a Fragment: the whole state
 * lives in shared preferences, so a recreation (rotation, process death) just rebuilds it. The
 * screen owns its category back stack; this class only forwards the activity's back press to it.
 */
@Suppress("unused")
object TikTokActivityHook {
    private const val ACTION = "morphe_settings"
    private const val EXTRA = "morphe"

    private var currentScreen: WeakReference<TweaksScreen?> = WeakReference<TweaksScreen?>(null)

    @JvmStatic
    fun initialize(base: AdPersonalizationActivity): Boolean {
        val intent = base.intent
        if (!isOurs(intent)) return false
        AppContext.set(base.applicationContext)

        val screen = TweaksScreen(base)
        currentScreen = WeakReference<TweaksScreen?>(screen)
        padForSystemBars(screen)
        base.setContentView(screen)
        return true
    }

    /**
     * Keeps the screen's content clear of the status and navigation bars.
     *
     * The app targets SDK 36, and from Android 15 the platform enforces edge to edge: the window
     * reaches under both bars whatever the activity asks for, so a plain setContentView puts the
     * title behind the clock and the last row behind the navigation bar.
     *
     * The insets are taken as padding rather than by asking the window to stop being edge to edge:
     * the background still reaches the edges, the content does not, and it works the same on a build
     * where the window is not edge to edge, because the bars report a zero inset there.
     */
    private fun padForSystemBars(screen: View) {
        screen.setOnApplyWindowInsetsListener { view, insets ->
            val bars = systemBars(insets)
            view.setPadding(bars[0], bars[1], bars[2], bars[3])
            insets
        }
        screen.requestApplyInsets()
    }

    /** Left, top, right and bottom of the status and navigation bars. */
    @Suppress("DEPRECATION")
    private fun systemBars(insets: WindowInsets): IntArray {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val bars: Insets = insets.getInsets(WindowInsets.Type.systemBars())
            val result = IntArray(4)
            result[0] = bars.left
            result[1] = bars.top
            result[2] = bars.right
            result[3] = bars.bottom
            return result
        }
        val result = IntArray(4)
        result[0] = insets.systemWindowInsetLeft
        result[1] = insets.systemWindowInsetTop
        result[2] = insets.systemWindowInsetRight
        result[3] = insets.systemWindowInsetBottom
        return result
    }

    /** Refreshes the visible Tweaks page after settings were replaced on disk. */
    @JvmStatic
    fun refreshScreen() {
        currentScreen.get()?.refresh()
    }

    @JvmStatic
    fun handleBackPressed(activity: AdPersonalizationActivity): Boolean {
        if (!isOurs(activity.intent)) return false
        val screen = currentScreen.get()
        if (screen != null && screen.goBack()) return true
        activity.finish()
        return true
    }

    /** Opens the screen from the activity that has the Home tab. */
    @JvmStatic
    fun open(activity: Activity?) {
        if (activity == null) return
        val intent = Intent(activity, AdPersonalizationActivity::class.java)
        intent.action = ACTION
        intent.putExtra(EXTRA, true)
        activity.startActivity(intent)
    }

    private fun isOurs(intent: Intent?): Boolean {
        if (intent == null) return false
        val extras: Bundle? = intent.extras
        return ACTION == intent.action
            || (extras != null && extras.getBoolean(EXTRA, false))
    }
}

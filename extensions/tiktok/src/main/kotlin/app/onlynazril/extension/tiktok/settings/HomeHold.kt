package app.onlynazril.extension.tiktok.settings

import android.app.Activity
import android.app.Application
import android.content.Context
import android.content.res.Resources
import android.os.Bundle
import android.view.HapticFeedbackConstants
import android.view.View
import android.view.ViewGroup
import android.view.ViewTreeObserver

import java.util.Collections
import java.util.WeakHashMap
import java.util.concurrent.locks.ReentrantLock

import app.onlynazril.extension.tiktok.internal.Debug

/**
 * Opens Tweaks by holding the Home or Profile tab in TikTok's bottom bar.
 *
 * The system Home key never reaches an app, so the shortcut is on the app's own bottom bar. The
 * bar is found by resource id (bottom_tab_container, with bottom_tab_layout as the fallback), and
 * the first and last tab-sized clickable children are Home and Profile: the bar order is Home,
 * Friends, create, Inbox, Profile on every build checked. The id names are readable in 47.7.1
 * through 47.7.3, which is why this is a runtime lookup rather than a bytecode anchor. Each tab's
 * long-press handler checks the chosen target at press time, so changing the option needs no
 * restart.
 *
 * One listener per tab per resumed activity, installed from the layout pass so it lands on a bar
 * that has been measured.
 */
object HomeHold {
    private const val ID_CONTAINER = "bottom_tab_container"
    private const val ID_LAYOUT = "bottom_tab_layout"
    private const val MAX_DEPTH = 24

    private val WATCHED: MutableSet<Activity> =
        Collections.newSetFromMap(WeakHashMap<Activity, Boolean>())
    private val OURS: MutableMap<View, Boolean> =
        Collections.synchronizedMap(WeakHashMap<View, Boolean>())
    private val LOCK = ReentrantLock()

    @Volatile
    private var installed = false

    @Volatile
    private var toldInstalled = false

    @Volatile
    private var toldMissing = false

    /** Registers the lifecycle hook once, as early as the application context is available. */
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

    private fun resumed(activity: Activity?) {
        if (activity == null) return
        if (!WATCHED.add(activity)) {
            attach(activity)
            return
        }
        try {
            activity.getWindow().getDecorView().getViewTreeObserver()
                .addOnGlobalLayoutListener(object : ViewTreeObserver.OnGlobalLayoutListener {
                    override fun onGlobalLayout() {
                        attach(activity)
                    }
                })
        } catch (t: Throwable) {
            Debug.print("home hold: cannot watch layout (" + t + ")" + Debug.by(4))
        }
        attach(activity)
    }

    private fun attach(activity: Activity) {
        try {
            val bar = bar(activity)
            val tabs = if (bar != null) tabs(bar) else fallbackTabs(activity)
            var home = if (tabs.isNotEmpty()) tabs.get(0) else null
            // Last resort: a bar drawn as one opaque view has no tab to name. Holding anywhere on
            // the bar is still better than a switch that does nothing, and the log says which
            // shape was found.
            if (home == null && bar != null) home = bar
            if (home == null) {
                if (!toldMissing) {
                    toldMissing = true
                    Debug.print("home hold: no tab-sized view at the bottom" + Debug.by(4))
                }
                return
            }
            attachTab(activity, home, HoldTweaksSettings.HOME)
            if (tabs.size > 1) {
                attachTab(activity, tabs.get(tabs.size - 1), HoldTweaksSettings.PROFILE)
            }
        } catch (t: Throwable) {
            Debug.print("home hold: " + t + Debug.by(4))
        }
    }

    private fun attachTab(activity: Activity, tab: View, target: Int) {
        if (OURS.containsKey(tab) || tab.isLongClickable) return
        tab.isLongClickable = true
        tab.setOnLongClickListener(object : View.OnLongClickListener {
            override fun onLongClick(view: View?): Boolean {
                if (HoldTweaksSettings.target(activity) != target) return false
                if (view != null) view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                TikTokActivityHook.open(activity)
                return true
            }
        })
        OURS.put(tab, true)
        if (!toldInstalled) {
            toldInstalled = true
            Debug.print(
                "home hold: long press on " + tab.javaClass.name
                    + " (" + tab.width + " wide)" + Debug.by(4),
            )
        }
    }

    /** The bottom bar, resolved by id and accepted only when it sits in the lower half. */
    private fun bar(activity: Activity): View? {
        val resources: Resources = activity.resources
        val pkg = activity.packageName
        var id = resources.getIdentifier(ID_CONTAINER, "id", pkg)
        if (id == 0) id = resources.getIdentifier(ID_LAYOUT, "id", pkg)
        if (id == 0) return null

        val view = activity.findViewById<View>(id) ?: return null
        val at = IntArray(2)
        view.getLocationOnScreen(at)
        val height = resources.displayMetrics.heightPixels
        return if (at[1] > height / 2) view else null
    }

    /**
     * The tabs found without the bar id: tab-sized clickable views in the bottom fifth of the
     * screen. Kept as a fallback because a build may strip the resource names the id lookup needs.
     */
    private fun fallbackTabs(activity: Activity): List<View> {
        val decor = activity.getWindow().decorView
        val height = decor.height
        val width = decor.width
        if (height <= 0 || width <= 0) return Collections.emptyList<View>()

        val clickable = ArrayList<View>()
        collect(decor, clickable, 0)
        val tabs = ArrayList<View>()
        var index = 0
        while (index < clickable.size) {
            val view = clickable[index]
            val w = view.width
            if (w >= width / 8 && w <= (width * 2) / 5) {
                val at = IntArray(2)
                view.getLocationOnScreen(at)
                if (at[1] >= (height * 4) / 5) tabs.add(view)
            }
            index++
        }
        return tabs
    }

    /**
     * The tab-sized clickable views under the bar.
     *
     * The container is a bottom-gravity placeholder that TikTok fills at runtime, and some builds
     * put one clickable wrapper around the whole bar. Taking the first clickable view outright
     * would then put the long press on the bar itself, so a tab has to be roughly a fifth of the
     * bar's width. The icon inside a tab is narrower than that and is only a fallback.
     */
    private fun tabs(bar: View): List<View> {
        val width = bar.width
        val clickable = ArrayList<View>()
        collect(bar, clickable, 0)
        val tabs = ArrayList<View>()
        var fallback: View? = null
        var index = 0
        while (index < clickable.size) {
            val view = clickable[index]
            val w = view.width
            if (w > 0) {
                if (width > 0 && w >= width / 8 && w <= (width * 2) / 5) {
                    tabs.add(view)
                } else if (fallback == null && width > 0 && w < (width * 3) / 5) {
                    fallback = view
                }
            }
            index++
        }
        if (tabs.isEmpty() && fallback != null) tabs.add(fallback)
        return tabs
    }

    private fun collect(view: View, out: MutableList<View>, depth: Int) {
        if (view !is ViewGroup || depth > MAX_DEPTH) return
        var i = 0
        while (i < view.childCount) {
            val child = view.getChildAt(i)
            if (child.visibility == View.VISIBLE) {
                if (child.isClickable && child.width > 0 && child.height > 0) out.add(child)
                collect(child, out, depth + 1)
            }
            i++
        }
    }

    private class Lifecycle : Application.ActivityLifecycleCallbacks {
        override fun onActivityCreated(activity: Activity, state: Bundle?) {}

        override fun onActivityStarted(activity: Activity) {}

        override fun onActivityResumed(activity: Activity) {
            resumed(activity)
        }

        override fun onActivityPaused(activity: Activity) {}

        override fun onActivityStopped(activity: Activity) {}

        override fun onActivitySaveInstanceState(activity: Activity, state: Bundle) {}

        override fun onActivityDestroyed(activity: Activity) {
            WATCHED.remove(activity)
        }
    }
}

package app.onlynazril.extension.tiktok.settings

import android.app.Activity
import android.app.Application
import android.content.Context
import android.content.res.Resources
import android.os.Bundle
import android.view.HapticFeedbackConstants
import android.view.View
import android.view.ViewGroup

import java.util.Collections
import java.util.WeakHashMap
import java.util.concurrent.locks.ReentrantLock

import kotlin.math.abs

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
 *
 * Builds that strip the bar ids (48.3.3 does) fall back to shape, not to a single view: a row of
 * at least four tab-sized clickables on one line in the bottom fifth, spanning most of the screen
 * width. A lone tab-sized view down there is not the bar: the comment sheet's replies button is
 * one, and attaching to it opened Tweaks on a replies hold. The press handler re-resolves the
 * tabs and fires only when the held view is still the resolved Home or Profile, so a view the
 * sheet later covers, hides or recycles cannot trigger the shortcut either.
 */
object HomeHold {
    private const val ID_CONTAINER = "bottom_tab_container"
    private const val ID_LAYOUT = "bottom_tab_layout"
    private const val MAX_DEPTH = 24

    // A fallback row is the bottom bar only with a bar's worth of tabs on one line: at least four
    // tab-sized clickables (the bar carries five) spanning at least three quarters of the width.
    private const val MIN_ROW_TABS = 4
    private const val ROW_TOP_TOLERANCE_DP = 12f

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
                .addOnGlobalLayoutListener { attach(activity) }
        } catch (t: Throwable) {
            Debug.print("home hold: cannot watch layout (" + t + ")" + Debug.by(4))
        }
        attach(activity)
    }

    private fun attach(activity: Activity) {
        try {
            val resolved = resolve(activity)
            val tabs = resolved.second
            var home = if (tabs.isNotEmpty()) tabs.get(0) else null
            // Last resort: a bar drawn as one opaque view has no tab to name. Holding anywhere on
            // the bar is still better than a switch that does nothing, and the log says which
            // shape was found.
            if (home == null) home = resolved.first
            if (home == null) {
                if (!toldMissing) {
                    toldMissing = true
                    Debug.print("home hold: no bottom tab row found" + Debug.by(4))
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

    /**
     * The bar and its tabs as they stand right now: the id-found bar with its tab-sized children,
     * or, when no bar id resolves, the fallback row. The first element is the bar itself, present
     * only on the id path. Used at attach time and again at press time.
     */
    private fun resolve(activity: Activity): Pair<View?, List<View>> {
        val bar = bar(activity)
        return if (bar != null) Pair(bar, tabs(bar)) else Pair(null, tabRow(activity))
    }

    /** Whether [view] is still the tab [target] names, re-resolved at press time. */
    private fun isCurrentTab(activity: Activity, view: View, target: Int): Boolean {
        val resolved = resolve(activity)
        val tabs = resolved.second
        val expected = if (target == HoldTweaksSettings.PROFILE) {
            if (tabs.isNotEmpty()) tabs.get(tabs.size - 1) else null
        } else if (tabs.isNotEmpty()) {
            tabs.get(0)
        } else {
            resolved.first
        }
        return expected != null && expected === view
    }

    private fun attachTab(activity: Activity, tab: View, target: Int) {
        if (OURS.containsKey(tab) || tab.isLongClickable) return
        tab.isLongClickable = true
        tab.setOnLongClickListener { view ->
            if (HoldTweaksSettings.target(activity) != target) return@setOnLongClickListener false
            if (!isCurrentTab(activity, view, target)) return@setOnLongClickListener false
            view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
            TikTokActivityHook.open(activity)
            true
        }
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
     * The bottom bar found without its id: a row of tab-sized clickables on one line in the bottom
     * fifth of the screen, spanning at least three quarters of the width. Kept as a fallback
     * because a build may strip the resource names the id lookup needs (48.3.3 does). A single
     * tab-sized view never qualifies: the comment sheet's replies button sits in the bottom fifth
     * at tab width, and handing the press to it opened Tweaks on a replies hold. The lowest
     * qualifying row wins, and a view nested inside another candidate never counts twice.
     */
    private fun tabRow(activity: Activity): List<View> {
        val decor = activity.getWindow().decorView
        val height = decor.height
        val width = decor.width
        if (height <= 0 || width <= 0) return emptyList<View>()

        val clickable = ArrayList<View>()
        collect(decor, clickable, 0)
        val candidates = ArrayList<View>()
        var index = 0
        while (index < clickable.size) {
            val view = clickable[index]
            val w = view.width
            if (w >= width / 8 && w <= (width * 2) / 5) {
                val at = IntArray(2)
                view.getLocationOnScreen(at)
                if (at[1] >= (height * 4) / 5) candidates.add(view)
            }
            index++
        }
        val roots = outermost(candidates)
        val tolerance = (ROW_TOP_TOLERANCE_DP * activity.resources.displayMetrics.density).toInt()
        var best: List<View> = emptyList<View>()
        var bestTop = -1
        index = 0
        while (index < roots.size) {
            val seed = roots[index]
            val seedAt = IntArray(2)
            seed.getLocationOnScreen(seedAt)
            val row = ArrayList<View>()
            var other = 0
            while (other < roots.size) {
                val view = roots[other]
                val at = IntArray(2)
                view.getLocationOnScreen(at)
                if (abs(at[1] - seedAt[1]) <= tolerance) row.add(view)
                other++
            }
            if (row.size >= MIN_ROW_TABS && isBarRow(row, width) && seedAt[1] > bestTop) {
                best = row
                bestTop = seedAt[1]
            }
            index++
        }
        return sortedByLeft(best)
    }

    /** Whether [row] reads as a tab bar: disjoint tabs spanning at least three quarters of [width]. */
    private fun isBarRow(row: List<View>, width: Int): Boolean {
        val sorted = sortedByLeft(row)
        var left = Int.MAX_VALUE
        var right = 0
        var previousRight = 0
        var index = 0
        while (index < sorted.size) {
            val view = sorted[index]
            val at = IntArray(2)
            view.getLocationOnScreen(at)
            if (index > 0 && at[0] < previousRight / 2) return false
            if (at[0] < left) left = at[0]
            if (at[0] + view.width > right) right = at[0] + view.width
            previousRight = at[0] + view.width
            index++
        }
        return right - left >= (width * 3) / 4
    }

    /**
     * The tab-sized clickable views under the bar, left to right.
     *
     * The container is a bottom-gravity placeholder that TikTok fills at runtime, and some builds
     * put one clickable wrapper around the whole bar. Taking the first clickable view outright
     * would then put the long press on the bar itself, so a tab has to be roughly a fifth of the
     * bar's width. The icon inside a tab is narrower than that and never qualifies on its own: a
     * lone narrow clickable is as likely to be something else the bar happens to contain.
     */
    private fun tabs(bar: View): List<View> {
        val width = bar.width
        if (width <= 0) return emptyList<View>()

        val clickable = ArrayList<View>()
        collect(bar, clickable, 0)
        val sized = ArrayList<View>()
        var index = 0
        while (index < clickable.size) {
            val view = clickable[index]
            val w = view.width
            if (w >= width / 8 && w <= (width * 2) / 5) sized.add(view)
            index++
        }
        return sortedByLeft(outermost(sized))
    }

    /** The candidates that are not nested inside another candidate, in input order. */
    private fun outermost(candidates: List<View>): List<View> {
        val roots = ArrayList<View>()
        var index = 0
        while (index < candidates.size) {
            val view = candidates[index]
            var nested = false
            var other = 0
            while (other < candidates.size && !nested) {
                if (other != index && isDescendantOf(view, candidates[other])) nested = true
                other++
            }
            if (!nested) roots.add(view)
            index++
        }
        return roots
    }

    private fun isDescendantOf(view: View, ancestor: View): Boolean {
        var current = view.parent
        while (current is View) {
            if (current === ancestor) return true
            current = current.parent
        }
        return false
    }

    /** [views] sorted by screen left edge. */
    private fun sortedByLeft(views: List<View>): List<View> {
        if (views.size < 2) return views
        val lefts = HashMap<View, Int>()
        for (view in views) {
            val at = IntArray(2)
            view.getLocationOnScreen(at)
            lefts.put(view, at[0])
        }
        val sorted = ArrayList<View>(views)
        sorted.sortWith { a, b -> (lefts[a] ?: 0).compareTo(lefts[b] ?: 0) }
        return sorted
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

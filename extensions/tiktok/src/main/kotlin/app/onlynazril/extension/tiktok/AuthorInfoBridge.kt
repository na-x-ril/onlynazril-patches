package app.onlynazril.extension.tiktok

import android.content.Context
import android.content.res.Resources
import android.text.Editable
import android.text.TextWatcher
import android.util.Log
import android.view.View
import android.widget.TextView

import java.lang.ref.WeakReference
import java.util.Collections
import java.util.WeakHashMap

import app.onlynazril.extension.tiktok.internal.Debug
import app.onlynazril.extension.tiktok.internal.Reflect
import app.onlynazril.extension.tiktok.internal.RestartPrompt
import app.onlynazril.extension.tiktok.settings.HandleSettings

/**
 * The feed header's post-time view.
 */
object AuthorInfoBridge {
    private const val TAG = "tiktokHandle"
    private val TIME_VIEW_IDS: Array<String> = arrayOf(
        "tv_post_time", "tv_create_time", "time", "tvTime", "tv_time", "tv_date",
    )
    private val TIME_VIEWS: MutableMap<Any, WeakReference<View>> =
        Collections.synchronizedMap(WeakHashMap<Any, WeakReference<View>>())

    private const val WATCHED_TAG = 0x7f0f9997
    private const val ROOT_TAG = 0x7f0f9996
    private var timeViewId = 0
    private var idResolved = false
    private var reported = 0
    private var reportedHides = 0
    private var reportedNoViews = 0
    private var reportedViewMisses = 0
    private var reportedGates = 0
    private var reportedRestores = 0
    private const val MAX_REPORTS = 120
    private const val MAX_HIDES = 40
    private const val MAX_NO_VIEW = 40
    private const val MAX_VIEW_MISS = 40
    private const val MAX_GATES = 20
    private const val MAX_RESTORES = 20
    private const val MAX_RESTORE_FRAMES = 8

    @JvmStatic
    fun onHeaderView(assem: Any?, root: View?) {
        try {
            if (assem == null || root == null) return
            RestartPrompt.maybeShow(root)
            val id = timeViewId(root.context)
            if (id == 0) {
                reportViewMiss(assem, "no post-time id resolved")
                return
            }
            val time: View? = root.findViewById<View>(id)
            if (time == null) {
                reportViewMiss(assem, "the id is not in this component's view")
                return
            }
            time.setTag(ROOT_TAG, root)
            if (time.getTag(WATCHED_TAG) == null) {
                time.setTag(WATCHED_TAG, true)
                if (time is TextView) {
                    time.addTextChangedListener(Reassert(time))
                }
            }
            TIME_VIEWS.put(assem, WeakReference(time))
        } catch (t: Throwable) {
            if (Debug.verbose()) Log.w(TAG, "post-time view lookup failed", t)
        }
    }

    @JvmStatic
    fun onHeaderItem(assem: Any?, aweme: Any?) {
        try {
            if (assem == null || aweme == null) return
            val ref = TIME_VIEWS.get(assem)
            val time = if (ref == null) null else ref.get()
            if (time == null) {
                reportNoView(assem)
                return
            }
            if (!HandleSettings.surfaceEnabled(Surfaces.FEED)) return
            val author = Reflect.property(aweme, "getAuthor", "author")
            val handle = RegionSource.handleOf(author)
            val nickname = if (handle == null) rawNickname(author) else null
            val root = time.getTag(ROOT_TAG) as? View ?: time
            HandleCopy.watch(root, nickname, handle)
            apply(time, aweme, author, handle)
        } catch (t: Throwable) {
            if (Debug.verbose()) Log.w(TAG, "post-time write failed", t)
        }
    }

    private fun apply(view: View, aweme: Any, author: Any?, handle: String?) {
        try {
            if (view !is TextView) {
                reportGate("the time view is not a TextView")
                return
            }
            val timeView = view
            if (!HandleSettings.surfaceEnabled(Surfaces.FEED)) {
                reportGate("the feed surface switch is off")
                return
            }
            val showTime = HandleSettings.timeOn(Surfaces.FEED)
            val showRegion = HandleSettings.regionOn(Surfaces.FEED)
            if (!showTime && !showRegion) {
                hide(timeView)
                reportHide(false, false)
                return
            }
            val current = currentText(timeView)
            val context = timeView.context
            var createTime = 0L
            val base = if (showTime) {
                createTime = createTimeOf(aweme)
                StampText.timeText(
                    timeView,
                    current,
                    createTime,
                    true,
                    HandleSettings.isCompactEnabled(context),
                    HandleSettings.datePattern(context),
                    HandleSettings.isClockEnabled(context),
                )
            } else {
                ""
            }
            var region = if (showRegion) RegionSource.forAuthor(aweme, author, handle) else null
            if (region != null && HandleSettings.isRegionName(context)) {
                region = CountryName.of(context, region)
            }
            if (base.length == 0 && region == null) {
                hide(timeView)
                reportHide(showTime, showRegion)
                return
            }
            val target = StampText.headerTime(base, region)
            report(aweme, region, createTime, showTime, showRegion, current, target)
            if (target.equals(current) && timeView.visibility == View.VISIBLE) return
            timeView.setTag(StampText.TARGET_TAG, target)
            timeView.setTag(StampText.BASE_TAG, base)
            timeView.setText(target)
            timeView.visibility = View.VISIBLE
        } catch (t: Throwable) {
            if (Debug.verbose()) Log.w(TAG, "post-time / region write failed", t)
        }
    }

    private fun hide(timeView: TextView) {
        timeView.setTag(StampText.TARGET_TAG, null)
        timeView.setTag(StampText.BASE_TAG, null)
        if (currentText(timeView).length != 0) timeView.setText("")
        if (timeView.visibility != View.GONE) timeView.visibility = View.GONE
    }

    private fun report(
        aweme: Any,
        region: String?,
        createTime: Long,
        showTime: Boolean,
        showRegion: Boolean,
        before: String,
        after: String,
    ) {
        if (reported >= MAX_REPORTS || !Debug.verbose()) return
        reported++
        val author = Reflect.property(aweme, "getAuthor", "author")
        Debug.print(
            "header item: author=" + Reflect.string(author, "getUniqueId", "uniqueId")
                + " authorRegion=" + Reflect.string(author, "getRegion", "region")
                + " itemRegion=" + Reflect.string(aweme, "getRegion", "region")
                + " used=" + (region ?: "none")
                + " createTime=" + createTime
                + " (time=" + onOff(showTime) + " region=" + onOff(showRegion) + ")"
                + " before='" + before + "' -> '" + after + "'" + Debug.by(4),
        )
    }

    private fun onOff(value: Boolean): String = if (value) "on" else "off"

    private fun reportHide(showTime: Boolean, showRegion: Boolean) {
        if (reportedHides >= MAX_HIDES) return
        reportedHides++
        Debug.print(
            "header hide: time off, nothing to keep (time=" + onOff(showTime)
                + " region=" + onOff(showRegion) + ")" + Debug.by(4),
        )
    }

    private fun reportNoView(assem: Any?) {
        if (reportedNoViews >= MAX_NO_VIEW) return
        reportedNoViews++
        Debug.print("header write skipped: no time view captured for " + nameOf(assem) + Debug.by(4))
    }

    private fun reportViewMiss(assem: Any?, why: String) {
        if (reportedViewMisses >= MAX_VIEW_MISS) return
        reportedViewMisses++
        Debug.print("header view not found: " + why + " on " + nameOf(assem) + Debug.by(4))
    }

    private fun reportGate(why: String) {
        if (reportedGates >= MAX_GATES) return
        reportedGates++
        Debug.print("header write skipped: " + why + Debug.by(4))
    }

    private fun nameOf(assem: Any?): String =
        if (assem == null) "a null component" else assem.javaClass.name

    private class Reassert(private val view: TextView) : TextWatcher {
        private var writing = false

        override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}

        override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}

        override fun afterTextChanged(editable: Editable?) {
            if (writing) return
            val tag = view.getTag(StampText.TARGET_TAG)
            if (tag !is String) return
            val current = if (editable == null) "" else editable.toString()
            if (tag.equals(current)) return
            writing = true
            try {
                reportRestore(current, tag)
                view.setText(tag)
                if (view.visibility != View.VISIBLE) view.visibility = View.VISIBLE
            } catch (t: Throwable) {
                if (Debug.verbose()) Log.w(TAG, "post-time re-assert failed", t)
            } finally {
                writing = false
            }
        }
    }

    private fun reportRestore(was: String, target: String) {
        if (reportedRestores >= MAX_RESTORES) return
        reportedRestores++
        Debug.print(
            "header text restored: '" + was + "' -> '" + target + "' via " + frames()
                + Debug.by(4),
        )
    }

    private fun frames(): String {
        val chain = StringBuilder()
        var taken = 0
        val stack = Throwable().stackTrace
        var index = 0
        while (index < stack.size) {
            val frame = stack[index]
            val name: String? = frame.className
            if (name != null
                && !startsWithText(name, "app.onlynazril.extension")
                && !startsWithText(name, "android.widget.")
                && !startsWithText(name, "android.view.")
                && !startsWithText(name, "android.text.")
                && !startsWithText(name, "java.lang.Thread")
            ) {
                if (taken++ > 0) chain.append(" <- ")
                chain.append(name).append('#').append(frame.methodName)
                if (taken >= MAX_RESTORE_FRAMES) break
            }
            index++
        }
        return chain.toString()
    }

    private fun rawNickname(user: Any?): String? {
        val value = Reflect.readField(user, "nickname")
        return if (value is String) value else null
    }

    private fun createTimeOf(aweme: Any): Long {
        val value = Reflect.property(aweme, "getCreateTime", "createTime")
        return if (value is Number) value.toLong() else 0L
    }

    private fun timeViewId(context: Context?): Int {
        if (idResolved || context == null) return timeViewId
        idResolved = true
        val resources: Resources = context.resources
        var index = 0
        while (index < TIME_VIEW_IDS.size) {
            val name = TIME_VIEW_IDS[index]
            val id = resources.getIdentifier(name, "id", context.packageName)
            if (id != 0) {
                timeViewId = id
                return timeViewId
            }
            index++
        }
        if (Debug.verbose()) Log.w(TAG, "no post-time view id resolved - post time and region stay off")
        return 0
    }

    private fun currentText(view: TextView): String {
        val text = view.text
        return if (text == null) "" else text.toString()
    }

    private fun startsWithText(value: String, prefix: String): Boolean {
        if (prefix.length > value.length) return false
        var index = 0
        while (index < prefix.length) {
            if (value[index] != prefix[index]) return false
            index++
        }
        return true
    }
}

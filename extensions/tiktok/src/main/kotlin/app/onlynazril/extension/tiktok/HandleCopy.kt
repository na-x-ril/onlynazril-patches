package app.onlynazril.extension.tiktok

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.PersistableBundle
import android.text.Editable
import android.text.TextUtils
import android.text.TextWatcher
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.view.ViewParent
import android.view.ViewTreeObserver
import android.view.animation.DecelerateInterpolator
import android.widget.TextView
import android.widget.Toast

import java.lang.Math as JavaMath
import java.lang.ref.WeakReference
import java.util.ArrayList
import java.util.concurrent.locks.ReentrantLock

import app.onlynazril.extension.tiktok.internal.Debug
import app.onlynazril.extension.tiktok.settings.HandleSettings

/**
 * Hold a name to copy its handle.
 */
object HandleCopy {
    private const val LISTENER_TAG = 0x7f0f9995
    private const val ALPHA_TAG = 0x7f0f9994
    private const val HANDLE_TAG = 0x7f0f9993
    private const val NORMALIZE_TAG = 0x7f0f9992
    private const val ROW_NAME_TAG = 0x7f0f9991
    private const val ROOT_TAG = 0x7f0f9996
    private const val CELL_NAME_TAG = 0x7f0f9990
    private const val RETRY_TAG = 0x7f0f998f
    private const val HELD_ALPHA = 0.55f
    private const val MAX_FRAMES = 12

    private val NAMES: MutableList<WeakReference<View>> = ArrayList()
    private val NAMES_LOCK = ReentrantLock()
    private var suppressCellGesture = false
    private var downX = 0f
    private var downY = 0f
    private val LOCATION = IntArray(2)
    private val LOCATION_LOCK = ReentrantLock()

    @JvmStatic
    fun blocksCellGesture(root: View?, event: MotionEvent?): Boolean {
        if (event == null) return false
        val action = event.actionMasked
        if (action == MotionEvent.ACTION_DOWN) {
            suppressCellGesture = false
            var name = taggedName(root)
            if (name == null || !name.isShown) name = visibleName()
            if (name != null && name.isShown) {
                val pad = JavaMath.round(24f * name.resources.displayMetrics.density)
                var onName = false
                LOCATION_LOCK.lock()
                try {
                    name.getLocationOnScreen(LOCATION)
                    onName = event.rawX >= LOCATION[0] - pad
                        && event.rawX < LOCATION[0] + name.width + pad
                        && event.rawY >= LOCATION[1] - pad
                        && event.rawY < LOCATION[1] + name.height + pad
                } finally {
                    LOCATION_LOCK.unlock()
                }
                if (onName) {
                    suppressCellGesture = true
                    downX = event.rawX
                    downY = event.rawY
                }
            }
        } else if (suppressCellGesture && action == MotionEvent.ACTION_MOVE) {
            val name = taggedName(root)
            val slop = if (name == null) {
                0f
            } else {
                ViewConfiguration.get(name.context).scaledTouchSlop.toFloat()
            }
            val dx = event.rawX - downX
            val dy = event.rawY - downY
            if (dx > slop || dx < -slop || dy > slop || dy < -slop) {
                suppressCellGesture = false
            }
        }
        val blocked = suppressCellGesture
        if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
            suppressCellGesture = false
        }
        return blocked
    }

    private fun taggedName(root: View?): View? {
        if (root == null) return null
        val cached = root.getTag(CELL_NAME_TAG)
        if (cached is WeakReference<*>) {
            val value = cached.get()
            if (value is View && value.getTag(LISTENER_TAG) != null && isInside(value, root)) {
                return value
            }
            root.setTag(CELL_NAME_TAG, null)
        }
        val found = findTagged(root)
        if (found != null) root.setTag(CELL_NAME_TAG, WeakReference(found))
        return found
    }

    private fun isInside(view: View, root: View): Boolean {
        var current: View = view
        var depth = 0
        while (depth < 64) {
            if (current === root) return true
            val parent = current.parent
            if (parent !is View) return false
            current = parent
            depth++
        }
        return false
    }

    private fun findTagged(view: View?): View? {
        if (view == null) return null
        if (view.getTag(LISTENER_TAG) != null) return view
        if (view !is ViewGroup) return null
        var index = 0
        while (index < view.childCount) {
            val found = findTagged(view.getChildAt(index))
            if (found != null) return found
            index++
        }
        return null
    }

    private fun remember(name: View) {
        NAMES_LOCK.lock()
        try {
            NAMES.add(WeakReference(name))
            if (NAMES.size > 12) NAMES.removeAt(0)
        } finally {
            NAMES_LOCK.unlock()
        }
    }

    private fun visibleName(): View? {
        NAMES_LOCK.lock()
        try {
            var index = NAMES.size - 1
            while (index >= 0) {
                val name = NAMES[index].get()
                if (name != null && name.isShown) return name
                index--
            }
        } finally {
            NAMES_LOCK.unlock()
        }
        return null
    }

    @JvmStatic
    fun watch(root: View?, expectedName: String?, handle: String?) {
        if (root == null || !enabled(root)) return
        if (!hasTarget(expectedName, handle)) return
        if (attach(root, expectedName, handle)) return
        retry(root, expectedName, handle)
    }

    @JvmStatic
    fun watchNear(anchor: View?, expectedName: String?, handle: String?) {
        if (anchor == null || !enabled(anchor)) return
        if (!hasTarget(expectedName, handle)) return
        val root = cachedRoot(anchor)
        if (attach(root, expectedName, handle)) return
        retry(root, expectedName, handle)
    }

    private fun hasTarget(expectedName: String?, handle: String?): Boolean =
        (handle != null && trimAscii(handle).length != 0)
            || (expectedName != null && trimAscii(expectedName).length != 0)

    private fun cachedRoot(anchor: View): View {
        val tag = anchor.getTag(ROOT_TAG)
        if (tag is View) return tag
        val root = itemRoot(anchor)
        anchor.setTag(ROOT_TAG, root)
        return root
    }

    private fun enabled(view: View): Boolean {
        val context = view.context
        return context != null && HandleSettings.isCopyOnHoldEnabled(context)
    }

    private fun retry(root: View, expectedName: String?, handle: String?) {
        val pending = root.getTag(RETRY_TAG)
        if (pending is RetryListener) {
            pending.update(expectedName, handle)
            return
        }
        val observer = root.viewTreeObserver
        if (!observer.isAlive) return
        val listener = RetryListener(root, expectedName, handle)
        root.setTag(RETRY_TAG, listener)
        observer.addOnPreDrawListener(listener)
    }

    private class RetryListener(
        private val root: View,
        initialName: String?,
        initialHandle: String?,
    ) : ViewTreeObserver.OnPreDrawListener {
        private var expectedName: String? = initialName
        private var handle: String? = initialHandle
        private var frames = 0

        fun update(expectedName: String?, handle: String?) {
            this.expectedName = expectedName
            this.handle = handle
            frames = 0
        }

        override fun onPreDraw(): Boolean {
            frames++
            if (HandleCopy.attach(root, expectedName, handle) || frames >= MAX_FRAMES) {
                if (root.getTag(RETRY_TAG) === this) root.setTag(RETRY_TAG, null)
                val observer = root.viewTreeObserver
                if (observer.isAlive) observer.removeOnPreDrawListener(this)
            }
            return true
        }
    }

    private fun itemRoot(view: View): View {
        var current = view
        var depth = 0
        while (depth < 16) {
            val parent = current.parent
            if (parent !is View) break
            if (isRecyclerView(parent)) break
            current = parent
            depth++
        }
        return current
    }

    private fun isRecyclerView(view: View): Boolean {
        var type: Class<*>? = view.javaClass
        while (type != null) {
            if (containsText(type.name, "RecyclerView")) return true
            type = type.superclass
        }
        return false
    }

    private fun attach(root: View, expectedName: String?, handle: String?): Boolean {
        if (!hasTarget(expectedName, handle)) return false
        var name = cachedName(root)
        if (name == null) {
            name = findName(root, expectedName, handle)
            if (name != null) root.setTag(ROW_NAME_TAG, WeakReference(name))
        }
        if (name == null) return false
        val targetName = name
        // maxLines == 1 still leaves line breaking on, so a dot in the handle can push the rest
        // onto a hidden second line. setSingleLine disables wrapping; END marks a clipped tail.
        targetName.setSingleLine(true)
        targetName.ellipsize = TextUtils.TruncateAt.END
        installNormalizer(targetName)
        val clean = if (handle == null) "" else stripAt(handle)
        if (clean.length == 0) {
            targetName.setTag(HANDLE_TAG, null)
        } else {
            targetName.setTag(HANDLE_TAG, clean)
        }
        if (targetName.getTag(LISTENER_TAG) != null) return true
        targetName.setTag(LISTENER_TAG, true)
        targetName.setOnTouchListener(Hold(targetName))
        remember(targetName)
        Debug.print(
            "handle copy: listener on " + targetName.javaClass.simpleName
                + " text='" + textOf(targetName) + "' handle='" + handle + "'",
        )
        return true
    }

    private fun installNormalizer(name: TextView) {
        if (name.getTag(NORMALIZE_TAG) != null) return
        name.setTag(NORMALIZE_TAG, true)
        val current = textOf(name)
        val fixed = collapseLeadingAt(current)
        if (!fixed.equals(current)) name.setText(fixed)
        name.addTextChangedListener(LeadingAtWatcher(name))
    }

    private fun collapseLeadingAt(text: String?): String {
        if (text == null) return ""
        val source: String = text
        var fixed: String = source
        while (startsWithText(fixed, "@@")) fixed = substringText(fixed, 1, fixed.length)
        return fixed
    }

    private class LeadingAtWatcher(private val view: TextView) : TextWatcher {
        private var writing = false

        override fun beforeTextChanged(text: CharSequence?, start: Int, count: Int, after: Int) {}

        override fun onTextChanged(text: CharSequence?, start: Int, before: Int, count: Int) {}

        override fun afterTextChanged(editable: Editable?) {
            if (writing) return
            val text = if (editable == null) "" else editable.toString()
            val fixed = HandleCopy.collapseLeadingAt(text)
            if (fixed.equals(text)) return
            writing = true
            try {
                view.setText(fixed)
            } finally {
                writing = false
            }
        }
    }

    private fun cachedName(root: View): TextView? {
        val tag = root.getTag(ROW_NAME_TAG)
        if (tag !is WeakReference<*>) return null
        val value = tag.get()
        if (value !is TextView) {
            root.setTag(ROW_NAME_TAG, null)
            return null
        }
        var current: View = value
        var depth = 0
        while (depth < 16) {
            if (current === root) return value
            val parent = current.parent
            if (parent !is View) break
            current = parent
            depth++
        }
        root.setTag(ROW_NAME_TAG, null)
        return null
    }

    private fun findName(view: View, expectedName: String?, handle: String?): TextView? {
        val clicked = findName(view, expectedName, handle, true)
        return clicked ?: findName(view, expectedName, handle, false)
    }

    private fun findName(
        view: View,
        expectedName: String?,
        handle: String?,
        clickableOnly: Boolean,
    ): TextView? {
        if (view is TextView && isName(textOf(view), expectedName, handle)
            && (!clickableOnly || view.isClickable)
        ) {
            return view
        }
        if (view !is ViewGroup) return null
        var index = 0
        while (index < view.childCount) {
            val found = findName(view.getChildAt(index), expectedName, handle, clickableOnly)
            if (found != null) return found
            index++
        }
        return null
    }

    private fun isName(text: String, expectedName: String?, handle: String?): Boolean {
        val trimmed = trimAscii(text)
        if (handle != null && trimAscii(handle).length != 0) {
            val stamp = stripAt(handle)
            var rest = trimmed
            while (startsWithText(rest, "@")) rest = substringText(rest, 1, rest.length)
            if (!startsWithText(rest, stamp)) return false
            if (rest.length == stamp.length) return true
            val next = rest[stamp.length]
            return Character.isWhitespace(next) || next == '\u00b7' || next == '\u2026'
                || next == '>' || next == '\u203a'
        }
        if (expectedName == null) return false
        val expected = trimAscii(expectedName)
        return trimmed.equals(expected) || startsWithText(trimmed, expected + " ")
    }

    private class Hold(private val view: View) : View.OnTouchListener {
        private val timeout: Int = ViewConfiguration.getLongPressTimeout()
        private val slop: Int = ViewConfiguration.get(view.context).scaledTouchSlop
        private var downX = 0f
        private var downY = 0f
        private var moved = false
        private var copied = false
        private var pending: Runnable? = null

        override fun onTouch(view: View, event: MotionEvent): Boolean {
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    copied = false
                    moved = false
                    downX = event.x
                    downY = event.y
                    intercept(view, true)
                    view.isPressed = true
                    val baseAlpha = view.alpha
                    view.setTag(ALPHA_TAG, baseAlpha)
                    fade(view, baseAlpha * HELD_ALPHA, 120)
                    val runnable = object : Runnable {
                        override fun run() {
                            if (copied) return
                            copied = true
                            HandleCopy.copy(view)
                        }
                    }
                    pending = runnable
                    view.postDelayed(runnable, timeout.toLong())
                    return true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = event.x - downX
                    val dy = event.y - downY
                    if (!copied && !moved && (dx > slop || dx < -slop || dy > slop || dy < -slop)) {
                        moved = true
                        cancel(view)
                        intercept(view, false)
                        view.isPressed = false
                        restoreAlpha(view)
                    }
                    return true
                }
                MotionEvent.ACTION_UP -> {
                    cancel(view)
                    intercept(view, false)
                    view.isPressed = false
                    restoreAlpha(view)
                    if (!copied && !moved) view.performClick()
                    copied = false
                    return true
                }
                MotionEvent.ACTION_CANCEL -> {
                    cancel(view)
                    intercept(view, false)
                    release(view)
                    copied = false
                    return true
                }
                else -> return true
            }
        }

        private fun cancel(view: View) {
            val runnable = pending
            if (runnable != null) {
                view.removeCallbacks(runnable)
                pending = null
            }
        }

        private fun intercept(view: View, disallow: Boolean) {
            val parent: ViewParent? = view.parent
            if (parent != null) parent.requestDisallowInterceptTouchEvent(disallow)
        }
    }

    private fun copy(view: View): Boolean {
        if (view !is TextView) return false
        val context = view.context
        if (context == null || !HandleSettings.isCopyOnHoldEnabled(context)) return false
        val stored = view.getTag(HANDLE_TAG)
        val handle = if (stored is String) stored else handleOf(textOf(view))
        if (handle == null || handle.length == 0) return false
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            ?: return false
        val clip = ClipData.newPlainText("handle", handle)
        val extras = PersistableBundle()
        extras.putInt("android.content.extra.untoast", 1)
        clip.description.extras = extras
        clipboard.setPrimaryClip(clip)
        Toast.makeText(context, "Copied " + handle, Toast.LENGTH_SHORT).show()
        release(view)
        return true
    }

    private fun release(view: View) {
        view.cancelLongPress()
        view.isPressed = false
        view.isSelected = false
        view.clearFocus()
        restoreAlpha(view)
        view.jumpDrawablesToCurrentState()
    }

    private fun fade(view: View, alpha: Float, duration: Int) {
        view.animate().cancel()
        view.animate()
            .alpha(alpha)
            .setDuration(duration.toLong())
            .setInterpolator(DecelerateInterpolator())
            .start()
    }

    private fun restoreAlpha(view: View) {
        val tag = view.getTag(ALPHA_TAG)
        val base = if (tag is Float) tag else 1f
        fade(view, base, 160)
    }

    private fun handleOf(text: String?): String? {
        val trimmed = stripAt(text)
        if (trimmed.length == 0) return null
        var end = trimmed.length
        var index = 0
        while (index < trimmed.length) {
            val c = trimmed[index]
            if (Character.isWhitespace(c) || c == '\u00b7' || c == '\u2026') {
                end = index
                break
            }
            index++
        }
        if (end > 3 && matchesAt(trimmed, "...", end - 3)) end -= 3
        return if (end <= 0) null else substringText(trimmed, 0, end)
    }

    private fun stripAt(value: String?): String {
        var trimmed = if (value == null) "" else trimAscii(value)
        if (startsWithText(trimmed, "@")) {
            trimmed = trimAscii(substringText(trimmed, 1, trimmed.length))
        }
        if (endsWithText(trimmed, "\u2026")) {
            trimmed = trimAscii(substringText(trimmed, 0, trimmed.length - 1))
        }
        return trimmed
    }

    private fun textOf(view: TextView): String {
        val text = view.text
        return if (text == null) "" else text.toString()
    }

    private fun trimAscii(value: String): String {
        var start = 0
        var end = value.length
        while (start < end && value[start] <= ' ') start++
        while (end > start && value[end - 1] <= ' ') end--
        if (start == 0 && end == value.length) return value
        return substringText(value, start, end)
    }

    private fun startsWithText(value: String, prefix: String): Boolean =
        matchesAt(value, prefix, 0)

    private fun endsWithText(value: String, suffix: String): Boolean =
        suffix.length <= value.length && matchesAt(value, suffix, value.length - suffix.length)

    private fun matchesAt(value: String, needle: String, offset: Int): Boolean {
        if (offset < 0 || needle.length > value.length - offset) return false
        var index = 0
        while (index < needle.length) {
            if (value[offset + index] != needle[index]) return false
            index++
        }
        return true
    }

    private fun containsText(value: String, needle: String): Boolean {
        if (needle.length == 0) return true
        if (needle.length > value.length) return false
        var start = 0
        while (start <= value.length - needle.length) {
            if (matchesAt(value, needle, start)) return true
            start++
        }
        return false
    }

    private fun substringText(value: String, start: Int, end: Int): String {
        if (start == 0 && end == value.length) return value
        if (start == end) return ""
        val out = StringBuilder(end - start)
        var index = start
        while (index < end) {
            out.append(value[index])
            index++
        }
        val text: String? = out.toString()
        return text ?: ""
    }
}

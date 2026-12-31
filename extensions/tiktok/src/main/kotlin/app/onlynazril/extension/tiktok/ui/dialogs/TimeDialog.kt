package app.onlynazril.extension.tiktok.ui.dialogs

import android.animation.ArgbEvaluator
import android.app.Activity
import android.app.Dialog
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.VelocityTracker
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.OverScroller

import app.onlynazril.extension.tiktok.internal.Activities
import app.onlynazril.extension.tiktok.ui.components.ActionView
import app.onlynazril.extension.tiktok.ui.support.dismissAction
import app.onlynazril.extension.tiktok.ui.support.horizontalLayout
import app.onlynazril.extension.tiktok.ui.support.linearParams
import app.onlynazril.extension.tiktok.ui.support.setPaddingDp
import app.onlynazril.extension.tiktok.ui.support.textView
import app.onlynazril.extension.tiktok.ui.theme.Fonts
import app.onlynazril.extension.tiktok.ui.theme.Tokens
import app.onlynazril.extension.tiktok.ui.theme.dp
import app.onlynazril.extension.tiktok.ui.theme.roundedShape

import kotlin.math.abs
import kotlin.math.floor

/**
 * One time-of-day field shown as three vertical wheels: HH, MM and SS.
 *
 * Built on the screen's own palette and font like [NumberDialog]. The wheels wrap at their
 * bounds, so 23 -> 00, 59 -> 00, and Save returns seconds inside the day.
 */
object TimeDialog {
    fun interface OnTimeListener {
        fun onTime(secondsOfDay: Int)
    }

    @JvmStatic
    fun show(
        context: Context?,
        title: String?,
        hintText: String?,
        secondsOfDay: Int,
        save: OnTimeListener,
    ) {
        val activity = Activities.of(context)
        if (activity == null || activity.isFinishing) return

        val picked = secondsOfDay.coerceIn(0, SECONDS_PER_DAY - 1)
        val dialog = DialogKit.create(activity)
        dialog.setContentView(panel(activity, dialog, title, hintText, picked, save))
        DialogKit.show(dialog, activity)
    }

    private fun panel(
        activity: Activity,
        dialog: Dialog,
        title: String?,
        hintText: String?,
        secondsOfDay: Int,
        save: OnTimeListener,
    ): View {
        val column = DialogKit.column(activity)
        column.addView(
            activity.textView(
                text = title,
                sizeSp = Tokens.PANEL_TITLE_SP,
                bold = true,
                gravity = Gravity.CENTER,
            ),
        )
        column.addView(
            activity.textView(
                text = hintText,
                sizeSp = Tokens.SUBTITLE_SP,
                color = Tokens.TEXT_SECONDARY,
                gravity = Gravity.CENTER,
            ),
            activity.linearParams(topDp = Tokens.SPACE_2, bottomDp = Tokens.SPACE_4),
        )

        val hour = TimeWheelView(
            activity,
            "Hours",
            23,
            secondsOfDay / SECONDS_PER_HOUR,
        )
        val minute = TimeWheelView(
            activity,
            "Minutes",
            59,
            (secondsOfDay % SECONDS_PER_HOUR) / SECONDS_PER_MINUTE,
        )
        val second = TimeWheelView(
            activity,
            "Seconds",
            59,
            secondsOfDay % SECONDS_PER_MINUTE,
        )

        val timeCenter = activity.horizontalLayout(Gravity.CENTER)
        timeCenter.addView(
            timeRow(activity, hour, minute, second),
            activity.linearParams(
                width = activity.dp(TIME_ROW_WIDTH_DP),
                height = activity.dp(WHEEL_HEIGHT_DP),
            ),
        )
        column.addView(
            timeCenter,
            activity.linearParams(topDp = Tokens.SPACE_4),
        )
        column.addView(
            labelsRow(activity),
            activity.linearParams(topDp = Tokens.SPACE_1),
        )

        val actions = activity.horizontalLayout()
        actions.setPaddingDp(0, Tokens.SPACE_8, 0, 0)

        val cancelButton = ActionView(
            activity,
            "Cancel",
            Color.TRANSPARENT,
            Tokens.TEXT_DANGER,
            dismissAction(dialog),
            true,
        ).apply { useDangerOutline() }
        actions.addView(cancelButton, activity.linearParams(width = 0, weight = 1f))

        val saveButton = ActionView(
            activity,
            "Save",
            Tokens.BG_WHITE,
            Tokens.TEXT_ON_LIGHT,
            {
                val picked = hour.value * SECONDS_PER_HOUR +
                    minute.value * SECONDS_PER_MINUTE +
                    second.value
                save.onTime(picked)
                dialog.dismiss()
            },
            true,
        ).apply { usePrimaryFill() }
        actions.addView(
            saveButton,
            activity.linearParams(width = 0, weight = 1f, leftDp = Tokens.SPACE_2),
        )

        column.addView(actions)
        return column
    }

    /** Wheels and colons over one highlight band for the selected middle row. */
    private fun timeRow(
        activity: Activity,
        hour: TimeWheelView,
        minute: TimeWheelView,
        second: TimeWheelView,
    ): View {
        val row = FrameLayout(activity)
        val highlight = View(activity)
        highlight.setBackground(
            roundedShape(
                Tokens.CHOICE_SELECTED,
                activity.dp(HIGHLIGHT_RADIUS_DP).toFloat(),
                activity.dp(1),
                Tokens.CHOICE_SELECTED_BORDER,
            ),
        )
        row.addView(
            highlight,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                activity.dp(ROW_HEIGHT_DP),
                Gravity.CENTER_VERTICAL,
            ),
        )

        val values = activity.horizontalLayout(Gravity.CENTER)
        values.addView(hour, wheelParams(activity))
        values.addView(colon(activity), colonParams(activity))
        values.addView(minute, wheelParams(activity))
        values.addView(colon(activity), colonParams(activity))
        values.addView(second, wheelParams(activity))
        row.addView(
            values,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
            ),
        )
        return row
    }

    private fun labelsRow(activity: Activity): View {
        val row = activity.horizontalLayout(Gravity.CENTER)
        row.addView(label(activity, "HH"), labelParams(activity))
        row.addView(View(activity), colonParams(activity))
        row.addView(label(activity, "MM"), labelParams(activity))
        row.addView(View(activity), colonParams(activity))
        row.addView(label(activity, "SS"), labelParams(activity))
        return row
    }

    private fun label(activity: Activity, text: String): View {
        return activity.textView(
            text = text,
            sizeSp = Tokens.SECTION_SP,
            color = Tokens.TEXT_SECONDARY,
            gravity = Gravity.CENTER,
        )
    }

    private fun colon(activity: Activity): View = TimeColonView(activity)

    private fun wheelParams(activity: Activity): LinearLayout.LayoutParams {
        return activity.linearParams(
            width = activity.dp(WHEEL_WIDTH_DP),
            height = ViewGroup.LayoutParams.MATCH_PARENT,
        )
    }

    private fun colonParams(activity: Activity): LinearLayout.LayoutParams {
        return activity.linearParams(
            width = activity.dp(COLON_WIDTH_DP),
            height = ViewGroup.LayoutParams.MATCH_PARENT,
        )
    }

    private fun labelParams(activity: Activity): LinearLayout.LayoutParams {
        return activity.linearParams(
            width = activity.dp(WHEEL_WIDTH_DP),
            height = ViewGroup.LayoutParams.WRAP_CONTENT,
        )
    }

    private const val SECONDS_PER_MINUTE = 60
    private const val SECONDS_PER_HOUR = 60 * SECONDS_PER_MINUTE
    private const val SECONDS_PER_DAY = 24 * SECONDS_PER_HOUR
    private const val WHEEL_WIDTH_DP = 60
    private const val COLON_WIDTH_DP = 20
    private const val TIME_ROW_WIDTH_DP = WHEEL_WIDTH_DP * 3 + COLON_WIDTH_DP * 2
    private const val ROW_HEIGHT_DP = 36
    private const val WHEEL_HEIGHT_DP = ROW_HEIGHT_DP * WHEEL_VISIBLE_ROWS
    private const val HIGHLIGHT_RADIUS_DP = 12
}

private const val WHEEL_VISIBLE_ROWS = 5

/**
 * A vertical wheel that draws [WHEEL_VISIBLE_ROWS] rows around the selection with the app's own
 * face. Drags, flings and taps all settle on a row boundary.
 */
private class TimeWheelView(
    context: Context,
    private val label: String,
    private val maxValue: Int,
    initial: Int,
) : View(context) {
    private val range = maxValue + 1
    private val paint = textPaint(context, Tokens.TEXT_PRIMARY)
    private val colorEvaluator = ArgbEvaluator()
    private val scroller = OverScroller(context)
    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop
    private val scaledMinFlingVelocity =
        ViewConfiguration.get(context).scaledMinimumFlingVelocity
    private var current = wrap(initial)
    private var dragOffset = 0f
    private var lastY = 0f
    private var downX = 0f
    private var downY = 0f
    private var maxDistanceSq = 0f
    private var velocityTracker: VelocityTracker? = null
    private var scrollMode = SCROLL_NONE
    private var lastScrollerY = 0

    var value: Int
        get() = current
        set(next) {
            current = wrap(next)
            contentDescription = "$label $current"
            invalidate()
        }

    init {
        isClickable = true
        isFocusable = true
        contentDescription = "$label $current"
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val centerX = width / 2f
        val centerY = height / 2f
        val rowHeight = rowHeight()
        if (rowHeight <= 0f) return
        val half = WHEEL_VISIBLE_ROWS / 2
        val maxDistance = (half + 1).toFloat()
        var delta = -(half + 1)
        while (delta <= half + 1) {
            val text = pad2(wrap(current + delta))
            val y = centerY + delta * rowHeight - dragOffset
            val distance = abs(y - centerY) / rowHeight
            val fraction = (distance / maxDistance).coerceIn(0f, 1f)
            val base = colorEvaluator.evaluate(
                fraction,
                Tokens.TEXT_PRIMARY,
                Tokens.TEXT_DISABLED,
            ) as Int
            val alpha = (MAX_ALPHA * (1f - FADE_FRACTION * fraction)).toInt()
            paint.color = (base and RGB_MASK) or (alpha shl ALPHA_SHIFT)
            drawCentered(canvas, text, centerX, y, paint)
            delta++
        }
    }

    override fun computeScroll() {
        when (scrollMode) {
            SCROLL_RELATIVE -> {
                if (!scroller.computeScrollOffset()) {
                    finishRelativeScroll()
                    return
                }
                val y = scroller.currY
                advanceBy((y - lastScrollerY).toFloat())
                lastScrollerY = y
                invalidate()
                if (scroller.isFinished) {
                    finishRelativeScroll()
                } else {
                    postInvalidateOnAnimation()
                }
            }
            SCROLL_ABSOLUTE -> {
                if (!scroller.computeScrollOffset()) {
                    dragOffset = 0f
                    scrollMode = SCROLL_NONE
                    invalidate()
                    return
                }
                dragOffset = scroller.currY.toFloat()
                invalidate()
                if (scroller.isFinished) {
                    dragOffset = 0f
                    scrollMode = SCROLL_NONE
                } else {
                    postInvalidateOnAnimation()
                }
            }
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val tracker = velocityTracker ?: VelocityTracker.obtain().also {
            velocityTracker = it
        }
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                cancelScroll()
                lastY = event.y
                downX = event.x
                downY = event.y
                maxDistanceSq = 0f
                tracker.clear()
                tracker.addMovement(event)
                parent?.requestDisallowInterceptTouchEvent(true)
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                tracker.addMovement(event)
                val dx = event.x - downX
                val dy = event.y - downY
                val distanceSq = dx * dx + dy * dy
                if (distanceSq > maxDistanceSq) maxDistanceSq = distanceSq
                val deltaY = lastY - event.y
                lastY = event.y
                advanceBy(deltaY)
                invalidate()
                return true
            }
            MotionEvent.ACTION_UP -> {
                tracker.addMovement(event)
                val isTap = maxDistanceSq <= touchSlop * touchSlop
                if (isTap) {
                    val rows = tapRows(event.y)
                    recycleVelocityTracker()
                    performClick()
                    animateRows(rows)
                } else {
                    tracker.computeCurrentVelocity(1000)
                    val velocityY = tracker.yVelocity
                    recycleVelocityTracker()
                    if (abs(velocityY) >= scaledMinFlingVelocity) {
                        startFling(velocityY)
                    } else {
                        snapToNearest()
                    }
                }
                parent?.requestDisallowInterceptTouchEvent(false)
                return true
            }
            MotionEvent.ACTION_CANCEL -> {
                recycleVelocityTracker()
                snapToNearest()
                parent?.requestDisallowInterceptTouchEvent(false)
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    override fun performClick(): Boolean {
        super.performClick()
        return true
    }

    override fun onDetachedFromWindow() {
        cancelScroll()
        recycleVelocityTracker()
        super.onDetachedFromWindow()
    }

    private fun tapRows(eventY: Float): Int {
        val rowHeight = rowHeight()
        if (rowHeight <= 0f) return 0
        val half = WHEEL_VISIBLE_ROWS / 2
        val row = floor(
            (eventY - height / 2f) / rowHeight + TAP_CENTER_OFFSET,
        ).toInt()
        return row.coerceIn(-half, half)
    }

    private fun animateRows(rows: Int) {
        if (rows == 0) return
        val rowHeight = rowHeight()
        if (rowHeight <= 0f) {
            value = current + rows
            return
        }
        value = current + rows
        dragOffset = -rows * rowHeight
        val start = dragOffset.toInt()
        dragOffset = start.toFloat()
        scroller.forceFinished(true)
        scrollMode = SCROLL_ABSOLUTE
        scroller.startScroll(0, start, 0, -start, TAP_MS_PER_ROW * abs(rows))
        postInvalidateOnAnimation()
    }

    private fun startFling(velocityY: Float) {
        scroller.forceFinished(true)
        scrollMode = SCROLL_RELATIVE
        lastScrollerY = 0
        scroller.fling(
            0,
            0,
            0,
            (-velocityY).toInt(),
            0,
            0,
            -FLING_LIMIT,
            FLING_LIMIT,
        )
        postInvalidateOnAnimation()
    }

    private fun finishRelativeScroll() {
        scrollMode = SCROLL_NONE
        snapToNearest()
    }

    private fun snapToNearest() {
        val rowHeight = rowHeight()
        if (rowHeight <= 0f) {
            dragOffset = 0f
            return
        }
        if (dragOffset >= rowHeight / 2f) {
            dragOffset -= rowHeight
            value = current + 1
        } else if (dragOffset <= -rowHeight / 2f) {
            dragOffset += rowHeight
            value = current - 1
        }
        animateOffsetToZero()
    }

    private fun animateOffsetToZero() {
        val start = dragOffset.toInt()
        if (start == 0) {
            dragOffset = 0f
            invalidate()
            return
        }
        dragOffset = start.toFloat()
        scroller.forceFinished(true)
        scrollMode = SCROLL_ABSOLUTE
        scroller.startScroll(0, start, 0, -start, SNAP_MS)
        postInvalidateOnAnimation()
    }

    private fun advanceBy(dy: Float) {
        dragOffset += dy
        val rowHeight = rowHeight()
        if (rowHeight <= 0f) return
        while (dragOffset >= rowHeight) {
            dragOffset -= rowHeight
            value = current + 1
        }
        while (dragOffset <= -rowHeight) {
            dragOffset += rowHeight
            value = current - 1
        }
    }

    private fun cancelScroll() {
        scroller.forceFinished(true)
        scrollMode = SCROLL_NONE
    }

    private fun recycleVelocityTracker() {
        velocityTracker?.recycle()
        velocityTracker = null
    }

    private fun rowHeight(): Float = height / WHEEL_VISIBLE_ROWS.toFloat()

    private fun wrap(value: Int): Int = ((value % range) + range) % range

    private fun pad2(value: Int): String = if (value < 10) "0$value" else value.toString()

    private companion object {
        const val SCROLL_NONE = 0
        const val SCROLL_RELATIVE = 1
        const val SCROLL_ABSOLUTE = 2
        const val SNAP_MS = 140
        const val TAP_MS_PER_ROW = 120
        const val TAP_CENTER_OFFSET = 0.5f
        const val FLING_LIMIT = 1_000_000
        const val MAX_ALPHA = 255f
        const val FADE_FRACTION = 0.55f
        const val RGB_MASK = 0x00FFFFFF
        const val ALPHA_SHIFT = 24
    }
}

/** The colon uses the same face, size and baseline centering as [TimeWheelView]'s selected row. */
private class TimeColonView(context: Context) : View(context) {
    private val paint = textPaint(context, Tokens.TEXT_SECONDARY)

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        drawCentered(canvas, ":", width / 2f, height / 2f, paint)
    }
}

private fun textPaint(context: Context, color: Int): Paint {
    val size = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_SP,
        Tokens.ROW_TITLE_SP,
        context.resources.displayMetrics,
    )
    return Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Fonts.face(false)
        textAlign = Paint.Align.CENTER
        textSize = size
        this.color = color
    }
}

private fun drawCentered(canvas: Canvas, text: String, cx: Float, cy: Float, paint: Paint) {
    val metrics = paint.fontMetrics
    val baseline = cy - (metrics.ascent + metrics.descent) / 2f
    canvas.drawText(text, cx, baseline, paint)
}

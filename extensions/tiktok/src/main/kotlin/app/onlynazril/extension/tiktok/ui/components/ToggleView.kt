@file:Suppress("PLATFORM_CLASS_MAPPED_TO_KOTLIN")

package app.onlynazril.extension.tiktok.ui.components

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.view.View
import android.view.animation.PathInterpolator
import app.onlynazril.extension.tiktok.ui.theme.Tokens

/**
 * A toggle drawn from scratch rather than styled platform chrome: one pill and one dot, no
 * elevation, no ripple of its own, nothing that changes shape between Android versions.
 *
 * Drawing it here is what keeps the screen monochrome - an {@code android.widget.Switch} brings
 * its own track, thumb and state colours that have to be fought with tint lists.
 */
class ToggleView(context: Context) : View(context) {
    interface OnCheckedChangeListener {
        fun onCheckedChanged(checked: Boolean)
    }


    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val track = RectF()

    private var checked = false
    private var position = 0f
    private var animator: ValueAnimator? = null
    private var listener: OnCheckedChangeListener? = null

    init {
        setClickable(true)
        setFocusable(true)
    }

    fun setOnCheckedChangeListener(value: OnCheckedChangeListener?) {
        listener = value
    }

    fun isChecked(): Boolean = checked

    /** Sets the state without notifying the listener (used for the initial read from prefs). */
    fun setChecked(value: Boolean) {
        if (checked == value) return
        checked = value
        cancelAnimation()
        position = if (value) 1f else 0f
        invalidate()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        setMeasuredDimension(
            resolveSize(Tokens.dp(context, TRACK_WIDTH_DP), widthMeasureSpec),
            resolveSize(Tokens.dp(context, TRACK_HEIGHT_DP), heightMeasureSpec),
        )
    }

    override fun performClick(): Boolean {
        super.performClick()
        if (!isEnabled) return false
        checked = !checked
        animateTo(if (checked) 1f else 0f)
        val current = listener
        if (current != null) current.onCheckedChanged(checked)
        return true
    }

    private fun animateTo(target: Float) {
        cancelAnimation()
        val created = ValueAnimator.ofFloat(position, target)
        animator = created
        created.setDuration(ANIMATION_MS)
        created.setInterpolator(PathInterpolator(0.2f, 0f, 0f, 1f))
        created.addUpdateListener(object : ValueAnimator.AnimatorUpdateListener {
            override fun onAnimationUpdate(animation: ValueAnimator) {
                val value = animation.animatedValue
                if (value is Float) position = value
                invalidate()
            }
        })
        created.start()
    }

    private fun cancelAnimation() {
        val current = animator
        if (current != null) {
            current.cancel()
            animator = null
        }
    }

    override fun onDetachedFromWindow() {
        cancelAnimation()
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        val width = width.toFloat()
        val height = height.toFloat()
        val radius = height / 2f
        track.set(0f, 0f, width, height)

        paint.setStyle(Paint.Style.FILL)
        if (!isEnabled) {
            paint.setColor(Tokens.TRACK_DISABLED)
        } else {
            paint.setColor(if (checked) Tokens.TRACK_ON else Tokens.TRACK_OFF)
        }
        canvas.drawRoundRect(track, radius, radius, paint)

        val thumbRadius = Tokens.dpFloat(context, THUMB_DP) / 2f
        val inset = (height - thumbRadius * 2f) / 2f
        val travel = width - height
        val centerX = inset + thumbRadius + travel * clamp(position)

        if (!isEnabled) {
            paint.setColor(Tokens.THUMB_DISABLED)
        } else {
            paint.setColor(if (checked) Tokens.THUMB_ON else Tokens.THUMB_OFF)
        }
        canvas.drawCircle(centerX, height / 2f, thumbRadius, paint)
    }

    private fun clamp(value: Float): Float {
        if (value < 0f) return 0f
        if (value > 1f) return 1f
        return value
    }
}

private const val TRACK_WIDTH_DP = 56f
private const val TRACK_HEIGHT_DP = 33f
private const val THUMB_DP = 25f
private const val ANIMATION_MS = 140L

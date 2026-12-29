@file:Suppress("PLATFORM_CLASS_MAPPED_TO_KOTLIN")

package app.onlynazril.extension.tiktok.ui.components

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Shader
import android.graphics.drawable.Drawable
import android.view.View
import android.view.animation.LinearInterpolator

/**
 * A one-shot shimmer across a row, used to point at the row a search result named.
 *
 * The drawable is set as the row's foreground, so it never touches the row's own background and
 * disappears completely when the sweep ends. One band crosses the row once, which is enough to
 * catch the eye without competing with the controls underneath.
 */
object Shimmer {
    private const val DURATION_MS = 900L
    /** Band width as a fraction of the row width. */
    private const val BAND = 0.45f
    /** Horizontal lean of the band over the row height, as a fraction of height. */
    private const val SLANT = 0.35f

    @JvmStatic
    fun play(view: View?) {
        if (view == null || view.width == 0) return
        try {
            val band = Band()
            view.setForeground(band)
            val animator = ValueAnimator.ofFloat(0f, 1f)
            animator.setDuration(DURATION_MS)
            animator.setInterpolator(LinearInterpolator())
            animator.addUpdateListener(object : ValueAnimator.AnimatorUpdateListener {
                override fun onAnimationUpdate(animation: ValueAnimator) {
                    val value = animation.animatedValue
                    if (value is Float) band.progress = value
                    view.invalidate()
                }
            })
            animator.addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    view.setForeground(null)
                }
            })
            animator.start()
        } catch (_: Throwable) {
            // A missing effect is not a reason to fail the screen that asked for it.
            view.setForeground(null)
        }
    }

    private class Band : Drawable() {
        var progress = 0f
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        override fun draw(canvas: Canvas) {
            val area = bounds
            val width = area.width()
            val height = area.height()
            if (width == 0 || height == 0) return
            val band = width * BAND
            val slant = height * SLANT
            val left = -band + progress * (width + band + slant)
            // Leaning the gradient's end points makes the highlighted band diagonal.
            paint.setShader(
                LinearGradient(
                    left,
                    height.toFloat(),
                    left + band,
                    height - band * SLANT,
                    intArrayOf(0x00FFFFFF, 0x33FFFFFF, 0x00FFFFFF),
                    floatArrayOf(0f, 0.5f, 1f),
                    Shader.TileMode.CLAMP,
                ),
            )
            canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), paint)
            paint.setShader(null)
        }

        override fun setAlpha(alpha: Int) {}

        override fun setColorFilter(colorFilter: ColorFilter?) {}

        override fun getOpacity(): Int {
            return PixelFormat.TRANSLUCENT
        }
    }
}

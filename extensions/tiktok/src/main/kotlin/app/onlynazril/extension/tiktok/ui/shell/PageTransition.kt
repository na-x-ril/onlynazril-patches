@file:Suppress("PLATFORM_CLASS_MAPPED_TO_KOTLIN")

package app.onlynazril.extension.tiktok.ui.shell

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.TimeInterpolator
import android.animation.ValueAnimator
import android.view.View
import android.view.ViewTreeObserver
import android.widget.FrameLayout

/** How far the outgoing page trails the incoming one. */
private const val PARALLAX_FACTOR = 0.25f

/** Standard ease-out cubic: smooth start, quick settle at the end. */
private val PAGE_EASE: TimeInterpolator = object : TimeInterpolator {
    override fun getInterpolation(t: Float): Float {
        val inverse = 1f - t
        return 1f - inverse * inverse * inverse
    }
}

/** Slides the old page out and the new one in with a 1/4 parallax. */
internal object PageTransition {
    fun slide(
        host: FrameLayout,
        outgoing: View,
        incoming: View,
        forward: Boolean,
        distance: Int,
        durationMs: Int,
        done: Runnable,
    ) {
        val trailing = distance * PARALLAX_FACTOR
        val incomingStart = if (forward) distance.toFloat() else -trailing
        val outgoingEnd = if (forward) -trailing else distance.toFloat()

        // Pin both pages at their start positions before the first layout pass.
        outgoing.translationX = 0f
        incoming.translationX = incomingStart
        if (forward) {
            // The new page enters above the old one, so it covers it as it slides in.
            host.addView(incoming, PageScaffold.params())
        } else {
            // On the way back the old page must stay above the root until it has slid out;
            // adding the root at index 0 keeps the outgoing page visible for the whole animation.
            host.addView(incoming, 0, PageScaffold.params())
        }

        // Start after the first layout so layout cost is not counted into the first frame.
        incoming.getViewTreeObserver().addOnPreDrawListener(
            object : ViewTreeObserver.OnPreDrawListener {
                override fun onPreDraw(): Boolean {
                    val observer = incoming.getViewTreeObserver()
                    if (observer.isAlive) observer.removeOnPreDrawListener(this)
                    startAnimator(outgoing, incoming, outgoingEnd, incomingStart, durationMs, done)
                    return true
                }
            },
        )
    }

    private fun startAnimator(
        outgoing: View,
        incoming: View,
        outgoingEnd: Float,
        incomingStart: Float,
        durationMs: Int,
        done: Runnable,
    ) {
        val animator = ValueAnimator.ofFloat(0f, 1f)
        animator.setDuration(durationMs.toLong())
        animator.setInterpolator(PAGE_EASE)
        animator.addUpdateListener(object : ValueAnimator.AnimatorUpdateListener {
            override fun onAnimationUpdate(animation: ValueAnimator) {
                val value = animation.animatedValue
                if (value !is Float) return
                outgoing.translationX = outgoingEnd * value
                incoming.translationX = incomingStart + (0f - incomingStart) * value
            }
        })
        animator.addListener(object : AnimatorListenerAdapter() {
            private var cancelled = false

            override fun onAnimationCancel(animation: Animator) {
                cancelled = true
            }

            override fun onAnimationEnd(animation: Animator) {
                outgoing.translationX = outgoingEnd
                incoming.translationX = 0f
                if (!cancelled) done.run()
            }
        })
        animator.start()
    }
}

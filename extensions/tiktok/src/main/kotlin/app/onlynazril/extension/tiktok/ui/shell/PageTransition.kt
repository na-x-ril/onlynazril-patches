@file:Suppress("PLATFORM_CLASS_MAPPED_TO_KOTLIN")

package app.onlynazril.extension.tiktok.ui.shell

import android.animation.TimeInterpolator
import android.view.View
import android.widget.FrameLayout

/** How far the outgoing page trails the incoming one. */
private const val PARALLAX_FACTOR = 0.25f

/** Page easing: easeOutQuint with a stronger settle at the end. */
private val PAGE_EASE: TimeInterpolator = object : TimeInterpolator {
    override fun getInterpolation(t: Float): Float {
        return if (t >= 1f) {
            1f
        } else {
            ((1 - Math.pow(2.0, -7.0 * t)) / (1 - Math.pow(2.0, -7.0))).toFloat()
        }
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
        val start = if (forward) distance.toFloat() else -trailing
        val endOld = if (forward) -trailing else distance.toFloat()

        incoming.translationX = start
        if (forward) {
            // The new page enters above the old one, so it covers it as it slides in.
            host.addView(incoming, PageScaffold.params())
        } else {
            // On the way back the old page must stay above the root until it has slid out;
            // adding the root at index 0 keeps the outgoing page visible for the whole animation.
            host.addView(incoming, 0, PageScaffold.params())
        }

        outgoing.animate()
            .translationX(endOld)
            .setDuration(durationMs.toLong())
            .setInterpolator(PAGE_EASE)
            .start()
        incoming.animate()
            .translationX(0f)
            .setDuration(durationMs.toLong())
            .setInterpolator(PAGE_EASE)
            .withEndAction(done)
            .start()
    }
}

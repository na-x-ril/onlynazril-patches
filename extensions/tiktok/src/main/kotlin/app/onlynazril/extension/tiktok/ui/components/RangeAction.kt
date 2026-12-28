@file:Suppress("PLATFORM_CLASS_MAPPED_TO_KOTLIN")

package app.onlynazril.extension.tiktok.ui.components

import android.content.Context

import java.lang.Long as JavaLong
import app.onlynazril.extension.tiktok.ui.dialogs.RangeDialog

/**
 * The control a Min/Max row carries: an {@link ActionView} that shows the range in force and opens
 * {@link RangeDialog} to change it.
 * <p>
 * A factory rather than a subclass, because the button is the screen's own - this only adds what the
 * label says and what a tap does. The value lives in the settings, and the label is what the dialog
 * last saved; a control keeping its own copy could disagree with what the filter reads.
 */
object RangeAction {
    interface OnRangeChangeListener {
        fun onRangeChanged(min: Long, max: Long)
    }

    @JvmStatic
    fun create(
        context: Context,
        title: String,
        min: Long,
        max: Long,
        save: OnRangeChangeListener,
    ): ActionView {
        val current = longArrayOf(min, max)
        val button = arrayOfNulls<ActionView>(1)
        val action = object : Runnable {
            override fun run() {
                RangeDialog.show(
                    context,
                    title,
                    current[0],
                    current[1],
                    object : RangeDialog.OnRangeChangeListener {
                        override fun onRangeChanged(newMin: Long, newMax: Long) {
                            current[0] = newMin
                            current[1] = newMax
                            val target = button[0]
                            if (target != null) target.setText(label(newMin, newMax))
                            save.onRangeChanged(newMin, newMax)
                        }
                    },
                )
            }
        }
        val view = ActionView(context, label(min, max), action)
        button[0] = view
        return view
    }

    /** "off" for the whole range, else the bounds, with an open maximum written as infinity. */
    private fun label(min: Long, max: Long): String {
        if (min == 0L && max == Long.MAX_VALUE) return "off"
        return min.toString() + " \u2013 " + (if (max == Long.MAX_VALUE) "\u221e" else JavaLong.toString(max))
    }
}

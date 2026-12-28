@file:Suppress("PLATFORM_CLASS_MAPPED_TO_KOTLIN")

package app.onlynazril.extension.tiktok.ui.components

import android.content.Context
import app.onlynazril.extension.tiktok.ui.dialogs.NumberDialog

/**
 * The control a one-number row carries: an {@link ActionView} that shows the value in force and
 * opens {@link NumberDialog} to change it.
 * <p>
 * A factory rather than a subclass, because the button is the screen's own. This only adds what
 * the label says and what a tap does. The value lives in the settings, and the label is what the
 * dialog last saved; a control keeping its own copy could disagree with what the feature reads.
 */
object NumberAction {
    interface OnValueChangeListener {
        fun onValueChanged(value: Long)
    }

    @JvmStatic
    fun create(
        context: Context,
        title: String,
        hint: String,
        unit: String,
        value: Long,
        save: OnValueChangeListener,
        minValue: Long = Long.MIN_VALUE,
        maxValue: Long = Long.MAX_VALUE,
    ): ActionView {
        val current = longArrayOf(value)
        val button = arrayOfNulls<ActionView>(1)
        val action = object : Runnable {
            override fun run() {
                NumberDialog.show(
                    context,
                    title,
                    hint,
                    unit,
                    current[0],
                    object : NumberDialog.OnValueChangeListener {
                        override fun onValueChanged(changed: Long) {
                            val bounded = Math.max(minValue, Math.min(maxValue, changed))
                            current[0] = bounded
                            val target = button[0]
                            if (target != null) target.setText(label(bounded, unit))
                            save.onValueChanged(bounded)
                        }
                    },
                )
            }
        }
        val view = ActionView(context, label(current[0], unit), action)
        button[0] = view
        return view
    }

    /** "off" for zero, otherwise the value with its unit. */
    private fun label(value: Long, unit: String): String {
        return if (value == 0L) "off" else value.toString() + unit
    }
}

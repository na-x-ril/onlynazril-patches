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
    fun interface OnValueChangeListener {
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
        val view = ActionView(context, label(current[0], unit)) {
            NumberDialog.show(context, title, hint, unit, current[0]) { changed ->
                val bounded = changed.coerceIn(minValue, maxValue)
                current[0] = bounded
                button[0]?.text = label(bounded, unit)
                save.onValueChanged(bounded)
            }
        }
        button[0] = view
        return view
    }

    /** "off" for zero, otherwise the value with its unit. */
    private fun label(value: Long, unit: String): String {
        return if (value == 0L) "off" else value.toString() + unit
    }
}

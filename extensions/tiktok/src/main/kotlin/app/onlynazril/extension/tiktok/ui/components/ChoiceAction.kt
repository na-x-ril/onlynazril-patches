@file:Suppress("PLATFORM_CLASS_MAPPED_TO_KOTLIN")

package app.onlynazril.extension.tiktok.ui.components

import android.content.Context
import app.onlynazril.extension.tiktok.ui.dialogs.ChoiceDialog

/**
 * The control a choice row carries: an {@link ActionView} that shows the current label and opens
 * {@link ChoiceDialog} to change it.
 * <p>
 * The value lives in the settings, and the label is what the dialog last saved; a control keeping
 * its own copy could disagree with what the feature reads.
 */
object ChoiceAction {
    interface OnChoiceChangeListener {
        fun onChoiceChanged(index: Int)
    }

    /**
     * The example lines, resolved when the dialog opens rather than when the page was built, so a
     * sample can follow a switch that changed after the row was drawn.
     */
    interface Details {
        fun get(): Array<String>?
    }

    @JvmStatic
    fun create(
        context: Context,
        title: String,
        hint: String,
        labels: Array<String>,
        selected: Int,
        save: OnChoiceChangeListener,
    ): ActionView {
        val noDetails: Details? = null
        return create(context, title, hint, labels, noDetails, selected, save)
    }

    @JvmStatic
    fun create(
        context: Context,
        title: String,
        hint: String,
        labels: Array<String>,
        details: Details?,
        selected: Int,
        save: OnChoiceChangeListener,
    ): ActionView {
        return build(context, title, hint, labels, details, null, selected, save)
    }

    /**
     * The same control with one example line per option, so a raw format pattern is not the only
     * thing the dialog shows. The examples are display-only and never stored.
     */
    @JvmStatic
    fun create(
        context: Context,
        title: String,
        hint: String,
        labels: Array<String>,
        details: Array<String>?,
        selected: Int,
        save: OnChoiceChangeListener,
    ): ActionView {
        return build(context, title, hint, labels, null, details, selected, save)
    }

    private fun build(
        context: Context,
        title: String,
        hint: String,
        labels: Array<String>,
        details: Details?,
        detailLines: Array<String>?,
        selected: Int,
        save: OnChoiceChangeListener,
    ): ActionView {
        val current = intArrayOf(selected)
        val button = arrayOfNulls<ActionView>(1)
        val action = object : Runnable {
            override fun run() {
                val shown = if (details != null) details.get() else detailLines
                ChoiceDialog.show(
                    context,
                    title,
                    hint,
                    labels,
                    shown,
                    current[0],
                    object : ChoiceDialog.OnChoiceListener {
                        override fun onChoice(index: Int) {
                            current[0] = index
                            val target = button[0]
                            if (target != null) target.setText(labels[index])
                            save.onChoiceChanged(index)
                        }
                    },
                )
            }
        }
        val view = ActionView(context, labels[current[0]], action)
        button[0] = view
        return view
    }
}

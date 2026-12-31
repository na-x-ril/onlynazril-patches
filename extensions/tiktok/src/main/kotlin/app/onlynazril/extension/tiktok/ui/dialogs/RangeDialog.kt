package app.onlynazril.extension.tiktok.ui.dialogs

import android.app.Activity
import android.app.Dialog
import android.content.Context
import android.graphics.Color
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.EditText

import app.onlynazril.extension.tiktok.internal.Activities
import app.onlynazril.extension.tiktok.ui.components.ActionView
import app.onlynazril.extension.tiktok.ui.components.TextField
import app.onlynazril.extension.tiktok.ui.support.dismissAction
import app.onlynazril.extension.tiktok.ui.support.horizontalLayout
import app.onlynazril.extension.tiktok.ui.support.linearParams
import app.onlynazril.extension.tiktok.ui.support.setPaddingDp
import app.onlynazril.extension.tiktok.ui.support.textView
import app.onlynazril.extension.tiktok.ui.theme.Tokens

/**
 * The dialog behind a Min/Max row: two numeric fields and Save/Cancel.
 * <p>
 * Built on the screen's own palette rather than a dialog theme, the same as the restart prompt - a
 * theme brings its own corner radius, panel colour and button chrome, and the app's theme decides
 * all three.
 * <p>
 * An empty field means "no bound on this side", so a maximum is only typed when one is wanted; the
 * whole range is spelled out as both fields empty. The values are normalised on Save - a minimum
 * above the maximum swaps them - and the dialog closes, so nothing half-typed is ever stored.
 */
object RangeDialog {
    fun interface OnRangeChangeListener {
        fun onRangeChanged(min: Long, max: Long)
    }

    private const val NO_MIN = 0L
    private const val NO_MAX = Long.MAX_VALUE

    @JvmStatic
    fun show(
        context: Context?,
        title: String?,
        min: Long,
        max: Long,
        save: OnRangeChangeListener,
    ) {
        val activity = Activities.of(context)
        if (activity == null || activity.isFinishing) return

        val dialog = DialogKit.create(activity)
        val minField = field(activity, "min", text(min, NO_MIN))
        val maxField = field(activity, "max", text(max, NO_MAX))
        dialog.setContentView(panel(activity, dialog, title, minField, maxField, save))
        DialogKit.show(dialog, activity)
    }

    private fun panel(
        activity: Activity,
        dialog: Dialog,
        title: String?,
        minField: EditText,
        maxField: EditText,
        save: OnRangeChangeListener,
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
                text = "Leave a field empty for no bound on that side.",
                sizeSp = Tokens.SUBTITLE_SP,
                color = Tokens.TEXT_SECONDARY,
                gravity = Gravity.CENTER,
            ),
            activity.linearParams(topDp = Tokens.SPACE_2, bottomDp = Tokens.SPACE_4),
        )

        val pair = activity.horizontalLayout(Gravity.CENTER)
        pair.setPaddingDp(0, Tokens.SPACE_8, 0, Tokens.SPACE_4)
        pair.addView(minField)
        pair.addView(dash(activity))
        pair.addView(maxField)
        column.addView(pair)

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
                var min = parse(minField, NO_MIN)
                var max = parse(maxField, NO_MAX)
                if (min > max) {
                    val swap = min
                    min = max
                    max = swap
                }
                save.onRangeChanged(min, max)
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

    private fun field(context: Context, hint: String, value: String): EditText {
        return TextField.create(context)
            .hint(hint)
            .text(value)
            .inputType(InputType.TYPE_CLASS_NUMBER)
            .imeOptions(EditorInfo.IME_ACTION_DONE)
            .widthDp(96)
            .build()
    }

    private fun dash(context: Context): View {
        return context.textView(
            text = "\u2013",
            sizeSp = Tokens.ACTION_SP,
            color = Tokens.TEXT_SECONDARY,
        ).apply {
            setPaddingDp(Tokens.SPACE_2, 0, Tokens.SPACE_2, 0)
        }
    }

    /** The field's value, or `fallback` for empty/invalid input; never below zero. */
    private fun parse(field: EditText, fallback: Long): Long {
        val text = field.text.toString().trim { it <= ' ' }
        if (text.isEmpty()) return fallback
        val value = text.toLongOrNull() ?: return fallback
        return value.coerceAtLeast(0L)
    }

    /** What a value looks like in its field: a bound at the extreme is shown as empty. */
    private fun text(value: Long, unset: Long): String {
        return if (value == unset) "" else value.toString()
    }
}

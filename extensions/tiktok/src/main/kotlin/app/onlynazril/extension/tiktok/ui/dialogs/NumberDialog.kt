package app.onlynazril.extension.tiktok.ui.dialogs

import android.app.Activity
import android.app.Dialog
import android.content.Context
import android.graphics.Color
import android.text.InputType
import android.view.Gravity
import android.view.View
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
 * The dialog behind a one-number row: a single numeric field and Save/Cancel.
 * <p>
 * Built on the screen's own palette rather than a dialog theme, the same as {@link RangeDialog},
 * so the panel color, corner radius and button chrome do not depend on the activity's theme.
 * An empty field means zero, which is how a threshold is turned off.
 */
object NumberDialog {
    fun interface OnValueChangeListener {
        fun onValueChanged(value: Long)
    }

    @JvmStatic
    fun show(
        context: Context?,
        title: String?,
        hintText: String?,
        fieldHint: String?,
        value: Long,
        save: OnValueChangeListener,
    ) {
        val activity = Activities.of(context)
        if (activity == null || activity.isFinishing) return

        val dialog = DialogKit.create(activity)
        val field = field(activity, fieldHint, value)
        dialog.setContentView(panel(activity, dialog, title, hintText, field, save))
        DialogKit.show(dialog, activity)
    }

    private fun panel(
        activity: Activity,
        dialog: Dialog,
        title: String?,
        hintText: String?,
        field: EditText,
        save: OnValueChangeListener,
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

        val fieldRow = activity.horizontalLayout(Gravity.CENTER)
        fieldRow.setPaddingDp(0, Tokens.SPACE_8, 0, Tokens.SPACE_4)
        fieldRow.addView(field)
        column.addView(fieldRow)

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
                save.onValueChanged(parse(field))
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

    private fun field(context: Context, fieldHint: String?, value: Long): EditText {
        return TextField.create(context)
            .hint(fieldHint ?: "")
            .text(if (value == 0L) "" else value.toString())
            .inputType(InputType.TYPE_CLASS_NUMBER)
            .widthDp(120)
            .build()
    }

    /** Empty is zero; invalid input is zero too, so nothing half-typed is ever stored. */
    private fun parse(field: EditText): Long {
        val text = field.text.toString().trim { it <= ' ' }
        if (text.isEmpty()) return 0L
        return text.toLongOrNull()?.coerceAtLeast(0L) ?: 0L
    }
}

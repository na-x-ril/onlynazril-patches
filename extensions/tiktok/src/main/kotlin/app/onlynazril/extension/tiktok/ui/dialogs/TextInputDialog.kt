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
 * One free-text field and Save/Cancel, on the screen's own palette like [NumberDialog].
 *
 * Used for the daily streak message text. The caller validates; this dialog only hands back what
 * was typed.
 */
object TextInputDialog {
    /** Return false to keep the dialog open (the caller's validation rejected the text). */
    fun interface OnTextListener {
        fun onText(text: String): Boolean
    }

    @JvmStatic
    fun show(
        context: Context?,
        title: String?,
        hintText: String?,
        fieldHint: String?,
        initial: String,
        save: OnTextListener,
    ) {
        val activity = Activities.of(context)
        if (activity == null || activity.isFinishing) return

        val dialog = DialogKit.create(activity)
        val field = field(activity, fieldHint, initial)
        dialog.setContentView(panel(activity, dialog, title, hintText, field, save))
        DialogKit.show(dialog, activity)
    }

    private fun panel(
        activity: Activity,
        dialog: Dialog,
        title: String?,
        hintText: String?,
        field: EditText,
        save: OnTextListener,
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
                if (save.onText(field.text.toString())) {
                    dialog.dismiss()
                }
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

    private fun field(
        context: Context,
        fieldHint: String?,
        initial: String,
    ): EditText {
        return TextField.create(context)
            .hint(fieldHint ?: "")
            .text(initial)
            .inputType(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE)
            .widthDp(160)
            .build()
    }
}

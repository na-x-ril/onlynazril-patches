package app.onlynazril.extension.tiktok.ui.dialogs

import android.app.Activity
import android.app.Dialog
import android.content.Context
import android.graphics.Color
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.TextView

import app.onlynazril.extension.tiktok.AppLocale
import app.onlynazril.extension.tiktok.StampText
import app.onlynazril.extension.tiktok.internal.Activities
import app.onlynazril.extension.tiktok.settings.PostDateFormat
import app.onlynazril.extension.tiktok.ui.components.ActionView
import app.onlynazril.extension.tiktok.ui.components.TextField
import app.onlynazril.extension.tiktok.ui.support.dismissAction
import app.onlynazril.extension.tiktok.ui.support.horizontalLayout
import app.onlynazril.extension.tiktok.ui.support.linearParams
import app.onlynazril.extension.tiktok.ui.support.onTextChanged
import app.onlynazril.extension.tiktok.ui.support.setPaddingDp
import app.onlynazril.extension.tiktok.ui.support.textView
import app.onlynazril.extension.tiktok.ui.support.verticalLayout
import app.onlynazril.extension.tiktok.ui.theme.Tokens

import java.util.Locale

/**
 * The dialog behind the Custom pattern row: one text field, a live sample, and Save.
 * <p>
 * A pattern is accepted only when it formats a real date: the text is parsed through the same
 * {@link PostDateFormat#isValidPattern} the writers trust, so nothing is stored that would make a
 * render fall back or throw. The sample under the field is the same {@link StampText#date} call the
 * feed and comments use, so what the dialog shows is what the app will write.
 * <p>
 * Built on the screen's own palette, like the range and choice dialogs, rather than on a dialog
 * theme whose corner radius and chrome belong to the app.
 */
object PatternDialog {
    fun interface OnPatternListener {
        fun onPatternChanged(pattern: String)
    }

    private const val SAMPLE_AGE_MILLIS = 400L * 24L * 60L * 60L * 1000L

    /**
     * Above this many characters the date starts pushing the name on the same row: the handle is
     * the part that gives way, so the dialog warns before the pattern is saved. The sample is the
     * date alone; a comment adds its clock on top of it.
     */
    private const val SAFE_SAMPLE_LENGTH = 18

    @JvmStatic
    fun show(
        context: Context?,
        title: String?,
        hintText: String?,
        current: String?,
        save: OnPatternListener,
    ) {
        val activity = Activities.of(context)
        if (activity == null || activity.isFinishing) return
        val locale = AppLocale.of(activity)

        val dialog = DialogKit.create(activity)
        val field = field(activity, current)
        val status = secondary(activity)
        status.isSingleLine = true
        status.ellipsize = TextUtils.TruncateAt.END
        status.gravity = Gravity.CENTER
        val warning = secondary(activity)
        warning.gravity = Gravity.CENTER
        warning.text = "Long dates can push the @handle into an ellipsis."
        warning.setTextColor(Tokens.TEXT_WARNING)
        warning.visibility = View.GONE

        val update = { refresh(field, status, warning, locale) }
        field.onTextChanged { update() }
        update()

        dialog.setContentView(
            panel(activity, dialog, title, hintText, field, status, warning, locale, save),
        )
        DialogKit.show(dialog, activity)
    }

    private fun panel(
        activity: Activity,
        dialog: Dialog,
        title: String?,
        hintText: String?,
        field: EditText,
        status: TextView,
        warning: TextView,
        locale: Locale,
        save: OnPatternListener,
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

        val hint = secondary(activity)
        hint.text = hintText
        hint.gravity = Gravity.CENTER
        column.addView(
            hint,
            activity.linearParams(topDp = Tokens.SPACE_2, bottomDp = Tokens.SPACE_4),
        )

        val fieldBlock = activity.verticalLayout()
        fieldBlock.setPaddingDp(0, Tokens.SPACE_8, 0, Tokens.SPACE_4)
        fieldBlock.addView(field)
        fieldBlock.addView(status, activity.linearParams(topDp = Tokens.SPACE_2))
        fieldBlock.addView(warning, activity.linearParams(topDp = Tokens.SPACE_2))
        column.addView(fieldBlock)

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
                val pattern = field.text.toString().trim { it <= ' ' }
                if (PostDateFormat.isValidPattern(pattern, locale)) {
                    save.onPatternChanged(pattern)
                    dialog.dismiss()
                } else {
                    // The status line is already in its error state; saving stays open on purpose.
                    refresh(field, status, warning, locale)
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

    /**
     * One line, always present: the sample when the pattern works, a sentence naming the problem
     * when it does not. Keeping both states in the same single-line view is what stops the panel
     * from growing or shrinking as the field is edited.
     */
    private fun refresh(field: EditText, status: TextView, warning: TextView, locale: Locale) {
        val pattern = field.text.toString().trim { it <= ' ' }
        if (pattern.isEmpty()) {
            warning.visibility = View.GONE
            message(status, "A pattern is required.", Tokens.TEXT_DANGER)
            return
        }
        if (!PostDateFormat.isValidPattern(pattern, locale)) {
            warning.visibility = View.GONE
            message(status, "Not a date pattern.", Tokens.TEXT_DANGER)
            return
        }
        val millis = System.currentTimeMillis() - SAMPLE_AGE_MILLIS
        val sample = StampText.date(millis, locale, pattern, false)
        warning.visibility = if (sample.length > SAFE_SAMPLE_LENGTH) View.VISIBLE else View.GONE
        message(status, "Sample: $sample", Tokens.TEXT_SECONDARY)
    }

    private fun message(status: TextView, text: String, color: Int) {
        status.setTextColor(color)
        status.text = text
    }

    private fun field(context: Context, value: String?): EditText {
        return TextField.create(context)
            .hint("d MMM yyyy")
            .text(value)
            .build()
    }

    private fun secondary(context: Context): TextView {
        return context.textView(
            sizeSp = Tokens.SUBTITLE_SP,
            color = Tokens.TEXT_SECONDARY,
        )
    }
}

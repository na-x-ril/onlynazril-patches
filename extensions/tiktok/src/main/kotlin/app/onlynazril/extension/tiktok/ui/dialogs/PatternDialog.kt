@file:Suppress("PLATFORM_CLASS_MAPPED_TO_KOTLIN")

package app.onlynazril.extension.tiktok.ui.dialogs

import android.app.Activity
import android.app.Dialog
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.text.Editable
import android.text.TextUtils
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.Window
import android.view.WindowManager
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView

import java.util.Locale

import app.onlynazril.extension.tiktok.AppLocale
import app.onlynazril.extension.tiktok.StampText
import app.onlynazril.extension.tiktok.internal.Activities
import app.onlynazril.extension.tiktok.settings.PostDateFormat
import app.onlynazril.extension.tiktok.ui.components.ActionView
import app.onlynazril.extension.tiktok.ui.components.TextField
import app.onlynazril.extension.tiktok.ui.support.dismissAction
import app.onlynazril.extension.tiktok.ui.support.trimText
import app.onlynazril.extension.tiktok.ui.theme.Fonts
import app.onlynazril.extension.tiktok.ui.theme.Tokens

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
    interface OnPatternListener {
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

        val dialog = Dialog(activity)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)

        val field = field(activity, current)
        val status = secondary(activity)
        status.setSingleLine(true)
        status.setEllipsize(TextUtils.TruncateAt.END)
        status.setGravity(Gravity.CENTER)
        val warning = secondary(activity)
        warning.setGravity(Gravity.CENTER)
        warning.setText("Long dates can push the @handle into an ellipsis.")
        warning.setTextColor(Tokens.TEXT_WARNING)
        warning.setVisibility(View.GONE)

        val update = object : Runnable {
            override fun run() {
                refresh(field, status, warning, locale)
            }
        }
        field.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}

            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}

            override fun afterTextChanged(s: Editable?) {
                update.run()
            }
        })
        update.run()

        dialog.setContentView(
            panel(activity, dialog, title, hintText, field, status, warning, locale, save),
        )
        val window = dialog.getWindow()
        if (window != null) {
            window.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            window.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
            val attributes = window.getAttributes()
            attributes.dimAmount = 0.6f
            window.setAttributes(attributes)
            val width = Math.min(
                Tokens.dp(activity, Tokens.PANEL_WIDTH_DP),
                (activity.getResources().getDisplayMetrics().widthPixels
                    * Tokens.PANEL_WIDTH_FRACTION).toInt(),
            )
            window.setLayout(width, WindowManager.LayoutParams.WRAP_CONTENT)
        }
        dialog.show()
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
        val column = LinearLayout(activity)
        column.setOrientation(LinearLayout.VERTICAL)
        column.setBackground(panelBackground(activity))
        column.setPadding(
            Tokens.dp(activity, Tokens.PANEL_PAD_DP),
            Tokens.dp(activity, Tokens.PANEL_PAD_DP),
            Tokens.dp(activity, Tokens.PANEL_PAD_DP),
            Tokens.dp(activity, Tokens.PANEL_PAD_DP),
        )

        val heading = TextView(activity)
        heading.setText(title)
        heading.setTextSize(Tokens.PANEL_TITLE_SP)
        heading.setTypeface(Fonts.face(true))
        heading.setTextColor(Tokens.TEXT_PRIMARY)
        heading.setGravity(Gravity.CENTER)
        column.addView(heading)

        val hint = secondary(activity)
        hint.setText(hintText)
        hint.setGravity(Gravity.CENTER)
        val hintParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT,
        )
        hintParams.topMargin = Tokens.dp(activity, Tokens.SPACE_2)
        hintParams.bottomMargin = Tokens.dp(activity, Tokens.SPACE_4)
        hint.setLayoutParams(hintParams)
        column.addView(hint)

        val fieldBlock = LinearLayout(activity)
        fieldBlock.setOrientation(LinearLayout.VERTICAL)
        fieldBlock.setPadding(
            0,
            Tokens.dp(activity, Tokens.SPACE_8),
            0,
            Tokens.dp(activity, Tokens.SPACE_4),
        )
        fieldBlock.addView(field)

        val statusParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT,
        )
        statusParams.topMargin = Tokens.dp(activity, Tokens.SPACE_2)
        fieldBlock.addView(status, statusParams)
        fieldBlock.addView(warning, statusParams)
        column.addView(fieldBlock)

        val actions = LinearLayout(activity)
        actions.setOrientation(LinearLayout.HORIZONTAL)
        actions.setPadding(0, Tokens.dp(activity, Tokens.SPACE_8), 0, 0)

        val fullRadius = Tokens.dp(activity, Tokens.ACTION_RADIUS_DP).toFloat()
        val borderWidth = Tokens.dp(activity, 1)

        val cancelButton = ActionView(
            activity,
            "Cancel",
            Color.TRANSPARENT,
            Tokens.TEXT_DANGER,
            dismissAction(dialog),
            true,
        )
        val cancelBg = GradientDrawable()
        cancelBg.setColor(Color.TRANSPARENT)
        cancelBg.setCornerRadius(fullRadius)
        cancelBg.setStroke(borderWidth, Tokens.BORDER_DANGER)
        val cancelMask = GradientDrawable()
        cancelMask.setColor(Color.WHITE)
        cancelMask.setCornerRadius(fullRadius)
        cancelButton.setBackground(
            RippleDrawable(ColorStateList.valueOf(Tokens.RIPPLE_ERROR), cancelBg, cancelMask),
        )
        actions.addView(
            cancelButton,
            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f),
        )

        val saveButton = ActionView(
            activity,
            "Save",
            Tokens.BG_WHITE,
            Tokens.TEXT_ON_LIGHT,
            object : Runnable {
                override fun run() {
                    val pattern = trimText(field.getText().toString())
                    if (!PostDateFormat.isValidPattern(pattern, locale)) {
                        // The status line is already in its error state; saving stays open on purpose.
                        refresh(field, status, warning, locale)
                        return
                    }
                    save.onPatternChanged(pattern)
                    dialog.dismiss()
                }
            },
            true,
        )
        val saveBg = GradientDrawable()
        saveBg.setColor(Tokens.BG_WHITE)
        saveBg.setCornerRadius(fullRadius)
        val saveMask = GradientDrawable()
        saveMask.setColor(Color.WHITE)
        saveMask.setCornerRadius(fullRadius)
        saveButton.setBackground(
            RippleDrawable(ColorStateList.valueOf(Tokens.RIPPLE_DARK), saveBg, saveMask),
        )
        val saveParams = LinearLayout.LayoutParams(
            0,
            LinearLayout.LayoutParams.WRAP_CONTENT,
            1f,
        )
        saveParams.leftMargin = Tokens.dp(activity, Tokens.SPACE_2)
        actions.addView(saveButton, saveParams)

        column.addView(actions)
        return column
    }

    /**
     * One line, always present: the sample when the pattern works, a sentence naming the problem
     * when it does not. Keeping both states in the same single-line view is what stops the panel
     * from growing or shrinking as the field is edited.
     */
    private fun refresh(field: EditText, status: TextView, warning: TextView, locale: Locale) {
        val pattern = trimText(field.getText().toString())
        if (pattern.length == 0) {
            warning.setVisibility(View.GONE)
            message(status, "A pattern is required.", Tokens.TEXT_DANGER)
            return
        }
        if (!PostDateFormat.isValidPattern(pattern, locale)) {
            warning.setVisibility(View.GONE)
            message(status, "Not a date pattern.", Tokens.TEXT_DANGER)
            return
        }
        val millis = System.currentTimeMillis() - SAMPLE_AGE_MILLIS
        val sample = StampText.date(millis, locale, pattern, false)
        warning.setVisibility(if (sample.length > SAFE_SAMPLE_LENGTH) View.VISIBLE else View.GONE)
        message(status, "Sample: " + sample, Tokens.TEXT_SECONDARY)
    }

    private fun message(status: TextView, text: String, color: Int) {
        status.setTextColor(color)
        status.setText(text)
    }

    private fun field(context: Context, value: String?): EditText {
        return TextField.create(context)
            .hint("d MMM yyyy")
            .text(value)
            .build()
    }

    private fun secondary(context: Context): TextView {
        val view = TextView(context)
        view.setTextSize(Tokens.SUBTITLE_SP)
        view.setTextColor(Tokens.TEXT_SECONDARY)
        view.setTypeface(Fonts.face(false))
        return view
    }

    private fun panelBackground(context: Context): GradientDrawable {
        val panel = GradientDrawable()
        panel.setShape(GradientDrawable.RECTANGLE)
        panel.setCornerRadius(Tokens.dp(context, Tokens.PANEL_RADIUS_DP).toFloat())
        panel.setColor(Tokens.PANEL)
        panel.setStroke(Tokens.dp(context, 1), Tokens.HAIRLINE)
        return panel
    }
}

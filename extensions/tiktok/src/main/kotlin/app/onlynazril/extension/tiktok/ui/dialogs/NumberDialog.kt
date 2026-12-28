@file:Suppress("PLATFORM_CLASS_MAPPED_TO_KOTLIN")

package app.onlynazril.extension.tiktok.ui.dialogs

import android.app.Activity
import android.app.Dialog
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.Window
import android.view.WindowManager
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView

import java.lang.Long as JavaLong

import app.onlynazril.extension.tiktok.internal.Activities
import app.onlynazril.extension.tiktok.ui.components.ActionView
import app.onlynazril.extension.tiktok.ui.components.TextField
import app.onlynazril.extension.tiktok.ui.support.dismissAction
import app.onlynazril.extension.tiktok.ui.support.trimText
import app.onlynazril.extension.tiktok.ui.theme.Fonts
import app.onlynazril.extension.tiktok.ui.theme.Tokens

/**
 * The dialog behind a one-number row: a single numeric field and Save/Cancel.
 * <p>
 * Built on the screen's own palette rather than a dialog theme, the same as {@link RangeDialog},
 * so the panel color, corner radius and button chrome do not depend on the activity's theme.
 * An empty field means zero, which is how a threshold is turned off.
 */
object NumberDialog {
    interface OnValueChangeListener {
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

        val dialog = Dialog(activity)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)

        val field = field(activity, fieldHint, value)
        dialog.setContentView(panel(activity, dialog, title, hintText, field, save))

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
        save: OnValueChangeListener,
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

        val hint = TextView(activity)
        hint.setText(hintText)
        hint.setTextSize(Tokens.SUBTITLE_SP)
        hint.setTextColor(Tokens.TEXT_SECONDARY)
        hint.setTypeface(Fonts.face(false))
        hint.setGravity(Gravity.CENTER)
        val hintParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT,
        )
        hintParams.topMargin = Tokens.dp(activity, Tokens.SPACE_2)
        hintParams.bottomMargin = Tokens.dp(activity, Tokens.SPACE_4)
        hint.setLayoutParams(hintParams)
        column.addView(hint)

        val fieldRow = LinearLayout(activity)
        fieldRow.setOrientation(LinearLayout.HORIZONTAL)
        fieldRow.setGravity(Gravity.CENTER)
        fieldRow.setPadding(
            0,
            Tokens.dp(activity, Tokens.SPACE_8),
            0,
            Tokens.dp(activity, Tokens.SPACE_4),
        )
        fieldRow.addView(field)
        column.addView(fieldRow)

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
                    save.onValueChanged(parse(field))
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

    private fun field(context: Context, fieldHint: String?, value: Long): EditText {
        return TextField.create(context)
            .hint(fieldHint ?: "")
            .text(if (value == 0L) "" else JavaLong.toString(value))
            .inputType(InputType.TYPE_CLASS_NUMBER)
            .widthDp(120)
            .build()
    }

    private fun panelBackground(context: Context): Drawable {
        val panel = GradientDrawable()
        panel.setShape(GradientDrawable.RECTANGLE)
        panel.setCornerRadius(Tokens.dp(context, Tokens.PANEL_RADIUS_DP).toFloat())
        panel.setColor(Tokens.PANEL)
        panel.setStroke(Tokens.dp(context, 1), Tokens.HAIRLINE)
        return panel
    }

    /** Empty is zero; invalid input is zero too, so nothing half-typed is ever stored. */
    private fun parse(field: EditText): Long {
        val text = trimText(field.getText().toString())
        if (text.length == 0) return 0L
        try {
            return Math.max(0L, JavaLong.parseLong(text))
        } catch (_: NumberFormatException) {
            return 0L
        }
    }
}

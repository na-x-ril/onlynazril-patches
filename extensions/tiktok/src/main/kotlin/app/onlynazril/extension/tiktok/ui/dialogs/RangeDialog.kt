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
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView

import java.lang.Long as JavaLong

import app.onlynazril.extension.tiktok.internal.Activities
import app.onlynazril.extension.tiktok.ui.components.ActionView
import app.onlynazril.extension.tiktok.ui.components.TextField
import app.onlynazril.extension.tiktok.ui.support.dismissAction
import app.onlynazril.extension.tiktok.ui.support.longText
import app.onlynazril.extension.tiktok.ui.support.trimText
import app.onlynazril.extension.tiktok.ui.theme.Fonts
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
    interface OnRangeChangeListener {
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

        val dialog = Dialog(activity)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)

        val minField = field(activity, "min", text(min, NO_MIN))
        val maxField = field(activity, "max", text(max, NO_MAX))
        dialog.setContentView(panel(activity, dialog, title, minField, maxField, save))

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
        minField: EditText,
        maxField: EditText,
        save: OnRangeChangeListener,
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
        hint.setText("Leave a field empty for no bound on that side.")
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

        val pair = LinearLayout(activity)
        pair.setOrientation(LinearLayout.HORIZONTAL)
        pair.setGravity(Gravity.CENTER)
        pair.setPadding(
            0,
            Tokens.dp(activity, Tokens.SPACE_8),
            0,
            Tokens.dp(activity, Tokens.SPACE_4),
        )
        pair.addView(minField)
        pair.addView(dash(activity))
        pair.addView(maxField)
        column.addView(pair)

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
                    var min = parse(minField, NO_MIN)
                    var max = parse(maxField, NO_MAX)
                    if (min > max) {
                        val swap = min
                        min = max
                        max = swap
                    }
                    save.onRangeChanged(min, max)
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

    private fun field(context: Context, hint: String, value: String): EditText {
        return TextField.create(context)
            .hint(hint)
            .text(value)
            .inputType(InputType.TYPE_CLASS_NUMBER)
            .imeOptions(EditorInfo.IME_ACTION_DONE)
            .widthDp(96)
            .build()
    }

    private fun dash(context: Context): TextView {
        val view = TextView(context)
        view.setText("\u2013")
        view.setTextSize(Tokens.ACTION_SP)
        view.setTextColor(Tokens.TEXT_SECONDARY)
        view.setTypeface(Fonts.face(false))
        view.setPadding(
            Tokens.dp(context, Tokens.SPACE_2),
            0,
            Tokens.dp(context, Tokens.SPACE_2),
            0,
        )
        return view
    }

    private fun panelBackground(context: Context): Drawable {
        val panel = GradientDrawable()
        panel.setShape(GradientDrawable.RECTANGLE)
        panel.setCornerRadius(Tokens.dp(context, Tokens.PANEL_RADIUS_DP).toFloat())
        panel.setColor(Tokens.PANEL)
        panel.setStroke(Tokens.dp(context, 1), Tokens.HAIRLINE)
        return panel
    }

    /** The field's value, or `fallback` for empty/invalid input; never below zero. */
    private fun parse(field: EditText, fallback: Long): Long {
        val text = trimText(field.getText().toString())
        if (text.length == 0) return fallback
        try {
            val value = JavaLong.parseLong(text)
            return if (value < 0L) 0L else value
        } catch (_: NumberFormatException) {
            return fallback
        }
    }

    /** What a value looks like in its field: a bound at the extreme is shown as empty. */
    private fun text(value: Long, unset: Long): String {
        return if (value == unset) "" else longText(value)
    }
}

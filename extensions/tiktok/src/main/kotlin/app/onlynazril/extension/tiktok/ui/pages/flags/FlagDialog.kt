@file:Suppress("PLATFORM_CLASS_MAPPED_TO_KOTLIN")

package app.onlynazril.extension.tiktok.ui.pages.flags

import android.app.Activity
import android.app.Dialog
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.text.InputType
import android.util.DisplayMetrics
import android.view.Gravity
import android.view.View
import android.view.Window
import android.view.WindowManager
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

import java.lang.Double as JavaDouble
import java.lang.Float as JavaFloat
import java.lang.Integer as JavaInteger
import java.lang.Long as JavaLong

import app.onlynazril.extension.tiktok.internal.Activities
import app.onlynazril.extension.tiktok.ui.components.ActionView
import app.onlynazril.extension.tiktok.ui.theme.Fonts
import app.onlynazril.extension.tiktok.ui.components.TextField
import app.onlynazril.extension.tiktok.ui.components.ToggleView
import app.onlynazril.extension.tiktok.ui.theme.Tokens
import app.onlynazril.extension.tiktok.ui.support.dismissAction
import app.onlynazril.extension.tiktok.ui.support.lowerAsciiText
import app.onlynazril.extension.tiktok.ui.support.trimText

/**
 * The editor behind one feature-flag row: the key, the app's own value, and the input that
 * fits the flag's type.
 * <p>
 * A boolean is a switch, an int/long is a number-only field, a float/double is a number field with
 * the decimal key, and a string flag is a plain field. The value is checked against the type before
 * it is saved; an empty number or text field clears the override, while a boolean clears through
 * Reset, because a switch has no empty state.
 */
object FlagDialog {
    interface OnValueListener {
        /** The new override text, or null when the override is cleared. */
        fun onValue(value: String?)
    }

    @JvmStatic
    fun show(
        context: Context?,
        key: String?,
        type: String?,
        appValue: String?,
        override: String?,
        save: OnValueListener,
    ) {
        val activity = Activities.of(context)
        if (activity == null || activity.isFinishing) return

        val dialog = Dialog(activity)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)

        val input = input(activity, type, appValue, override)
        val status = note(activity, Tokens.TEXT_SECONDARY)
        status.setText("Default: " + appValue)

        // The panel scrolls and may grow with its content; the window is measured first so a
        // short dialog stays short and a long one uses the height it needs, up to most of screen.
        val scroller = ScrollView(activity)
        scroller.setFillViewport(false)
        scroller.setOverScrollMode(View.OVER_SCROLL_IF_CONTENT_SCROLLS)
        scroller.addView(panel(activity, dialog, key, type, input, status, override != null, save))
        dialog.setContentView(scroller)

        val window = dialog.getWindow()
        if (window != null) {
            window.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            window.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
            val attributes = window.getAttributes()
            attributes.dimAmount = 0.6f
            window.setAttributes(attributes)

            val metrics = activity.getResources().getDisplayMetrics()
            // The one width every dialog uses. This editor used to add 40dp to it, which made the
            // flag panel wider than the dialog that opened it.
            val width = Math.min(
                Tokens.dp(activity, Tokens.PANEL_WIDTH_DP),
                (metrics.widthPixels * Tokens.PANEL_WIDTH_FRACTION).toInt(),
            )
            val maxHeight = (metrics.heightPixels * 0.86f).toInt()
            val exactWidth = View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY)
            val atMostHeight = View.MeasureSpec.makeMeasureSpec(maxHeight, View.MeasureSpec.AT_MOST)
            scroller.measure(exactWidth, atMostHeight)
            val height = Math.min(scroller.getMeasuredHeight(), maxHeight)
            window.setLayout(width, height)
        }
        dialog.show()
    }

    /** The type's name as the row and the hint show it. */
    @JvmStatic
    fun typeName(type: String?): String {
        if (type == null) return "flag"
        if (type.equals("b")) return "boolean"
        if (type.equals("i")) return "int"
        if (type.equals("j")) return "long"
        if (type.equals("f")) return "float"
        if (type.equals("d")) return "double"
        if (type.equals("s")) return "string"
        if (type.equals("o")) return "object"
        return "flag"
    }

    /** Whether the text can stand as this type's override; null or blank clears it instead. */
    @JvmStatic
    fun isValid(type: String?, text: String?): Boolean {
        val value = if (text == null) "" else trimText(text)
        if (value.length == 0) return true
        val kind = if (type == null) "" else type
        if (kind.equals("b")) {
            val lower = lowerAsciiText(value)
            return lower.equals("true") || lower.equals("false")
                || lower.equals("1") || lower.equals("0")
                || lower.equals("on") || lower.equals("off")
                || lower.equals("yes") || lower.equals("no")
        }
        if (kind.equals("i")) {
            try {
                JavaInteger.parseInt(value)
                return true
            } catch (_: NumberFormatException) {
                return false
            }
        }
        if (kind.equals("j")) {
            try {
                JavaLong.parseLong(value)
                return true
            } catch (_: NumberFormatException) {
                return false
            }
        }
        if (kind.equals("f")) {
            try {
                JavaFloat.parseFloat(value)
                return true
            } catch (_: NumberFormatException) {
                return false
            }
        }
        if (kind.equals("d")) {
            try {
                JavaDouble.parseDouble(value)
                return true
            } catch (_: NumberFormatException) {
                return false
            }
        }
        return true
    }

    /** The control that edits one value, and the value it reads back. */
    private class Input(
        val view: View,
        private val field: EditText?,
        private val toggle: ToggleView?,
    ) {
        fun value(): String {
            val currentToggle = toggle
            if (currentToggle != null) {
                return if (currentToggle.isChecked()) "true" else "false"
            }
            val currentField = field
            return if (currentField == null) {
                ""
            } else {
                trimText(currentField.getText().toString())
            }
        }
    }

    private fun input(
        activity: Activity,
        type: String?,
        appValue: String?,
        override: String?,
    ): Input {
        if ("b".equals(type)) {
            val row = LinearLayout(activity)
            row.setOrientation(LinearLayout.HORIZONTAL)
            row.setGravity(Gravity.CENTER_VERTICAL)
            val label = note(activity, Tokens.TEXT_PRIMARY)
            label.setText("Override value")
            row.addView(
                label,
                LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f),
            )
            val toggle = ToggleView(activity)
            val initial = if (override != null) override else appValue
            toggle.setChecked(booleanValue(initial))
            row.addView(
                toggle,
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                ),
            )
            return Input(row, null, toggle)
        }
        val field = TextField.create(activity)
            .hint(hint(type))
            .text(override ?: "")
            .inputType(inputType(type))
            .build()
        return Input(field, field, null)
    }

    private fun hint(type: String?): String {
        val kind = if (type == null) "" else type
        if (kind.equals("i")) {
            return "Int, empty keeps TikTok's"
        }
        if (kind.equals("j")) {
            return "Long, empty keeps TikTok's"
        }
        if (kind.equals("f")) {
            return "Float, empty keeps TikTok's"
        }
        if (kind.equals("d")) {
            return "Double, empty keeps TikTok's"
        }
        return "Empty keeps TikTok's value"
    }

    private fun inputType(type: String?): Int {
        val kind = if (type == null) "" else type
        if (kind.equals("i") || kind.equals("j")) {
            return InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_SIGNED
        }
        if (kind.equals("f") || kind.equals("d")) {
            return (InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_SIGNED
                or InputType.TYPE_NUMBER_FLAG_DECIMAL)
        }
        return InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
    }

    private fun booleanValue(value: String?): Boolean {
        if (value == null) return false
        val text = lowerAsciiText(trimText(value))
        return text.equals("true") || text.equals("1")
            || text.equals("on") || text.equals("yes")
    }

    private fun panel(
        activity: Activity,
        dialog: Dialog,
        key: String?,
        type: String?,
        input: Input,
        status: TextView,
        overridden: Boolean,
        save: OnValueListener,
    ): LinearLayout {
        val column = LinearLayout(activity)
        column.setOrientation(LinearLayout.VERTICAL)
        val background = GradientDrawable()
        background.setShape(GradientDrawable.RECTANGLE)
        background.setCornerRadius(Tokens.dp(activity, Tokens.PANEL_RADIUS_DP).toFloat())
        background.setColor(Tokens.PANEL)
        background.setStroke(Tokens.dp(activity, 1), Tokens.HAIRLINE)
        column.setBackground(background)
        column.setPadding(
            Tokens.dp(activity, Tokens.PANEL_PAD_DP),
            Tokens.dp(activity, Tokens.PANEL_PAD_DP),
            Tokens.dp(activity, Tokens.PANEL_PAD_DP),
            Tokens.dp(activity, Tokens.PANEL_PAD_DP),
        )

        val heading = TextView(activity)
        heading.setText(key)
        heading.setTextSize(Tokens.PANEL_TITLE_SP)
        heading.setTypeface(Fonts.face(true))
        heading.setTextColor(Tokens.TEXT_PRIMARY)
        heading.setGravity(Gravity.CENTER)
        // The key is what the row is, so the dialog shows all of it instead of cutting it in the
        // middle; a long one wraps onto the next lines.
        heading.setSingleLine(false)
        heading.setEllipsize(null)
        heading.setPadding(
            Tokens.dp(activity, Tokens.SPACE_2),
            0,
            Tokens.dp(activity, Tokens.SPACE_2),
            0,
        )
        column.addView(heading)

        val kind = note(activity, Tokens.TEXT_SECONDARY)
        kind.setGravity(Gravity.CENTER)
        val kindParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT,
        )
        kindParams.topMargin = Tokens.dp(activity, Tokens.SPACE_2)
        kind.setLayoutParams(kindParams)
        kind.setText(typeName(type))
        column.addView(kind)

        val fieldBlock = LinearLayout(activity)
        fieldBlock.setOrientation(LinearLayout.VERTICAL)
        fieldBlock.setPadding(
            0,
            Tokens.dp(activity, Tokens.SPACE_8),
            0,
            Tokens.dp(activity, Tokens.SPACE_4),
        )
        fieldBlock.addView(input.view)
        val statusParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT,
        )
        statusParams.topMargin = Tokens.dp(activity, Tokens.SPACE_2)
        fieldBlock.addView(status, statusParams)
        column.addView(fieldBlock)

        val actions = LinearLayout(activity)
        actions.setOrientation(LinearLayout.HORIZONTAL)
        actions.setPadding(0, Tokens.dp(activity, Tokens.SPACE_8), 0, 0)

        val radius = Tokens.dp(activity, Tokens.ACTION_RADIUS_DP).toFloat()
        val cancel = ActionView(
            activity,
            "Cancel",
            Color.TRANSPARENT,
            Tokens.TEXT_DANGER,
            dismissAction(dialog),
            true,
        )
        val cancelBackground = GradientDrawable()
        cancelBackground.setColor(Color.TRANSPARENT)
        cancelBackground.setCornerRadius(radius)
        cancelBackground.setStroke(Tokens.dp(activity, 1), Tokens.BORDER_DANGER)
        val cancelMask = GradientDrawable()
        cancelMask.setColor(Color.WHITE)
        cancelMask.setCornerRadius(radius)
        cancel.setBackground(
            RippleDrawable(ColorStateList.valueOf(Tokens.RIPPLE_ERROR), cancelBackground, cancelMask),
        )
        actions.addView(
            cancel,
            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f),
        )

        if (overridden) {
            val reset = ActionView(
                activity,
                "Reset",
                Color.TRANSPARENT,
                Tokens.TEXT_SECONDARY,
                object : Runnable {
                    override fun run() {
                        save.onValue(null)
                        dialog.dismiss()
                    }
                },
                true,
            )
            val resetBackground = GradientDrawable()
            resetBackground.setColor(Color.TRANSPARENT)
            resetBackground.setCornerRadius(radius)
            resetBackground.setStroke(Tokens.dp(activity, 1), Tokens.HAIRLINE)
            val resetMask = GradientDrawable()
            resetMask.setColor(Color.WHITE)
            resetMask.setCornerRadius(radius)
            reset.setBackground(
                RippleDrawable(ColorStateList.valueOf(Tokens.RIPPLE_DARK), resetBackground, resetMask),
            )
            val resetParams = LinearLayout.LayoutParams(
                0,
                LinearLayout.LayoutParams.WRAP_CONTENT,
                1f,
            )
            resetParams.leftMargin = Tokens.dp(activity, Tokens.SPACE_2)
            actions.addView(reset, resetParams)
        }

        val saveButton = ActionView(
            activity,
            "Save",
            Tokens.BG_WHITE,
            Tokens.TEXT_ON_LIGHT,
            object : Runnable {
                override fun run() {
                    val text = input.value()
                    if (!isValid(type, text)) {
                        status.setTextColor(Tokens.TEXT_DANGER)
                        status.setText("Not a valid " + typeName(type) + ".")
                        return
                    }
                    save.onValue(if (text.length == 0) null else text)
                    dialog.dismiss()
                }
            },
            true,
        )
        val saveBackground = GradientDrawable()
        saveBackground.setColor(Tokens.BG_WHITE)
        saveBackground.setCornerRadius(radius)
        val saveMask = GradientDrawable()
        saveMask.setColor(Color.WHITE)
        saveMask.setCornerRadius(radius)
        saveButton.setBackground(
            RippleDrawable(ColorStateList.valueOf(Tokens.RIPPLE_DARK), saveBackground, saveMask),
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

    private fun note(context: Context, color: Int): TextView {
        val view = TextView(context)
        view.setTextSize(Tokens.SUBTITLE_SP)
        view.setTextColor(color)
        view.setTypeface(Fonts.face(false))
        return view
    }
}

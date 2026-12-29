package app.onlynazril.extension.tiktok.ui.pages.flags

import android.app.Activity
import android.app.Dialog
import android.content.Context
import android.graphics.Color
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

import app.onlynazril.extension.tiktok.internal.Activities
import app.onlynazril.extension.tiktok.ui.components.ActionView
import app.onlynazril.extension.tiktok.ui.components.TextField
import app.onlynazril.extension.tiktok.ui.components.ToggleView
import app.onlynazril.extension.tiktok.ui.dialogs.DialogKit
import app.onlynazril.extension.tiktok.ui.support.dismissAction
import app.onlynazril.extension.tiktok.ui.support.horizontalLayout
import app.onlynazril.extension.tiktok.ui.support.linearParams
import app.onlynazril.extension.tiktok.ui.support.setPaddingDp
import app.onlynazril.extension.tiktok.ui.support.textView
import app.onlynazril.extension.tiktok.ui.support.verticalLayout
import app.onlynazril.extension.tiktok.ui.theme.Tokens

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
    fun interface OnValueListener {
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

        val dialog = DialogKit.create(activity)
        val input = input(activity, type, appValue, override)
        val status = note(activity, Tokens.TEXT_SECONDARY)
        status.text = "Default: $appValue"

        // The panel scrolls and may grow with its content; the window is measured first so a
        // short dialog stays short and a long one uses the height it needs, up to most of screen.
        val scroller = ScrollView(activity)
        scroller.isFillViewport = false
        scroller.overScrollMode = View.OVER_SCROLL_IF_CONTENT_SCROLLS
        scroller.addView(panel(activity, dialog, key, type, input, status, override != null, save))
        dialog.setContentView(scroller)

        val window = dialog.getWindow()
        if (window != null) {
            DialogKit.configureWindow(dialog, activity)
            val metrics = activity.resources.displayMetrics
            // The one width every dialog uses. This editor used to add 40dp to it, which made the
            // flag panel wider than the dialog that opened it.
            val width = DialogKit.width(activity)
            val maxHeight = (metrics.heightPixels * 0.86f).toInt()
            val exactWidth = View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY)
            val atMostHeight = View.MeasureSpec.makeMeasureSpec(maxHeight, View.MeasureSpec.AT_MOST)
            scroller.measure(exactWidth, atMostHeight)
            val height = minOf(scroller.measuredHeight, maxHeight)
            window.setLayout(width, height)
        }
        dialog.show()
    }

    /** The type's name as the row and the hint show it. */
    @JvmStatic
    fun typeName(type: String?): String {
        return when (type) {
            "b" -> "boolean"
            "i" -> "int"
            "j" -> "long"
            "f" -> "float"
            "d" -> "double"
            "s" -> "string"
            "o" -> "object"
            else -> "flag"
        }
    }

    /** Whether the text can stand as this type's override; null or blank clears it instead. */
    @JvmStatic
    fun isValid(type: String?, text: String?): Boolean {
        val value = text.orEmpty().trim { it <= ' ' }
        if (value.isEmpty()) return true
        return when (type) {
            "b" -> {
                val lower = value.lowercase()
                lower == "true" || lower == "false"
                    || lower == "1" || lower == "0"
                    || lower == "on" || lower == "off"
                    || lower == "yes" || lower == "no"
            }
            "i" -> value.toIntOrNull() != null
            "j" -> value.toLongOrNull() != null
            "f" -> value.toFloatOrNull() != null
            "d" -> value.toDoubleOrNull() != null
            else -> true
        }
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
            return currentField?.text?.toString()?.trim { it <= ' ' }.orEmpty()
        }
    }

    private fun input(
        activity: Activity,
        type: String?,
        appValue: String?,
        override: String?,
    ): Input {
        if ("b" == type) {
            val row = activity.horizontalLayout(Gravity.CENTER_VERTICAL)
            val label = note(activity, Tokens.TEXT_PRIMARY)
            label.text = "Override value"
            row.addView(label, activity.linearParams(width = 0, weight = 1f))
            val toggle = ToggleView(activity)
            val initial = override ?: appValue
            toggle.setChecked(booleanValue(initial))
            row.addView(toggle, activity.linearParams(width = LinearLayout.LayoutParams.WRAP_CONTENT))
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
        return when (type) {
            "i" -> "Int, empty keeps TikTok's"
            "j" -> "Long, empty keeps TikTok's"
            "f" -> "Float, empty keeps TikTok's"
            "d" -> "Double, empty keeps TikTok's"
            else -> "Empty keeps TikTok's value"
        }
    }

    private fun inputType(type: String?): Int {
        return when (type) {
            "i", "j" -> InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_SIGNED
            "f", "d" -> (
                InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_SIGNED
                    or InputType.TYPE_NUMBER_FLAG_DECIMAL
                )
            else -> InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
        }
    }

    private fun booleanValue(value: String?): Boolean {
        val text = value.orEmpty().trim { it <= ' ' }.lowercase()
        return text == "true" || text == "1"
            || text == "on" || text == "yes"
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
        val column = DialogKit.column(activity)
        val heading = activity.textView(
            text = key,
            sizeSp = Tokens.PANEL_TITLE_SP,
            bold = true,
            gravity = Gravity.CENTER,
        )
        // The key is what the row is, so the dialog shows all of it instead of cutting it in the
        // middle; a long one wraps onto the next lines.
        heading.isSingleLine = false
        heading.ellipsize = null
        heading.setPaddingDp(Tokens.SPACE_2, 0, Tokens.SPACE_2, 0)
        column.addView(heading)

        val kind = note(activity, Tokens.TEXT_SECONDARY)
        kind.gravity = Gravity.CENTER
        kind.text = typeName(type)
        column.addView(kind, activity.linearParams(topDp = Tokens.SPACE_2))

        val fieldBlock = activity.verticalLayout()
        fieldBlock.setPaddingDp(0, Tokens.SPACE_8, 0, Tokens.SPACE_4)
        fieldBlock.addView(input.view)
        fieldBlock.addView(status, activity.linearParams(topDp = Tokens.SPACE_2))
        column.addView(fieldBlock)

        val actions = activity.horizontalLayout()
        actions.setPaddingDp(0, Tokens.SPACE_8, 0, 0)

        val cancel = ActionView(
            activity,
            "Cancel",
            Color.TRANSPARENT,
            Tokens.TEXT_DANGER,
            dismissAction(dialog),
            true,
        ).apply { useDangerOutline() }
        actions.addView(cancel, activity.linearParams(width = 0, weight = 1f))

        if (overridden) {
            val reset = ActionView(
                activity,
                "Reset",
                Color.TRANSPARENT,
                Tokens.TEXT_SECONDARY,
                {
                    save.onValue(null)
                    dialog.dismiss()
                },
                true,
            ).apply { useNeutralOutline() }
            actions.addView(
                reset,
                activity.linearParams(width = 0, weight = 1f, leftDp = Tokens.SPACE_2),
            )
        }

        val saveButton = ActionView(
            activity,
            "Save",
            Tokens.BG_WHITE,
            Tokens.TEXT_ON_LIGHT,
            {
                val text = input.value()
                if (isValid(type, text)) {
                    save.onValue(text.ifEmpty { null })
                    dialog.dismiss()
                } else {
                    status.setTextColor(Tokens.TEXT_DANGER)
                    status.text = "Not a valid " + typeName(type) + "."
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

    private fun note(context: Context, color: Int): TextView {
        return context.textView(sizeSp = Tokens.SUBTITLE_SP, color = color)
    }
}

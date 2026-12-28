@file:Suppress("PLATFORM_CLASS_MAPPED_TO_KOTLIN")

package app.onlynazril.extension.tiktok.ui.components

import android.content.Context
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.text.InputType
import android.view.Gravity
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.LinearLayout
import app.onlynazril.extension.tiktok.ui.theme.Fonts
import app.onlynazril.extension.tiktok.ui.theme.Tokens

/**
 * A text field, built through a small builder.
 *
 * The look is the one the screen already had: the outlined pill, hairline border, dim hint. What
 * changed is that the shape is drawn alone, without the button's ripple, so pressing a field does
 * not flash like pressing a button. The builder keeps the four fields (search, pattern, number,
 * range) on one code path, so a later palette change lands everywhere at once.
 */
object TextField {
    @JvmStatic
    fun create(context: Context): Builder = Builder(context)

    /** Fluent setup; only the values a caller needs are set. */
    class Builder(private val context: Context) {
        private var hint: String? = null
        private var text: String? = null
        private var inputType =
            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
        private var imeOptions = EditorInfo.IME_ACTION_DONE
        private var widthDp = -1
        private var heightDp = 44
        private var horizontalPaddingDp = Tokens.SPACE_2
        private var centered = true

        fun hint(value: String?): Builder {
            hint = value
            return this
        }

        fun text(value: String?): Builder {
            text = value
            return this
        }

        fun inputType(type: Int): Builder {
            inputType = type
            return this
        }

        fun imeOptions(options: Int): Builder {
            imeOptions = options
            return this
        }

        /** A fixed width in dp; the default fills the row. */
        fun widthDp(dp: Int): Builder {
            widthDp = dp
            return this
        }

        fun heightDp(dp: Int): Builder {
            heightDp = dp
            return this
        }

        fun horizontalPaddingDp(dp: Int): Builder {
            horizontalPaddingDp = dp
            return this
        }

        /** Left-aligned text; the default centres it in the pill. */
        fun alignStart(): Builder {
            centered = false
            return this
        }

        fun build(): EditText {
            val field = EditText(context)
            field.setHint(hint)
            val currentText = text
            if (currentText != null) field.setText(currentText)
            field.setTextSize(Tokens.ACTION_SP)
            field.setTextColor(Tokens.TEXT_PRIMARY)
            field.setHintTextColor(Tokens.TEXT_DISABLED)
            field.setTypeface(Fonts.face(false))
            field.setSingleLine(true)
            field.setGravity(
                if (centered) Gravity.CENTER else Gravity.CENTER_VERTICAL or Gravity.START,
            )
            field.setInputType(inputType)
            field.setImeOptions(imeOptions)
            field.setPadding(
                Tokens.dp(context, horizontalPaddingDp.toFloat()),
                0,
                Tokens.dp(context, horizontalPaddingDp.toFloat()),
                0,
            )
            field.setBackground(outline(context))
            field.setLayoutParams(
                LinearLayout.LayoutParams(
                    if (widthDp > 0) {
                        Tokens.dp(context, widthDp.toFloat())
                    } else {
                        LinearLayout.LayoutParams.MATCH_PARENT
                    },
                    Tokens.dp(context, heightDp.toFloat()),
                ),
            )
            return field
        }
    }

    /** The field's shape without a ripple: a background, not a pressable control. */
    private fun outline(context: Context): Drawable {
        val shape = GradientDrawable()
        shape.setShape(GradientDrawable.RECTANGLE)
        shape.setCornerRadius(Tokens.dp(context, Tokens.PANEL_RADIUS_DP).toFloat())
        shape.setColor(Tokens.PANEL)
        shape.setStroke(Tokens.dp(context, 1f), Tokens.HAIRLINE)
        return shape
    }
}

@file:Suppress("PLATFORM_CLASS_MAPPED_TO_KOTLIN")

package app.onlynazril.extension.tiktok.ui

import android.R
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.view.Gravity
import android.view.View
import android.widget.TextView

/**
 * A pressable action, drawn to match the screen: hairline outline, no elevation, no platform
 * button chrome that would bring its own colour and shape between Android versions.
 * <p>
 * The padding is only what a label needs - a platform button adds its own, and that is what makes a
 * small word sit in a large pill. The fill is a parameter because the prompt's panel is a step
 * lighter than the rows, and a button on it should read as part of that panel.
 */
class ActionView(
    context: Context,
    label: String?,
    fill: Int,
    textColor: Int,
    action: Runnable,
) : TextView(context) {
    constructor(context: Context, label: String?, action: Runnable) :
        this(context, label, Tokens.SURFACE, Tokens.ACCENT, action)

    init {
        setText(label)
        setTextSize(Tokens.ACTION_SP)
        setTextColor(actionStateList(textColor))
        setTypeface(Fonts.face(false))
        setGravity(Gravity.CENTER)
        // A little taller than a label on its own, but not a block: at 12dp the button read taller
        // than the panel's own spacing made it look. The horizontal padding stays wider so the
        // label keeps its breathing room.
        setPadding(
            Tokens.dp(context, Tokens.SPACE_6.toFloat()),
            Tokens.dp(context, Tokens.ACTION_PAD_V_DP),
            Tokens.dp(context, Tokens.SPACE_6.toFloat()),
            Tokens.dp(context, Tokens.ACTION_PAD_V_DP),
        )
        setBackground(actionOutline(context, fill))
        setClickable(true)
        setFocusable(true)
        setOnClickListener(object : View.OnClickListener {
            override fun onClick(view: View?) {
                action.run()
            }
        })
    }
}

private fun actionStateList(enabledColor: Int): ColorStateList {
    return ColorStateList(
        arrayOf(intArrayOf(R.attr.state_enabled), intArrayOf()),
        intArrayOf(enabledColor, Tokens.TEXT_DISABLED),
    )
}

private fun actionOutline(context: Context, fill: Int): Drawable {
    // A capsule, named as one: the value is above half any button's height, so GradientDrawable
    // clamps it to the capsule shape the design wants.
    val radius = Tokens.dp(context, Tokens.ACTION_RADIUS_DP)
    val shape = GradientDrawable()
    shape.setShape(GradientDrawable.RECTANGLE)
    shape.setCornerRadius(radius.toFloat())
    shape.setColor(fill)
    shape.setStroke(Tokens.dp(context, 1f), Tokens.HAIRLINE)

    val mask = GradientDrawable()
    mask.setShape(GradientDrawable.RECTANGLE)
    mask.setCornerRadius(radius.toFloat())
    mask.setColor(-1)

    return RippleDrawable(ColorStateList.valueOf(Tokens.SURFACE_PRESSED), shape, mask)
}

@file:Suppress("PLATFORM_CLASS_MAPPED_TO_KOTLIN")

package app.onlynazril.extension.tiktok.ui.components

import android.R
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.view.Gravity
import android.view.View
import android.widget.TextView
import app.onlynazril.extension.tiktok.ui.theme.Fonts
import app.onlynazril.extension.tiktok.ui.theme.Tokens

/**
 * A pressable action, drawn to match the screen: hairline outline, no elevation, no platform
 * button chrome that would bring its own colour and shape between Android versions.
 * <p>
 * The padding is only what a label needs - a platform button adds its own, and that is what makes a
 * small word sit in a large pill. The fill is a parameter because the prompt's panel is a step
 * lighter than the rows, and a button on it should read as part of that panel.
 */
class ActionView(
    private val context: Context,
    label: String?,
    fill: Int,
    textColor: Int,
    action: Runnable,
    large: Boolean,
) : TextView(context) {
    private var normalBackground: Drawable? = null
    private var selectedBackground: Drawable? = null

    constructor(context: Context, label: String?, fill: Int, textColor: Int, action: Runnable) :
        this(context, label, fill, textColor, action, false)

    constructor(context: Context, label: String?, action: Runnable) :
        this(context, label, Tokens.SURFACE, Tokens.ACCENT, action, false)

    constructor(context: Context, label: String?, action: Runnable, large: Boolean) :
        this(context, label, Tokens.SURFACE, Tokens.ACCENT, action, large)

    init {
        setText(label)
        setTextSize(if (large) LARGE_TEXT_SP else SMALL_TEXT_SP)
        setTextColor(actionStateList(textColor))
        setTypeface(Fonts.face(false))
        setGravity(Gravity.CENTER)
        // List controls stay compact; dialog footers and standalone actions use a larger target
        // so they read as the primary action on the panel.
        val horizontal = if (large) LARGE_PAD_H_DP else SMALL_PAD_H_DP
        val vertical = if (large) Tokens.ACTION_PAD_V_DP else SMALL_PAD_V_DP
        setPadding(
            Tokens.dp(context, horizontal),
            Tokens.dp(context, vertical),
            Tokens.dp(context, horizontal),
            Tokens.dp(context, vertical),
        )
        val normal = actionOutline(context, fill, Tokens.SURFACE_PRESSED)
        normalBackground = normal
        setBackground(normal)
        setClickable(true)
        setFocusable(true)
        setOnClickListener(object : View.OnClickListener {
            override fun onClick(view: View?) {
                action.run()
            }
        })
    }

    /** Switches a filter chip between resting and selected paint without rebuilding drawables. */
    fun setPillSelected(selected: Boolean) {
        setTextColor(actionStateList(if (selected) Tokens.TEXT_ON_LIGHT else Tokens.TEXT_SECONDARY))
        val background: Drawable
        if (selected) {
            var cached = selectedBackground
            if (cached == null) {
                // Selected chips use the same dark ripple as the white dialog buttons.
                cached = actionOutline(context, Tokens.BG_WHITE, Tokens.RIPPLE_DARK)
                selectedBackground = cached
            }
            background = cached
        } else {
            var cached = normalBackground
            if (cached == null) {
                cached = actionOutline(context, Tokens.SURFACE, Tokens.SURFACE_PRESSED)
                normalBackground = cached
            }
            background = cached
        }
        if (getBackground() !== background) setBackground(background)
    }
}

private const val SMALL_TEXT_SP = 15f
private const val LARGE_TEXT_SP = 16f
private const val SMALL_PAD_H_DP = 18f
private const val LARGE_PAD_H_DP = 20f
private const val SMALL_PAD_V_DP = 8f

private fun actionStateList(enabledColor: Int): ColorStateList {
    return ColorStateList(
        arrayOf(intArrayOf(R.attr.state_enabled), intArrayOf()),
        intArrayOf(enabledColor, Tokens.TEXT_DISABLED),
    )
}

private fun actionOutline(context: Context, fill: Int, rippleColor: Int): Drawable {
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

    return RippleDrawable(ColorStateList.valueOf(rippleColor), shape, mask)
}

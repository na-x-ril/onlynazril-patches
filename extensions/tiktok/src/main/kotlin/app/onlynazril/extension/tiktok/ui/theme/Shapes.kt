package app.onlynazril.extension.tiktok.ui.theme

import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable

/** A rectangle with an optional hairline stroke; the base for every filled control. */
internal fun roundedShape(
    fillColor: Int,
    radius: Float,
    strokeWidth: Int = 0,
    strokeColor: Int = 0,
): GradientDrawable {
    val shape = GradientDrawable()
    shape.setShape(GradientDrawable.RECTANGLE)
    shape.setCornerRadius(radius)
    shape.setColor(fillColor)
    if (strokeWidth > 0) shape.setStroke(strokeWidth, strokeColor)
    return shape
}

/** A rounded control with the shared ripple mask and optional outline. */
internal fun rippleShape(
    fillColor: Int,
    radius: Float,
    rippleColor: Int,
    strokeWidth: Int = 0,
    strokeColor: Int = 0,
): RippleDrawable {
    val content = roundedShape(fillColor, radius, strokeWidth, strokeColor)
    val mask = roundedShape(Color.WHITE, radius)
    return RippleDrawable(ColorStateList.valueOf(rippleColor), content, mask)
}

/** A square row fill with ripple mask, no corner or outline. */
internal fun flatRipple(fillColor: Int, rippleColor: Int): RippleDrawable {
    val content = ColorDrawable(fillColor)
    val mask = ColorDrawable(Color.WHITE)
    return RippleDrawable(ColorStateList.valueOf(rippleColor), content, mask)
}

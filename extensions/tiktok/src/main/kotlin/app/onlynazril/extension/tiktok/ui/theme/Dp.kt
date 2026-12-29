package app.onlynazril.extension.tiktok.ui.theme

import android.content.Context
import android.util.TypedValue

import kotlin.math.roundToInt

/** Converts a dp value to whole pixels, matching the platform's rounded density scaling. */
internal fun Context.dp(value: Float): Int = (value * resources.displayMetrics.density).roundToInt()

internal fun Context.dp(value: Int): Int = dp(value.toFloat())

/** Converts a dp value to exact pixels for canvas drawing. */
internal fun Context.dpFloat(value: Float): Float {
    return TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP,
        value,
        resources.displayMetrics,
    )
}

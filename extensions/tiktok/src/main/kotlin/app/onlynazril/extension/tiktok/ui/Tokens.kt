@file:Suppress("PLATFORM_CLASS_MAPPED_TO_KOTLIN")

package app.onlynazril.extension.tiktok.ui

import android.content.Context
import android.util.TypedValue

/**
 * One source of truth for the screen's look. Monochrome AMOLED: a pure black canvas, structure
 * only from hairlines and spacing, a single light accent, no cards or gradients.
 * <p>
 * Nothing here is borrowed from the app's theme, so the screen never inherits a color, a shape
 * or a type scale from TikTok.
 */
object Tokens {
    const val BACKGROUND = -16777216
    const val SURFACE = -16053493
    const val SURFACE_PRESSED = -15132391
    const val HAIRLINE = -14935012

    /** The prompt's own panel, one step lighter than the rows it sits above. */
    const val PANEL = BACKGROUND

    /**
     * The selected choice's fill and outline. Translucent on purpose: the AMOLED pass rewrites
     * opaque dark constants, and a selected row must stay visible under it.
     */
    const val CHOICE_SELECTED = 536870911
    const val CHOICE_SELECTED_BORDER = 1728053247

    const val BG_WHITE = -1
    const val TEXT_ON_LIGHT = -15592942
    const val RIPPLE_DARK = 637534208

    const val TEXT_PRIMARY = -657931
    const val TEXT_SECONDARY = -6645094
    const val TEXT_WARNING = -18611
    const val TEXT_DISABLED = -10855846
    const val TEXT_DANGER = -44462

    const val BORDER_DANGER = 1442796114
    const val RIPPLE_ERROR = 1308578386

    const val ACCENT = -1
    const val TRACK_ON = -1
    const val TRACK_OFF = -14013910
    const val THUMB_ON = -16777216
    const val THUMB_OFF = -7697782

    /** A control that is still shown but cannot be changed (master switch off). */
    const val TRACK_DISABLED = -15329770
    const val THUMB_DISABLED = -12632257

    /** 4dp scale: 1..8 avoid invented sizes that never line up with each other. */
    const val SPACE_1 = 4
    const val SPACE_2 = 8
    const val SPACE_3 = 12
    const val SPACE_4 = 16
    const val SPACE_6 = 24
    const val SPACE_8 = 32
    const val SPACE_12 = 48

    const val SUBTITLE_SP = 14f
    const val SECTION_SP = 13f
    const val ROW_TITLE_SP = 18f
    const val ROW_SUMMARY_SP = 13f
    /** A control's own label: one step up from a row summary, one below a row title. */
    const val ACTION_SP = 16f
    /**
     * A dialog's title. It has to stay below the screen's own title, so raising this one raises
     * that one with it: 23 above 22 would have made a dialog louder than the page it covers.
     */
    const val PANEL_TITLE_SP = 23f
    const val PAGE_TITLE_SP = 24f

    /**
     * The corner radius of a dialog panel.
     */
    const val PANEL_RADIUS_DP = 32f

    /**
     * The corner radius of a button. A button is a capsule on purpose, and the value says so
     * instead of relying on a clamp: `GradientDrawable` limits a radius to half the height, so any
     * number at or above that draws the same shape. At the button's own height the capsule is the
     * intended look, while the panel around it keeps its {@link #PANEL_RADIUS_DP} corner.
     */
    const val ACTION_RADIUS_DP = 1000f

    /**
     * The width every dialog panel uses: a fixed cap on a wide window, a fraction of it on a narrow
     * one. All six dialogs share it because they were three different widths before (320dp for
     * most, 360dp for the prompt, 320dp plus 40dp for the flag editor), which a user sees as panels
     * that change size from one row to the next.
     */
    const val PANEL_WIDTH_DP = 360f
    const val PANEL_WIDTH_FRACTION = 0.9f

    /**
     * Vertical padding inside a button. The 4dp scale would offer 8 or 12, and neither was right:
     * 12 read taller than the panel's spacing wanted, 8 put the label too close to the edge. This
     * is the one value held outside the scale, and it is held here rather than in a view so a
     * future change reaches every button at once.
     */
    const val ACTION_PAD_V_DP = 12f

    @JvmStatic
    fun dp(context: Context, value: Float): Int {
        return Math.round(value * context.getResources().getDisplayMetrics().density)
    }

    @JvmStatic
    fun dp(context: Context, value: Int): Int {
        return dp(context, value.toFloat())
    }

    @JvmStatic
    fun dpFloat(context: Context, value: Float): Float {
        return TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value,
            context.getResources().getDisplayMetrics(),
        )
    }
}

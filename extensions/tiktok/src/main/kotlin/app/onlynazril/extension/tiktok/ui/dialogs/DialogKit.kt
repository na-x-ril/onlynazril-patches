package app.onlynazril.extension.tiktok.ui.dialogs

import android.app.Activity
import android.app.Dialog
import android.content.Context
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.view.Window
import android.view.WindowManager
import android.widget.LinearLayout

import app.onlynazril.extension.tiktok.ui.support.verticalLayout
import app.onlynazril.extension.tiktok.ui.theme.Tokens
import app.onlynazril.extension.tiktok.ui.theme.dp
import app.onlynazril.extension.tiktok.ui.theme.roundedShape

import kotlin.math.min

/** Shared panel frame, width and window setup for every dialog in the screen. */
internal object DialogKit {
    fun create(activity: Activity): Dialog {
        return Dialog(activity).apply {
            requestWindowFeature(Window.FEATURE_NO_TITLE)
        }
    }

    fun background(context: Context): Drawable {
        return roundedShape(
            Tokens.PANEL,
            context.dp(Tokens.PANEL_RADIUS_DP).toFloat(),
            context.dp(1),
            Tokens.HAIRLINE,
        )
    }

    fun column(activity: Activity): LinearLayout {
        return activity.verticalLayout().apply {
            setBackground(background(activity))
            val pad = activity.dp(Tokens.PANEL_PAD_DP)
            setPadding(pad, pad, pad, pad)
        }
    }

    fun width(activity: Activity): Int {
        val fractionWidth =
            (activity.resources.displayMetrics.widthPixels * Tokens.PANEL_WIDTH_FRACTION).toInt()
        return min(activity.dp(Tokens.PANEL_WIDTH_DP), fractionWidth)
    }

    fun configureWindow(dialog: Dialog, activity: Activity) {
        val window = dialog.getWindow() ?: return
        window.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        window.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
        val attributes = window.getAttributes()
        attributes.dimAmount = DIM_AMOUNT
        window.setAttributes(attributes)
        window.setLayout(width(activity), WindowManager.LayoutParams.WRAP_CONTENT)
    }

    fun show(dialog: Dialog, activity: Activity) {
        configureWindow(dialog, activity)
        dialog.show()
    }

    private const val DIM_AMOUNT = 0.6f
}

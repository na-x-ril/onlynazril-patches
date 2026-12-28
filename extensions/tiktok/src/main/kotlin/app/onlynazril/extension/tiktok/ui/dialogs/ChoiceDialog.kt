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
import android.view.Gravity
import android.view.View
import android.view.Window
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView

import app.onlynazril.extension.tiktok.internal.Activities
import app.onlynazril.extension.tiktok.ui.components.ActionView
import app.onlynazril.extension.tiktok.ui.components.CHECK_SIZE_DP
import app.onlynazril.extension.tiktok.ui.components.CheckView
import app.onlynazril.extension.tiktok.ui.support.dismissAction
import app.onlynazril.extension.tiktok.ui.theme.Fonts
import app.onlynazril.extension.tiktok.ui.theme.Tokens

/**
 * The dialog behind a choice row: one button per option, the current one marked, and Cancel.
 * <p>
 * Built on the screen's own palette for the same reason as the range and restart dialogs: a
 * theme brings its own corner radius, panel color and button chrome, and the app's theme decides
 * all three.
 */
object ChoiceDialog {
    interface OnChoiceListener {
        fun onChoice(index: Int)
    }

    @JvmStatic
    fun show(
        context: Context?,
        title: String?,
        hintText: String?,
        labels: Array<String>,
        selected: Int,
        save: OnChoiceListener,
    ) {
        val noDetails: Array<String>? = null
        show(context, title, hintText, labels, noDetails, selected, save)
    }

    /** `details`, when present, is one example line per label; it is never saved. */
    @JvmStatic
    fun show(
        context: Context?,
        title: String?,
        hintText: String?,
        labels: Array<String>,
        details: Array<String>?,
        selected: Int,
        save: OnChoiceListener,
    ) {
        val activity = Activities.of(context)
        if (activity == null || activity.isFinishing) return

        val dialog = Dialog(activity)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        dialog.setContentView(
            panel(activity, dialog, title, hintText, labels, details, selected, save),
        )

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
        hintText: String?,
        labels: Array<String>,
        details: Array<String>?,
        selected: Int,
        save: OnChoiceListener,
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

        if (hintText != null && hintText.length > 0) {
            val hint = TextView(activity)
            hint.setText(hintText)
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
        }

        var i = 0
        while (i < labels.size) {
            val index = i
            val option = LinearLayout(activity)
            option.setOrientation(LinearLayout.HORIZONTAL)
            option.setGravity(Gravity.CENTER_VERTICAL)
            option.setPadding(
                Tokens.dp(activity, Tokens.SPACE_4),
                Tokens.dp(activity, Tokens.SPACE_2),
                Tokens.dp(activity, Tokens.SPACE_4),
                Tokens.dp(activity, Tokens.SPACE_2),
            )
            option.setBackground(optionBackground(activity, i == selected))
            option.setClickable(true)
            option.setFocusable(true)
            option.setContentDescription(labels[i])
            option.setOnClickListener(object : View.OnClickListener {
                override fun onClick(view: View?) {
                    save.onChoice(index)
                    dialog.dismiss()
                }
            })

            val mark: View
            if (i == selected) {
                mark = CheckView(activity)
            } else {
                mark = View(activity)
                mark.setVisibility(View.INVISIBLE)
            }
            val markSize = Tokens.dp(activity, CHECK_SIZE_DP)
            val markParams = LinearLayout.LayoutParams(markSize, markSize)
            markParams.rightMargin = Tokens.dp(activity, Tokens.SPACE_2)
            option.addView(mark, markParams)

            val label = TextView(activity)
            label.setText(labels[i])
            label.setTextSize(Tokens.ACTION_SP)
            label.setTextColor(if (i == selected) Tokens.ACCENT else Tokens.TEXT_PRIMARY)
            label.setTypeface(Fonts.face(false))

            val detail = if (details != null && i < details.size) details[i] else null
            if (detail == null || detail.length == 0) {
                option.addView(
                    label,
                    LinearLayout.LayoutParams(
                        0,
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        1f,
                    ),
                )
            } else {
                val textColumn = LinearLayout(activity)
                textColumn.setOrientation(LinearLayout.VERTICAL)
                textColumn.addView(
                    label,
                    LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                    ),
                )
                val example = TextView(activity)
                example.setText(detail)
                example.setTextSize(Tokens.SUBTITLE_SP)
                example.setTextColor(Tokens.TEXT_SECONDARY)
                example.setTypeface(Fonts.face(false))
                textColumn.addView(
                    example,
                    LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                    ),
                )
                option.addView(
                    textColumn,
                    LinearLayout.LayoutParams(
                        0,
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        1f,
                    ),
                )
            }

            val params = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            )
            params.topMargin = Tokens.dp(activity, Tokens.SPACE_2)
            column.addView(option, params)
            i++
        }

        val fullRadius = Tokens.dp(activity, Tokens.ACTION_RADIUS_DP).toFloat()
        val cancel = ActionView(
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
        cancelBg.setStroke(Tokens.dp(activity, 1), Tokens.BORDER_DANGER)
        val cancelMask = GradientDrawable()
        cancelMask.setColor(Color.WHITE)
        cancelMask.setCornerRadius(fullRadius)
        cancel.setBackground(
            RippleDrawable(ColorStateList.valueOf(Tokens.RIPPLE_ERROR), cancelBg, cancelMask),
        )
        val cancelParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT,
        )
        cancelParams.topMargin = Tokens.dp(activity, Tokens.SPACE_12)
        column.addView(cancel, cancelParams)

        return column
    }

    /**
     * The selected row is filled and outlined in white, so the current choice reads at a glance
     * and not only from the mark. Both colors are translucent, which keeps them out of the AMOLED
     * pass's opaque dark constants.
     */
    private fun optionBackground(context: Context, selected: Boolean): Drawable {
        // The panel's radius: a choice row is a control inside the panel, and a capsule inside a
        // 24dp panel read as a different design.
        val radius = Tokens.dp(context, Tokens.ACTION_RADIUS_DP).toFloat()
        val shape = GradientDrawable()
        shape.setShape(GradientDrawable.RECTANGLE)
        shape.setCornerRadius(radius)
        shape.setColor(if (selected) Tokens.CHOICE_SELECTED else Tokens.SURFACE)
        shape.setStroke(
            Tokens.dp(context, 1),
            if (selected) Tokens.CHOICE_SELECTED_BORDER else Tokens.HAIRLINE,
        )
        val mask = GradientDrawable()
        mask.setShape(GradientDrawable.RECTANGLE)
        mask.setCornerRadius(radius)
        mask.setColor(Color.WHITE)
        return RippleDrawable(ColorStateList.valueOf(Tokens.SURFACE_PRESSED), shape, mask)
    }

    private fun panelBackground(context: Context): Drawable {
        val panel = GradientDrawable()
        panel.setShape(GradientDrawable.RECTANGLE)
        panel.setCornerRadius(Tokens.dp(context, Tokens.PANEL_RADIUS_DP).toFloat())
        panel.setColor(Tokens.PANEL)
        panel.setStroke(Tokens.dp(context, 1), Tokens.HAIRLINE)
        return panel
    }
}

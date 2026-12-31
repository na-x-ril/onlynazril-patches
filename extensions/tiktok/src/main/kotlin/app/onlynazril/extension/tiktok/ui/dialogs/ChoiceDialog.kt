package app.onlynazril.extension.tiktok.ui.dialogs

import android.app.Activity
import android.app.Dialog
import android.content.Context
import android.graphics.Color
import android.graphics.drawable.Drawable
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout

import app.onlynazril.extension.tiktok.internal.Activities
import app.onlynazril.extension.tiktok.ui.components.ActionView
import app.onlynazril.extension.tiktok.ui.components.CHECK_SIZE_DP
import app.onlynazril.extension.tiktok.ui.components.CheckView
import app.onlynazril.extension.tiktok.ui.support.horizontalLayout
import app.onlynazril.extension.tiktok.ui.support.linearParams
import app.onlynazril.extension.tiktok.ui.support.onClick
import app.onlynazril.extension.tiktok.ui.support.setPaddingDp
import app.onlynazril.extension.tiktok.ui.support.textView
import app.onlynazril.extension.tiktok.ui.support.verticalLayout
import app.onlynazril.extension.tiktok.ui.theme.Tokens
import app.onlynazril.extension.tiktok.ui.theme.dp
import app.onlynazril.extension.tiktok.ui.theme.rippleShape

/**
 * The dialog behind a choice row: one button per option, the current one marked, and Cancel.
 * <p>
 * Built on the screen's own palette for the same reason as the range and restart dialogs: a
 * theme brings its own corner radius, panel color and button chrome, and the app's theme decides
 * all three.
 */
object ChoiceDialog {
    fun interface OnChoiceListener {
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

        val dialog = DialogKit.create(activity)
        dialog.setContentView(
            panel(activity, dialog, title, hintText, labels, details, selected, save),
        )
        DialogKit.show(dialog, activity)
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
        val column = DialogKit.column(activity)

        column.addView(
            activity.textView(
                text = title,
                sizeSp = Tokens.PANEL_TITLE_SP,
                bold = true,
                gravity = Gravity.CENTER,
            ),
        )

        if (!hintText.isNullOrEmpty()) {
            column.addView(
                activity.textView(
                    text = hintText,
                    sizeSp = Tokens.SUBTITLE_SP,
                    color = Tokens.TEXT_SECONDARY,
                    gravity = Gravity.CENTER,
                ),
                activity.linearParams(
                    topDp = Tokens.SPACE_2,
                    bottomDp = Tokens.SPACE_4,
                ),
            )
        }

        var i = 0
        while (i < labels.size) {
            val index = i
            val option = activity.horizontalLayout(Gravity.CENTER_VERTICAL)
            option.setPaddingDp(Tokens.SPACE_4, Tokens.SPACE_2)
            option.setBackground(optionBackground(activity, i == selected))
            option.isClickable = true
            option.isFocusable = true
            option.contentDescription = labels[i]
            option.onClick {
                save.onChoice(index)
                dialog.dismiss()
            }

            val mark: View
            if (i == selected) {
                mark = CheckView(activity)
            } else {
                mark = View(activity)
                mark.visibility = View.INVISIBLE
            }
            val markSize = activity.dp(CHECK_SIZE_DP)
            option.addView(
                mark,
                LinearLayout.LayoutParams(markSize, markSize).apply {
                    rightMargin = activity.dp(Tokens.SPACE_2)
                },
            )

            val label = activity.textView(
                text = labels[i],
                color = if (i == selected) Tokens.ACCENT else Tokens.TEXT_PRIMARY,
            )

            val detail = if (details != null && i < details.size) details[i] else null
            if (detail.isNullOrEmpty()) {
                option.addView(label, activity.linearParams(width = 0, weight = 1f))
            } else {
                val textColumn = activity.verticalLayout()
                textColumn.addView(label, activity.linearParams())
                textColumn.addView(
                    activity.textView(
                        text = detail,
                        sizeSp = Tokens.SUBTITLE_SP,
                        color = Tokens.TEXT_SECONDARY,
                    ),
                    activity.linearParams(),
                )
                option.addView(textColumn, activity.linearParams(width = 0, weight = 1f))
            }

            column.addView(option, activity.linearParams(topDp = Tokens.SPACE_2))
            i++
        }

        val cancel = ActionView(
            activity,
            "Cancel",
            Color.TRANSPARENT,
            Tokens.TEXT_DANGER,
            { dialog.dismiss() },
            true,
        ).apply { useDangerOutline() }
        column.addView(cancel, activity.linearParams(topDp = Tokens.SPACE_12))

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
        return rippleShape(
            if (selected) Tokens.CHOICE_SELECTED else Tokens.SURFACE,
            context.dp(Tokens.ACTION_RADIUS_DP).toFloat(),
            Tokens.SURFACE_PRESSED,
            context.dp(1),
            if (selected) Tokens.CHOICE_SELECTED_BORDER else Tokens.HAIRLINE,
        )
    }
}

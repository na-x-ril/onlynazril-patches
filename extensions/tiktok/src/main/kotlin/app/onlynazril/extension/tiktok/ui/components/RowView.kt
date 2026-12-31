package app.onlynazril.extension.tiktok.ui.components

import android.content.Context
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView

import app.onlynazril.extension.tiktok.ui.support.linearParams
import app.onlynazril.extension.tiktok.ui.support.onClick
import app.onlynazril.extension.tiktok.ui.support.setPaddingDp
import app.onlynazril.extension.tiktok.ui.support.textView
import app.onlynazril.extension.tiktok.ui.support.verticalLayout
import app.onlynazril.extension.tiktok.ui.theme.Tokens
import app.onlynazril.extension.tiktok.ui.theme.dp
import app.onlynazril.extension.tiktok.ui.theme.flatRipple

/**
 * A settings row: title, optional summary, one trailing control. Flat by construction - the only
 * decoration is a press ripple, so rows read as one continuous surface instead of stacked cards.
 */
class RowView(
    context: Context,
    title: String?,
    summary: String?,
    trailing: View?,
) : LinearLayout(context) {
    private val titleView: TextView
    private val summaryView: TextView
    private val trailing: View? = trailing

    init {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        minimumHeight = context.dp(64f)
        setPaddingDp(Tokens.SPACE_4, Tokens.SPACE_3)
        setBackground(flatRipple(Tokens.SURFACE, Tokens.SURFACE_PRESSED))

        val textColumn = context.verticalLayout()
        titleView = context.textView(
            text = title,
            sizeSp = Tokens.ROW_TITLE_SP,
            bold = true,
        )
        textColumn.addView(titleView)
        summaryView = context.textView(
            text = summary,
            sizeSp = Tokens.ROW_SUMMARY_SP,
            color = Tokens.TEXT_SECONDARY,
        )
        textColumn.addView(
            summaryView,
            context.linearParams(
                width = LayoutParams.WRAP_CONTENT,
                topDp = Tokens.SPACE_1,
            ),
        )
        summaryView.visibility = if (!summary.isNullOrEmpty()) VISIBLE else GONE
        addView(textColumn, context.linearParams(width = 0, weight = 1f))

        val trailingView = trailing
        if (trailingView != null) {
            addView(
                trailingView,
                context.linearParams(
                    width = LayoutParams.WRAP_CONTENT,
                    leftDp = Tokens.SPACE_4,
                ),
            )
            // The whole row is the target: a tap anywhere does what the control on the right does.
            // A row with its own action replaces this listener when it is built.
            isClickable = true
            isFocusable = true
            onClick {
                if (trailingView.isEnabled) trailingView.performClick()
            }
        }
    }

    /** Rebinds a recycled row without rebuilding its child views. */
    fun bind(titleText: String?, summaryText: String?) {
        titleView.text = titleText
        if (!summaryText.isNullOrEmpty()) {
            summaryView.text = summaryText
            summaryView.visibility = VISIBLE
        } else {
            summaryView.text = ""
            summaryView.visibility = GONE
        }
    }

    /** The row's own title, for the search index. */
    fun title(): String = titleView.text.toString()

    /** The row's summary, or null when it has none. */
    fun summary(): String? {
        if (summaryView.visibility != VISIBLE) return null
        return summaryView.text.toString()
    }

    /**
     * Greys the row out and makes its control inert, without touching the control's own value:
     * a switch that is off with the master stays visibly on so it comes back the same way.
     * <p>
     * A trailing control built from several views is inert only if every one of
     * its views is, so a group's children are disabled with it.
     */
    fun setRowEnabled(enabled: Boolean) {
        isEnabled = enabled
        titleView.setTextColor(if (enabled) Tokens.TEXT_PRIMARY else Tokens.TEXT_DISABLED)
        summaryView.setTextColor(
            if (enabled) Tokens.TEXT_SECONDARY else Tokens.TEXT_DISABLED,
        )
        val trailingView = trailing
        if (trailingView != null) {
            trailingView.isEnabled = enabled
            if (trailingView is ViewGroup) {
                setDeepEnabled(trailingView, enabled)
            }
        }
    }

    /**
     * Caps the title at a fraction of the row's own width and lets the rest run
     * into an ellipsis, so a long name leaves the trailing control its room.
     */
    fun capTitleWidth(fraction: Float) {
        titleView.maxLines = 1
        titleView.ellipsize = TextUtils.TruncateAt.END
        addOnLayoutChangeListener(object : View.OnLayoutChangeListener {
            override fun onLayoutChange(
                v: View?,
                left: Int,
                top: Int,
                right: Int,
                bottom: Int,
                oldLeft: Int,
                oldTop: Int,
                oldRight: Int,
                oldBottom: Int,
            ) {
                val max = (width * fraction).toInt()
                if (max > 0 && titleView.maxWidth != max) {
                    titleView.maxWidth = max
                }
            }
        })
    }

    private fun setDeepEnabled(group: ViewGroup, enabled: Boolean) {
        var index = 0
        while (index < group.childCount) {
            val child = group.getChildAt(index)
            child.isEnabled = enabled
            if (child is ViewGroup) {
                setDeepEnabled(child, enabled)
            }
            index++
        }
    }
}

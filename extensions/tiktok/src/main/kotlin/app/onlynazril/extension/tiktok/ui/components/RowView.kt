@file:Suppress("PLATFORM_CLASS_MAPPED_TO_KOTLIN")

package app.onlynazril.extension.tiktok.ui.components

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.RippleDrawable
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import app.onlynazril.extension.tiktok.ui.theme.Fonts
import app.onlynazril.extension.tiktok.ui.theme.Tokens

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
        setOrientation(HORIZONTAL)
        setGravity(Gravity.CENTER_VERTICAL)
        setMinimumHeight(Tokens.dp(context, 64f))
        setPadding(
            Tokens.dp(context, Tokens.SPACE_4.toFloat()),
            Tokens.dp(context, Tokens.SPACE_3.toFloat()),
            Tokens.dp(context, Tokens.SPACE_4.toFloat()),
            Tokens.dp(context, Tokens.SPACE_3.toFloat()),
        )
        setBackground(ripple())

        val text = LinearLayout(context)
        text.setOrientation(VERTICAL)
        titleView = line(context, title, Tokens.ROW_TITLE_SP, Tokens.TEXT_PRIMARY, true)
        text.addView(titleView)
        summaryView = line(
            context,
            summary,
            Tokens.ROW_SUMMARY_SP,
            Tokens.TEXT_SECONDARY,
            false,
        )
        val summaryParams = LinearLayout.LayoutParams(
            LayoutParams.WRAP_CONTENT,
            LayoutParams.WRAP_CONTENT,
        )
        summaryParams.topMargin = Tokens.dp(context, Tokens.SPACE_1.toFloat())
        summaryView.setLayoutParams(summaryParams)
        if (summary != null && summary.length > 0) {
            summaryView.setVisibility(VISIBLE)
        } else {
            summaryView.setVisibility(GONE)
        }
        text.addView(summaryView)
        addView(text, LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))

        val trailingView = trailing
        if (trailingView != null) {
            val params = LinearLayout.LayoutParams(
                LayoutParams.WRAP_CONTENT,
                LayoutParams.WRAP_CONTENT,
            )
            params.leftMargin = Tokens.dp(context, Tokens.SPACE_4.toFloat())
            addView(trailingView, params)
            // The whole row is the target: a tap anywhere does what the control on the right does.
            // A row with its own action replaces this listener when it is built.
            setClickable(true)
            setFocusable(true)
            setOnClickListener(object : View.OnClickListener {
                override fun onClick(view: View?) {
                    if (trailingView.isEnabled) trailingView.performClick()
                }
            })
        }
    }

    /** Rebinds a recycled row without rebuilding its child views. */
    fun bind(titleText: String?, summaryText: String?) {
        titleView.setText(titleText)
        if (summaryText != null && summaryText.length > 0) {
            summaryView.setText(summaryText)
            summaryView.setVisibility(VISIBLE)
        } else {
            summaryView.setText("")
            summaryView.setVisibility(GONE)
        }
    }

    /** The row's own title, for the search index. */
    fun title(): String = titleView.getText().toString()

    /** The row's summary, or null when it has none. */
    fun summary(): String? {
        if (summaryView.visibility != VISIBLE) return null
        return summaryView.getText().toString()
    }

    /**
     * Greys the row out and makes its control inert, without touching the control's own value:
     * a switch that is off with the master stays visibly on so it comes back the same way.
     * <p>
     * A trailing control built from several views is inert only if every one of
     * its views is, so a group's children are disabled with it.
     */
    fun setRowEnabled(enabled: Boolean) {
        titleView.setTextColor(if (enabled) Tokens.TEXT_PRIMARY else Tokens.TEXT_DISABLED)
        summaryView.setTextColor(
            if (enabled) Tokens.TEXT_SECONDARY else Tokens.TEXT_DISABLED,
        )
        val trailingView = trailing
        if (trailingView != null) {
            trailingView.setEnabled(enabled)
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
        titleView.setMaxLines(1)
        titleView.setEllipsize(TextUtils.TruncateAt.END)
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
            child.setEnabled(enabled)
            if (child is ViewGroup) {
                setDeepEnabled(child, enabled)
            }
            index++
        }
    }

    private fun line(
        context: Context,
        text: String?,
        sizeSp: Float,
        color: Int,
        bold: Boolean,
    ): TextView {
        val view = TextView(context)
        view.setText(text)
        view.setTextSize(sizeSp)
        view.setTextColor(color)
        view.setTypeface(Fonts.face(bold))
        return view
    }

    private fun ripple(): Drawable {
        val content = ColorDrawable(Tokens.SURFACE)
        val mask = ColorDrawable(-1)
        return RippleDrawable(ColorStateList.valueOf(Tokens.SURFACE_PRESSED), content, mask)
    }
}

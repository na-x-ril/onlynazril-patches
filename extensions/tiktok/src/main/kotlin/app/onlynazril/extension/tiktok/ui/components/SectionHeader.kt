package app.onlynazril.extension.tiktok.ui.components

import android.content.Context
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView

import app.onlynazril.extension.tiktok.ui.support.horizontalLayout
import app.onlynazril.extension.tiktok.ui.support.linearParams
import app.onlynazril.extension.tiktok.ui.support.onClick
import app.onlynazril.extension.tiktok.ui.support.setPaddingDp
import app.onlynazril.extension.tiktok.ui.support.textView
import app.onlynazril.extension.tiktok.ui.theme.Tokens
import app.onlynazril.extension.tiktok.ui.theme.dp

/** Section headings used between groups of setting rows. */
internal object SectionHeader {
    fun create(context: Context, label: String): View {
        val view = label(context, label)
        view.setPaddingDp(Tokens.SPACE_4, Tokens.SPACE_6, Tokens.SPACE_4, 0)
        return view
    }

    /** The heading's own text, without the page padding: the bar around it supplies that. */
    fun label(context: Context, text: String): TextView {
        return context.textView(
            text = text.uppercase(),
            sizeSp = Tokens.SECTION_SP,
            color = Tokens.TEXT_SECONDARY,
        ).apply {
            letterSpacing = 0.14f
        }
    }

    /**
     * A section heading with the information mark at its trailing edge, for a section whose own
     * controls carry a warning too long to sit on the page: the mark opens the same dialog the top
     * bar does, so the warning is one tap away from the controls it describes and the page stays a
     * list of switches.
     */
    fun withInfo(
        context: Context,
        label: String,
        description: String,
        onInfo: () -> Unit,
    ): View {
        val bar = context.horizontalLayout(Gravity.CENTER_VERTICAL)
        // The same 16dp at the section heading's start, so the mark lines up with the rows below it
        // instead of sitting a few dp inside the edge.
        bar.setPaddingDp(Tokens.SPACE_4, Tokens.SPACE_6, Tokens.SPACE_4, 0)
        bar.addView(
            SectionHeader.label(context, label),
            context.linearParams(width = 0, weight = 1f),
        )

        val info = FrameLayout(context)
        info.isClickable = true
        info.isFocusable = true
        info.contentDescription = description
        info.onClick(onInfo)
        val icon = InfoIconView(context)
        val iconSize = context.dp(Tokens.SPACE_6)
        val iconParams = FrameLayout.LayoutParams(iconSize, iconSize)
        iconParams.gravity = Gravity.CENTER
        info.addView(icon, iconParams)
        val targetSize = context.dp(Tokens.SPACE_12)
        bar.addView(info, LinearLayout.LayoutParams(targetSize, targetSize))
        return bar
    }
}

@file:Suppress("PLATFORM_CLASS_MAPPED_TO_KOTLIN")

package app.onlynazril.extension.tiktok.ui.components

import android.content.Context
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView

import app.onlynazril.extension.tiktok.ui.support.upperAsciiText
import app.onlynazril.extension.tiktok.ui.theme.Fonts
import app.onlynazril.extension.tiktok.ui.theme.Tokens

/** Section headings used between groups of setting rows. */
internal object SectionHeader {
    fun create(context: Context, label: String): View {
        val view = label(context, label)
        view.setPadding(
            Tokens.dp(context, Tokens.SPACE_4),
            Tokens.dp(context, Tokens.SPACE_6),
            Tokens.dp(context, Tokens.SPACE_4),
            0,
        )
        return view
    }

    /** The heading's own text, without the page padding: the bar around it supplies that. */
    fun label(context: Context, text: String): TextView {
        val view = TextView(context)
        view.setText(upperAsciiText(text))
        view.setTextSize(Tokens.SECTION_SP)
        view.setLetterSpacing(0.14f)
        view.setTextColor(Tokens.TEXT_SECONDARY)
        view.setTypeface(Fonts.face(false))
        return view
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
        onInfo: Runnable,
    ): View {
        val bar = LinearLayout(context)
        bar.setOrientation(LinearLayout.HORIZONTAL)
        bar.setGravity(Gravity.CENTER_VERTICAL)
        // The same 16dp at the section heading's start, so the mark lines up with the rows below it
        // instead of sitting a few dp inside the edge.
        bar.setPadding(
            Tokens.dp(context, Tokens.SPACE_4),
            Tokens.dp(context, Tokens.SPACE_6),
            Tokens.dp(context, Tokens.SPACE_4),
            0,
        )
        bar.addView(
            SectionHeader.label(context, label),
            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f),
        )

        val info = FrameLayout(context)
        info.setClickable(true)
        info.setFocusable(true)
        info.setContentDescription(description)
        info.setOnClickListener(object : View.OnClickListener {
            override fun onClick(view: View?) {
                onInfo.run()
            }
        })
        val icon = InfoIconView(context)
        val iconParams = FrameLayout.LayoutParams(
            Tokens.dp(context, Tokens.SPACE_6),
            Tokens.dp(context, Tokens.SPACE_6),
        )
        iconParams.gravity = Gravity.CENTER
        info.addView(icon, iconParams)
        bar.addView(
            info,
            LinearLayout.LayoutParams(
                Tokens.dp(context, Tokens.SPACE_12),
                Tokens.dp(context, Tokens.SPACE_12),
            ),
        )
        return bar
    }
}

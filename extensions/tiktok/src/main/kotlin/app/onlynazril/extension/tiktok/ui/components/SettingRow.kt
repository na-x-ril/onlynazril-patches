@file:Suppress("PLATFORM_CLASS_MAPPED_TO_KOTLIN")

package app.onlynazril.extension.tiktok.ui.components

import android.content.Context
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView

import app.onlynazril.extension.tiktok.ui.theme.Fonts
import app.onlynazril.extension.tiktok.ui.theme.Tokens

/** Shared pieces around setting rows: hairlines, descriptions and toggles. */
internal object SettingRow {
    fun divider(context: Context): View {
        val view = View(context)
        view.setBackgroundColor(Tokens.HAIRLINE)

        val params = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            Math.max(1, Tokens.dp(context, 0.5f)),
        )
        params.leftMargin = Tokens.dp(context, Tokens.SPACE_4)
        params.rightMargin = Tokens.dp(context, Tokens.SPACE_4)
        view.setLayoutParams(params)
        return view
    }

    fun description(context: Context, text: String): TextView {
        val view = TextView(context)
        view.setText(text)
        view.setTextSize(Tokens.ROW_SUMMARY_SP)
        view.setTextColor(Tokens.TEXT_SECONDARY)
        view.setTypeface(Fonts.face(false))
        view.setLineSpacing(Tokens.dp(context, Tokens.SPACE_1).toFloat(), 1f)
        // Even on all four sides: the summary used to carry a larger gap under it than above, which
        // read as a stray blank line rather than as a margin.
        view.setPadding(
            Tokens.dp(context, Tokens.SPACE_4),
            Tokens.dp(context, Tokens.SPACE_2),
            Tokens.dp(context, Tokens.SPACE_4),
            Tokens.dp(context, Tokens.SPACE_2),
        )
        return view
    }

    fun toggle(
        context: Context,
        initial: Boolean,
        listener: ToggleView.OnCheckedChangeListener,
    ): ToggleView {
        val view = ToggleView(context)
        view.setChecked(initial)
        view.setOnCheckedChangeListener(listener)
        return view
    }
}

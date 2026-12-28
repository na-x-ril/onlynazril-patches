@file:Suppress("PLATFORM_CLASS_MAPPED_TO_KOTLIN")

package app.onlynazril.extension.tiktok.ui.components

import android.content.Context
import android.widget.TextView

import app.onlynazril.extension.tiktok.ui.theme.Fonts
import app.onlynazril.extension.tiktok.ui.theme.Tokens

/** The page's one-line summary: the first thing that scrolls, right under the bar. */
internal object PageHeader {
    fun create(context: Context, text: String): TextView {
        val view = TextView(context)
        view.setText(text)
        view.setTextSize(Tokens.SUBTITLE_SP)
        view.setTextColor(Tokens.TEXT_SECONDARY)
        view.setTypeface(Fonts.face(false))
        view.setPadding(
            Tokens.dp(context, Tokens.SPACE_4),
            Tokens.dp(context, Tokens.SPACE_1),
            Tokens.dp(context, Tokens.SPACE_4),
            0,
        )
        return view
    }
}

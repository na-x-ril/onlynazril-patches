@file:Suppress("PLATFORM_CLASS_MAPPED_TO_KOTLIN")

package app.onlynazril.extension.tiktok.ui.components

import android.content.Context
import android.widget.TextView

import app.onlynazril.extension.tiktok.ui.theme.Fonts
import app.onlynazril.extension.tiktok.ui.theme.Tokens

/** Loading, empty and hint text used as list rows or standalone page notes. */
internal object StateRow {
    fun create(context: Context, text: String): TextView {
        val view = TextView(context)
        view.setText(text)
        view.setTextSize(Tokens.SUBTITLE_SP)
        view.setTextColor(Tokens.TEXT_SECONDARY)
        view.setTypeface(Fonts.face(false))
        view.setPadding(
            Tokens.dp(context, Tokens.SPACE_4),
            Tokens.dp(context, Tokens.SPACE_3),
            Tokens.dp(context, Tokens.SPACE_4),
            Tokens.dp(context, Tokens.SPACE_3),
        )
        return view
    }
}

package app.onlynazril.extension.tiktok.ui.components

import android.content.Context
import android.widget.TextView

import app.onlynazril.extension.tiktok.ui.support.setPaddingDp
import app.onlynazril.extension.tiktok.ui.support.textView
import app.onlynazril.extension.tiktok.ui.theme.Tokens

/** Loading, empty and hint text used as list rows or standalone page notes. */
internal object StateRow {
    fun create(context: Context, text: String): TextView {
        return context.textView(
            text = text,
            sizeSp = Tokens.SUBTITLE_SP,
            color = Tokens.TEXT_SECONDARY,
        ).apply {
            setPaddingDp(Tokens.SPACE_4, Tokens.SPACE_3)
        }
    }
}

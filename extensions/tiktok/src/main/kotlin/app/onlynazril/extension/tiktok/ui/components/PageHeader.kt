package app.onlynazril.extension.tiktok.ui.components

import android.content.Context
import android.widget.TextView

import app.onlynazril.extension.tiktok.ui.support.setPaddingDp
import app.onlynazril.extension.tiktok.ui.support.textView
import app.onlynazril.extension.tiktok.ui.theme.Tokens

/** The page's one-line summary: the first thing that scrolls, right under the bar. */
internal object PageHeader {
    fun create(context: Context, text: String): TextView {
        return context.textView(
            text = text,
            sizeSp = Tokens.SUBTITLE_SP,
            color = Tokens.TEXT_SECONDARY,
        ).apply {
            setPaddingDp(Tokens.SPACE_4, Tokens.SPACE_1, Tokens.SPACE_4, 0)
        }
    }
}

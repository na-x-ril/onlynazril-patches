package app.onlynazril.extension.tiktok.ui.components

import android.content.Context
import android.view.View
import android.widget.TextView

import app.onlynazril.extension.tiktok.ui.support.linearParams
import app.onlynazril.extension.tiktok.ui.support.setPaddingDp
import app.onlynazril.extension.tiktok.ui.support.textView
import app.onlynazril.extension.tiktok.ui.theme.Tokens
import app.onlynazril.extension.tiktok.ui.theme.dp

import kotlin.math.max

/** Shared pieces around setting rows: hairlines, descriptions and toggles. */
internal object SettingRow {
    fun divider(context: Context): View {
        val view = View(context)
        view.setBackgroundColor(Tokens.HAIRLINE)
        view.layoutParams = context.linearParams(
            height = max(1, context.dp(0.5f)),
            leftDp = Tokens.SPACE_4,
            rightDp = Tokens.SPACE_4,
        )
        return view
    }

    fun description(context: Context, text: String): TextView {
        // Even on all four sides: the summary used to carry a larger gap under it than above, which
        // read as a stray blank line rather than as a margin.
        return context.textView(
            text = text,
            sizeSp = Tokens.ROW_SUMMARY_SP,
            color = Tokens.TEXT_SECONDARY,
        ).apply {
            setLineSpacing(context.dp(Tokens.SPACE_1).toFloat(), 1f)
            setPaddingDp(Tokens.SPACE_4, Tokens.SPACE_2)
        }
    }

    fun toggle(
        context: Context,
        initial: Boolean,
        listener: (Boolean) -> Unit,
    ): ToggleView {
        val view = toggle(context, listener)
        view.setChecked(initial)
        return view
    }

    fun toggle(context: Context, listener: (Boolean) -> Unit): ToggleView {
        val view = ToggleView(context)
        view.setOnCheckedChangeListener { checked -> listener(checked) }
        return view
    }
}

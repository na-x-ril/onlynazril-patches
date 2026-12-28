@file:Suppress("PLATFORM_CLASS_MAPPED_TO_KOTLIN")

package app.onlynazril.extension.tiktok.ui.components

import android.content.Context
import android.widget.LinearLayout

import app.onlynazril.extension.tiktok.ui.theme.Tokens

/** Compact selectable pill used by filter rows. */
internal object PillChip {
    fun create(
        context: Context,
        label: String,
        onSelected: Runnable,
    ): ActionView {
        return ActionView(
            context,
            label,
            Tokens.SURFACE,
            Tokens.TEXT_SECONDARY,
            onSelected,
        )
    }

    fun rowParams(context: Context): LinearLayout.LayoutParams {
        val params = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.WRAP_CONTENT,
        )
        params.rightMargin = Tokens.dp(context, Tokens.SPACE_2)
        return params
    }
}

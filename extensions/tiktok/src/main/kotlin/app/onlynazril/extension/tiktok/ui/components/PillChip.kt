package app.onlynazril.extension.tiktok.ui.components

import android.content.Context
import android.widget.LinearLayout

import app.onlynazril.extension.tiktok.ui.support.linearParams
import app.onlynazril.extension.tiktok.ui.theme.Tokens

/** Compact selectable pill used by filter rows. */
internal object PillChip {
    fun create(
        context: Context,
        label: String,
        onSelected: () -> Unit,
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
        return context.linearParams(
            width = LinearLayout.LayoutParams.WRAP_CONTENT,
            rightDp = Tokens.SPACE_2,
        )
    }
}

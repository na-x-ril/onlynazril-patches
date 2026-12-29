package app.onlynazril.extension.tiktok.ui.shell

import android.content.Context
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.ScrollView

import app.onlynazril.extension.tiktok.ui.components.ArrowView
import app.onlynazril.extension.tiktok.ui.components.InfoIconView
import app.onlynazril.extension.tiktok.ui.components.SearchIconView
import app.onlynazril.extension.tiktok.ui.support.horizontalLayout
import app.onlynazril.extension.tiktok.ui.support.iconButton
import app.onlynazril.extension.tiktok.ui.support.iconButtonParams
import app.onlynazril.extension.tiktok.ui.support.linearParams
import app.onlynazril.extension.tiktok.ui.support.setPaddingDp
import app.onlynazril.extension.tiktok.ui.support.textView
import app.onlynazril.extension.tiktok.ui.support.verticalLayout
import app.onlynazril.extension.tiktok.ui.theme.Tokens
import app.onlynazril.extension.tiktok.ui.theme.dp

/** A page's root (bar + scroll), the scroll itself, and the content inside it. */
class Page internal constructor(
    val root: LinearLayout,
    val scroll: View,
    val content: LinearLayout,
)

/** Builds the shared page shell: top bar above a scroll or recycled-list body. */
internal object PageScaffold {
    fun page(context: Context, bar: View): Page {
        val root = context.verticalLayout()
        root.setBackgroundColor(Tokens.BACKGROUND)
        root.addView(bar, context.linearParams())

        val scroll = ScrollView(context)
        scroll.isFillViewport = true
        scroll.setBackgroundColor(Tokens.BACKGROUND)
        scroll.overScrollMode = View.OVER_SCROLL_IF_CONTENT_SCROLLS
        root.addView(scroll, context.linearParams(height = 0, weight = 1f))

        val content = context.verticalLayout()
        content.setBackgroundColor(Tokens.BACKGROUND)
        content.setPaddingDp(0, 0, 0, Tokens.SPACE_8)
        scroll.addView(
            content,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
            ),
        )
        return Page(root, scroll, content)
    }

    /** Builds a page whose body is a recycled list, with the same linear header above it. */
    fun pageWithList(context: Context, bar: View): Page {
        val root = context.verticalLayout()
        root.setBackgroundColor(Tokens.BACKGROUND)
        root.addView(bar, context.linearParams())
        val list = ListView(context)
        list.overScrollMode = View.OVER_SCROLL_IF_CONTENT_SCROLLS
        root.addView(list, context.linearParams(height = 0, weight = 1f))
        val header = context.verticalLayout()
        header.setBackgroundColor(Tokens.BACKGROUND)
        list.addHeaderView(header, null, false)
        return Page(root, list, header)
    }

    fun params(): FrameLayout.LayoutParams {
        return FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.MATCH_PARENT,
        )
    }

    /** Shared top bar. The arrow goes back, or closes the screen on the root page. */
    fun topBar(
        context: Context,
        titleText: String,
        root: Boolean,
        search: Boolean,
        onBack: () -> Unit,
        onDisclaimer: (() -> Unit)?,
        onSearch: (() -> Unit)?,
    ): LinearLayout {
        val bar = context.horizontalLayout(Gravity.CENTER_VERTICAL)
        bar.minimumHeight = context.dp(Tokens.SPACE_12)
        bar.setPaddingDp(
            Tokens.SPACE_4,
            0,
            if (search) Tokens.SPACE_2 else Tokens.SPACE_4,
            0,
        )

        val back = context.iconButton(
            description = if (root) "Close Tweaks" else "Back to category list",
            onClick = onBack,
            iconGravity = Gravity.START or Gravity.CENTER_VERTICAL,
        ) { ArrowView(context) }
        bar.addView(back, context.iconButtonParams())

        val title = context.textView(
            text = titleText,
            sizeSp = Tokens.PAGE_TITLE_SP,
            bold = true,
        ).apply {
            isSingleLine = true
            ellipsize = TextUtils.TruncateAt.END
            includeFontPadding = false
        }
        bar.addView(title, context.linearParams(width = 0, weight = 1f))

        if (search) {
            val info = context.iconButton(
                description = "About these patches and their warnings",
                onClick = { onDisclaimer?.invoke() },
            ) { InfoIconView(context) }
            bar.addView(info, context.iconButtonParams())

            val button = context.iconButton(
                description = "Search settings",
                onClick = { onSearch?.invoke() },
            ) { SearchIconView(context) }
            bar.addView(button, context.iconButtonParams())
        }
        return bar
    }
}

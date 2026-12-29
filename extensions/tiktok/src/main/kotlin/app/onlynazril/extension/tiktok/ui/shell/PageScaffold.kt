@file:Suppress("PLATFORM_CLASS_MAPPED_TO_KOTLIN")

package app.onlynazril.extension.tiktok.ui.shell

import android.content.Context
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.ScrollView
import android.widget.TextView

import app.onlynazril.extension.tiktok.ui.components.ArrowView
import app.onlynazril.extension.tiktok.ui.components.InfoIconView
import app.onlynazril.extension.tiktok.ui.components.SearchIconView
import app.onlynazril.extension.tiktok.ui.theme.Fonts
import app.onlynazril.extension.tiktok.ui.theme.Tokens

/** A page's root (bar + scroll), the scroll itself, and the content inside it. */
class Page internal constructor(
    val root: LinearLayout,
    val scroll: View,
    val content: LinearLayout,
)

/** Builds the shared page shell: top bar above a scroll or recycled-list body. */
internal object PageScaffold {
    fun page(context: Context, bar: View): Page {
        val root = LinearLayout(context)
        root.setOrientation(LinearLayout.VERTICAL)
        root.setBackgroundColor(Tokens.BACKGROUND)
        root.addView(
            bar,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ),
        )

        val scroll = ScrollView(context)
        scroll.setFillViewport(true)
        scroll.setBackgroundColor(Tokens.BACKGROUND)
        scroll.setOverScrollMode(View.OVER_SCROLL_IF_CONTENT_SCROLLS)
        root.addView(
            scroll,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                0,
                1f,
            ),
        )

        val content = LinearLayout(context)
        content.setOrientation(LinearLayout.VERTICAL)
        content.setBackgroundColor(Tokens.BACKGROUND)
        content.setPadding(0, 0, 0, Tokens.dp(context, Tokens.SPACE_8))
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
        val root = LinearLayout(context)
        root.setOrientation(LinearLayout.VERTICAL)
        root.setBackgroundColor(Tokens.BACKGROUND)
        root.addView(
            bar,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ),
        )
        val list = ListView(context)
        list.setOverScrollMode(View.OVER_SCROLL_IF_CONTENT_SCROLLS)
        root.addView(
            list,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                0,
                1f,
            ),
        )
        val header = LinearLayout(context)
        header.setOrientation(LinearLayout.VERTICAL)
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
        onBack: Runnable,
        onDisclaimer: Runnable?,
        onSearch: Runnable?,
    ): LinearLayout {
        val bar = LinearLayout(context)
        bar.setOrientation(LinearLayout.HORIZONTAL)
        bar.setGravity(Gravity.CENTER_VERTICAL)
        bar.setMinimumHeight(Tokens.dp(context, Tokens.SPACE_12))
        bar.setPadding(
            Tokens.dp(context, Tokens.SPACE_4),
            0,
            Tokens.dp(context, if (search) Tokens.SPACE_2 else Tokens.SPACE_4),
            0,
        )

        val back = FrameLayout(context)
        back.setClickable(true)
        back.setFocusable(true)
        back.setContentDescription(if (root) "Close Tweaks" else "Back to category list")
        back.setOnClickListener(object : View.OnClickListener {
            override fun onClick(view: View?) {
                onBack.run()
            }
        })
        bar.addView(
            back,
            LinearLayout.LayoutParams(
                Tokens.dp(context, Tokens.SPACE_12),
                Tokens.dp(context, Tokens.SPACE_12),
            ),
        )

        val arrow = ArrowView(context)
        val arrowParams = FrameLayout.LayoutParams(
            Tokens.dp(context, Tokens.SPACE_6),
            Tokens.dp(context, Tokens.SPACE_6),
        )
        arrowParams.gravity = Gravity.START or Gravity.CENTER_VERTICAL
        back.addView(arrow, arrowParams)

        val title = TextView(context)
        title.setText(titleText)
        title.setTextSize(Tokens.PAGE_TITLE_SP)
        title.setTypeface(Fonts.face(true))
        title.setTextColor(Tokens.TEXT_PRIMARY)
        title.setSingleLine(true)
        title.setEllipsize(TextUtils.TruncateAt.END)
        title.setIncludeFontPadding(false)
        bar.addView(
            title,
            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f),
        )

        if (search) {
            val info = FrameLayout(context)
            info.setClickable(true)
            info.setFocusable(true)
            info.setContentDescription("About these patches and their warnings")
            info.setOnClickListener(object : View.OnClickListener {
                override fun onClick(view: View?) {
                    if (onDisclaimer != null) onDisclaimer.run()
                }
            })
            val infoIcon = InfoIconView(context)
            val infoIconParams = FrameLayout.LayoutParams(
                Tokens.dp(context, Tokens.SPACE_6),
                Tokens.dp(context, Tokens.SPACE_6),
            )
            infoIconParams.gravity = Gravity.CENTER
            info.addView(infoIcon, infoIconParams)
            bar.addView(
                info,
                LinearLayout.LayoutParams(
                    Tokens.dp(context, Tokens.SPACE_12),
                    Tokens.dp(context, Tokens.SPACE_12),
                ),
            )

            val button = FrameLayout(context)
            button.setClickable(true)
            button.setFocusable(true)
            button.setContentDescription("Search settings")
            button.setOnClickListener(object : View.OnClickListener {
                override fun onClick(view: View?) {
                    if (onSearch != null) onSearch.run()
                }
            })
            val icon = SearchIconView(context)
            val iconParams = FrameLayout.LayoutParams(
                Tokens.dp(context, Tokens.SPACE_6),
                Tokens.dp(context, Tokens.SPACE_6),
            )
            iconParams.gravity = Gravity.CENTER
            button.addView(icon, iconParams)
            bar.addView(
                button,
                LinearLayout.LayoutParams(
                    Tokens.dp(context, Tokens.SPACE_12),
                    Tokens.dp(context, Tokens.SPACE_12),
                ),
            )
        }
        return bar
    }
}

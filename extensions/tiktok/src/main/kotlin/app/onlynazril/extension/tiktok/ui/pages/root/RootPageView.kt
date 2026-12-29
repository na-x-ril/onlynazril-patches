@file:Suppress("PLATFORM_CLASS_MAPPED_TO_KOTLIN")

package app.onlynazril.extension.tiktok.ui.pages.root

import android.content.Context
import android.view.View
import android.widget.LinearLayout

import app.onlynazril.extension.tiktok.ui.components.ChevronView
import app.onlynazril.extension.tiktok.ui.components.PageHeader
import app.onlynazril.extension.tiktok.ui.components.RowView
import app.onlynazril.extension.tiktok.ui.components.SettingRow
import app.onlynazril.extension.tiktok.ui.pages.support.StateSink
import app.onlynazril.extension.tiktok.ui.support.Category
import app.onlynazril.extension.tiktok.ui.support.CategoryInfo
import app.onlynazril.extension.tiktok.ui.theme.Tokens

internal interface RootListener {
    fun openCategory(category: CategoryInfo)
}

private class RowBinding(val row: RowView, val title: String) {
    private var boundSummary: String? = null

    fun bind(summary: String) {
        val previous = boundSummary
        if (previous != null && previous.equals(summary)) return
        row.bind(title, summary)
        boundSummary = summary
    }
}

/** Builds the root category rows once and binds only summaries that changed. */
internal class RootPageView(
    private val context: Context,
    private val content: LinearLayout,
    private val listener: RootListener,
) : StateSink<RootUiState> {
    private val feed = binding(Category.FEED)
    private val contentRow = binding(Category.CONTENT)
    private val privacy = binding(Category.PRIVACY)
    private val download = binding(Category.DOWNLOAD)
    private val misc = binding(Category.MISC)
    private val about = binding(Category.ABOUT)

    init {
        content.addView(
            PageHeader.create(context, "Choose a group. Every change is saved as you make it."),
        )
        val firstParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT,
        )
        firstParams.topMargin = Tokens.dp(context, Tokens.SPACE_3)
        content.addView(feed.row, firstParams)
        addDividerAnd(contentRow.row)
        addDividerAnd(privacy.row)
        addDividerAnd(download.row)
        addDividerAnd(misc.row)
        content.addView(SettingRow.divider(context))
        content.addView(about.row)
    }

    private fun addDividerAnd(row: View) {
        content.addView(SettingRow.divider(context))
        content.addView(row)
    }

    private fun binding(category: CategoryInfo): RowBinding {
        val row = RowView(
            context,
            category.title,
            category.summary,
            ChevronView(context),
        )
        row.setOnClickListener(object : View.OnClickListener {
            override fun onClick(view: View?) {
                listener.openCategory(category)
            }
        })
        return RowBinding(row, category.title)
    }

    override fun render(state: RootUiState) {
        feed.bind(state.feedSummary)
        contentRow.bind(state.contentSummary)
        privacy.bind(state.privacySummary)
        download.bind(state.downloadSummary)
        misc.bind(state.miscSummary)
        about.bind(state.aboutSummary)
    }
}

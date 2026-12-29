@file:Suppress("PLATFORM_CLASS_MAPPED_TO_KOTLIN")

package app.onlynazril.extension.tiktok.ui

import android.content.Context
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.ScrollView

import app.onlynazril.extension.tiktok.internal.Activities
import app.onlynazril.extension.tiktok.internal.Debug
import app.onlynazril.extension.tiktok.ui.pages.about.AboutController
import app.onlynazril.extension.tiktok.ui.pages.about.AboutPageView
import app.onlynazril.extension.tiktok.ui.pages.content.ContentController
import app.onlynazril.extension.tiktok.ui.pages.content.ContentPageView
import app.onlynazril.extension.tiktok.ui.pages.download.DownloadController
import app.onlynazril.extension.tiktok.ui.pages.download.DownloadPageView
import app.onlynazril.extension.tiktok.ui.pages.feed.FeedController
import app.onlynazril.extension.tiktok.ui.pages.feed.FeedHost
import app.onlynazril.extension.tiktok.ui.pages.feed.FeedPageView
import app.onlynazril.extension.tiktok.ui.pages.flags.FlagsPageController
import app.onlynazril.extension.tiktok.ui.pages.misc.MISC_RATE_LABELS
import app.onlynazril.extension.tiktok.ui.pages.misc.MiscController
import app.onlynazril.extension.tiktok.ui.pages.misc.MiscHost
import app.onlynazril.extension.tiktok.ui.pages.misc.MiscPageView
import app.onlynazril.extension.tiktok.ui.pages.misc.miscRateIndex
import app.onlynazril.extension.tiktok.ui.pages.privacy.PrivacyController
import app.onlynazril.extension.tiktok.ui.pages.privacy.PrivacyPageView
import app.onlynazril.extension.tiktok.ui.pages.search.SearchController
import app.onlynazril.extension.tiktok.ui.pages.search.SearchEntry
import app.onlynazril.extension.tiktok.ui.pages.search.SearchPageView
import app.onlynazril.extension.tiktok.ui.pages.search.SearchResultListener
import app.onlynazril.extension.tiktok.ui.shell.Page
import app.onlynazril.extension.tiktok.ui.shell.PageScaffold
import app.onlynazril.extension.tiktok.ui.shell.PageSession
import app.onlynazril.extension.tiktok.ui.shell.TweaksShell
import app.onlynazril.extension.tiktok.settings.CaptchaSettings
import app.onlynazril.extension.tiktok.settings.DownloadSettings
import app.onlynazril.extension.tiktok.settings.RefreshRateSettings
import app.onlynazril.extension.tiktok.settings.flushSeen as flushSeenFlags
import app.onlynazril.extension.tiktok.ui.components.ChevronView
import app.onlynazril.extension.tiktok.ui.components.PageHeader
import app.onlynazril.extension.tiktok.ui.components.RowView
import app.onlynazril.extension.tiktok.ui.components.SettingRow
import app.onlynazril.extension.tiktok.ui.components.Shimmer
import app.onlynazril.extension.tiktok.ui.dialogs.Prompt
import app.onlynazril.extension.tiktok.ui.support.CATEGORY_ABOUT
import app.onlynazril.extension.tiktok.ui.support.CATEGORY_CONTENT
import app.onlynazril.extension.tiktok.ui.support.CATEGORY_DOWNLOAD
import app.onlynazril.extension.tiktok.ui.support.CATEGORY_FEED
import app.onlynazril.extension.tiktok.ui.support.CATEGORY_MISC
import app.onlynazril.extension.tiktok.ui.support.CATEGORY_PRIVACY
import app.onlynazril.extension.tiktok.ui.theme.Tokens

private class CategoryInfo(val title: String, val summary: String)

private object Category {
    @JvmField val FEED = CategoryInfo(CATEGORY_FEED, "Handle, region, post time, feed filters and pause search.")
    @JvmField val CONTENT = CategoryInfo(CATEGORY_CONTENT, "Comment copy, custom font and profile background.")
    @JvmField val PRIVACY = CategoryInfo(CATEGORY_PRIVACY, "The risk-control CAPTCHA puzzle.")
    @JvmField val DOWNLOAD = CategoryInfo(CATEGORY_DOWNLOAD, "Watermark, share sheets and quality.")
    @JvmField val MISC = CategoryInfo(CATEGORY_MISC, "More tweaks, display refresh rate, feature flags and the settings backup.")
    @JvmField val ABOUT = CategoryInfo(CATEGORY_ABOUT, "Build, diagnostics and restart.")
    @JvmField val ALL: Array<CategoryInfo> = arrayOf(FEED, CONTENT, PRIVACY, DOWNLOAD, MISC, ABOUT)
}

private const val PAGE_KEY_ROOT = "root"
private const val PAGE_KEY_SEARCH = "search"
private const val PAGE_KEY_FLAGS = "flags"

/**
 * Tweaks screen: a root category list and one full page per category.
 * <p>
 * Each page is one unit: its top bar, arrow and content slide together, while only the rows
 * scroll. {@link #goBack()} returns to the root before the activity handles back.
 */
class TweaksScreen(context: Context) : TweaksShell(context) {
    private var current: CategoryInfo? = null
    /** The flag picker is a leaf page under Misc, so back returns to Misc rather than to the root. */
    private var flagsPage = false
    private var activePage: PageSession? = null
    private var searching = false

    init {
        showRoot(false)
    }

    override fun onDetachedFromWindow() {
        closeActivePage()
        super.onDetachedFromWindow()
    }

    private fun closeActivePage() {
        val page = activePage
        activePage = null
        if (page != null) page.close()
    }

    /** Returns one page; false when the root is already showing. */
    override fun goBack(): Boolean {
        if (isTransitioning()) return true
        if (flagsPage) {
            showCategory(Category.MISC, null, false)
            return true
        }
        if (current == null && !searching) return false
        showRoot(true)
        return true
    }

    private fun showRoot(animateBack: Boolean) {
        if (isTransitioning()) return
        current = null
        flagsPage = false
        closeActivePage()
        searching = false
        val page = PageScaffold.page(context, topBar("Tweaks", true, true))
        page.content.addView(PageHeader.create(context, "Choose a group. Every change is saved as you make it."))

        val first = categoryRow(Category.FEED, feedSummary())
        val firstParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT,
        )
        firstParams.topMargin = Tokens.dp(context, Tokens.SPACE_3)
        page.content.addView(first, firstParams)
        page.content.addView(SettingRow.divider(context))
        page.content.addView(categoryRow(Category.CONTENT, Category.CONTENT.summary))
        page.content.addView(SettingRow.divider(context))
        page.content.addView(categoryRow(Category.PRIVACY, privacySummary()))
        page.content.addView(SettingRow.divider(context))
        page.content.addView(categoryRow(Category.DOWNLOAD, downloadSummary()))
        page.content.addView(SettingRow.divider(context))
        page.content.addView(categoryRow(Category.MISC, miscSummary()))
        page.content.addView(SettingRow.divider(context))
        page.content.addView(categoryRow(Category.ABOUT, Category.ABOUT.summary))
        show(page, !animateBack, PAGE_KEY_ROOT, null)
    }

    private fun showCategory(category: CategoryInfo) {
        showCategory(category, null)
    }

    private fun showCategory(category: CategoryInfo, highlight: String?) {
        showCategory(category, highlight, true)
    }

    private fun showCategory(category: CategoryInfo, highlight: String?, forward: Boolean) {
        if (isTransitioning()) return
        current = category
        flagsPage = false
        searching = false
        closeActivePage()
        val page = PageScaffold.page(context, topBar(category.title, false, false))
        page.content.addView(PageHeader.create(context, category.summary))
        activePage = addCategoryContent(page.content, category)
        show(page, forward, "category:" + category.title, null)
        if (highlight != null && forward) {
            page.root.post(object : Runnable {
                override fun run() {
                    reveal(page, highlight)
                }
            })
        }
    }

    /** Scrolls the named row into view and runs one shimmer across it. */
    private fun reveal(page: Page, title: String) {
        try {
            val row = findRow(page.content, title)
            if (row == null) return
            var top = 0
            var walk: View? = row
            while (walk != null && walk !== page.content) {
                top += walk.getTop()
                val parent = walk.parent
                walk = if (parent is View) parent else null
            }
            val scroll = page.scroll as? ScrollView ?: return
            scroll.smoothScrollTo(0, Math.max(0, top - Tokens.dp(context, Tokens.SPACE_12)))
            Shimmer.play(row)
        } catch (t: Throwable) {
            Debug.print("search: could not reveal '" + title + "': " + t)
        }
    }

    private fun findRow(group: ViewGroup, title: String): RowView? {
        var index = 0
        while (index < group.getChildCount()) {
            val child = group.getChildAt(index)
            if (child is RowView && title.equals(child.title())) {
                return child
            }
            if (child is ViewGroup) {
                val found = findRow(child, title)
                if (found != null) return found
            }
            index++
        }
        return null
    }

    private fun addCategoryContent(content: LinearLayout, category: CategoryInfo): PageSession? {
        if (category === Category.FEED) {
            return buildFeedPage(content)
        } else if (category === Category.CONTENT) {
            return buildContentPage(content)
        } else if (category === Category.PRIVACY) {
            return buildPrivacyPage(content)
        } else if (category === Category.DOWNLOAD) {
            return buildDownloadPage(content)
        } else if (category === Category.MISC) {
            return buildMiscPage(content)
        } else if (category === Category.ABOUT) {
            return buildAboutPage(content)
        }
        return null
    }

    /** Opens the recycled settings search page; a build failure falls back to the root. */
    private fun showSearch() {
        try {
            openSearch()
        } catch (t: Throwable) {
            // A search screen that cannot be built must not take the app down with it.
            searching = false
            Debug.print("search: could not open: " + t)
            showRoot(true)
        }
    }

    private fun openSearch() {
        if (searching || isTransitioning()) return
        closeActivePage()
        current = null
        flagsPage = false
        searching = true
        val page = PageScaffold.pageWithList(context, topBar("Search", false, false))
        val list = page.scroll as? ListView
        if (list == null) {
            searching = false
            showRoot(true)
            return
        }
        val controller = SearchController(context)
        val view = SearchPageView(
            context,
            page.content,
            list,
            controller,
            object : SearchResultListener {
                override fun onSearchResultClicked(entry: SearchEntry) {
                    val category = categoryForTitle(entry.category)
                    if (category != null) showCategory(category, entry.title)
                }
            },
        )
        controller.attach(view)
        view.render(controller.snapshot())
        activePage = controller
        show(
            page,
            true,
            PAGE_KEY_SEARCH,
            object : Runnable {
                override fun run() {
                    controller.start()
                    view.focusField()
                }
            },
        )
    }

    private fun categoryForTitle(title: String): CategoryInfo? {
        if (CATEGORY_FEED.equals(title)) return Category.FEED
        if (CATEGORY_CONTENT.equals(title)) return Category.CONTENT
        if (CATEGORY_PRIVACY.equals(title)) return Category.PRIVACY
        if (CATEGORY_DOWNLOAD.equals(title)) return Category.DOWNLOAD
        if (CATEGORY_MISC.equals(title)) return Category.MISC
        if (CATEGORY_ABOUT.equals(title)) return Category.ABOUT
        return null
    }

    private fun finishScreen() {
        val activity = Activities.of(context)
        if (activity != null) activity.finish()
    }

    /**
     * What the app bar's information mark says. The whole warning in one place, so a page can carry
     * a short line and still point at the detail: a filter that removes most of a page, what the app
     * does about it, and what to turn off when media stops loading.
     */
    private fun showDisclaimer() {
        Prompt.inform(
            context,
            "Before you change anything",
            "These patches hook TikTok's own code, so use them at your own risk. A filter can "
                + "remove more than intended, and the app then answers with its own error "
                + "or stops loading media.\n\n"
                + "Feed filter ranges are the one setting that does this most often. A page "
                + "filtered down to nothing is left empty, which TikTok shows as "
                + "\"Something went wrong\" or \"No more results\". With views at 1,000,000 "
                + "or more, 5 of 24 pages emptied on a test device, and only 39 of 98 videos "
                + "in a sample were above 100,000 views.\n\n"
                + "What to do: use a milder range, or turn both ranges off. Handles, "
                + "regions, dates and the other switches do not depend on them.\n\n"
                + "If images or stickers stop loading, turn the two ranges off and restart "
                + "TikTok. If the feed still misbehaves, switch the Feed filter section off "
                + "as well.\n\n"
                + "Every switch is reversible. A restart is needed for the changes to take "
                + "effect, and the app behaves as it shipped once they are off.",
        )
    }

    /** Shared top bar wired to this screen's navigation, search and disclaimer actions. */
    private fun topBar(
        titleText: String,
        root: Boolean,
        search: Boolean,
        onBack: Runnable? = null,
    ): LinearLayout {
        val back = onBack ?: object : Runnable {
            override fun run() {
                if (root) finishScreen() else showRoot(true)
            }
        }
        return PageScaffold.topBar(
            context,
            titleText,
            root,
            search,
            back,
            object : Runnable {
                override fun run() {
                    showDisclaimer()
                }
            },
            object : Runnable {
                override fun run() {
                    showSearch()
                }
            },
        )
    }

    private fun categoryRow(category: CategoryInfo, summary: String): View {
        val row = RowView(context, category.title, summary, chevron())
        row.setOnClickListener(object : View.OnClickListener {
            override fun onClick(view: View?) {
                showCategory(category)
            }
        })
        return row
    }

    private fun chevron(): View = ChevronView(context)

    private fun buildFeedPage(content: LinearLayout): FeedController {
        val controller = FeedController(
            context,
            object : FeedHost {
                override fun showFeedFilterInfo() {
                    showDisclaimer()
                }
            },
        )
        val state = controller.snapshot()
        val view = FeedPageView(context, content)
        view.build(controller, state)
        controller.attach(view)
        controller.start()
        return controller
    }

    private fun buildContentPage(content: LinearLayout): ContentController {
        val view = ContentPageView(context, content)
        val controller = ContentController(context)
        view.build(controller)
        controller.attach(view)
        controller.start()
        return controller
    }

    private fun buildMiscPage(content: LinearLayout): MiscController {
        val controller = MiscController(
            context,
            object : MiscHost {
                override fun openFlags() {
                    showFlags()
                }

                override fun settingsReset() {
                    showRoot(false)
                }
            },
        )
        val state = controller.snapshot()
        val view = MiscPageView(context, content)
        view.build(controller, state)
        controller.attach(view)
        controller.start()
        return controller
    }

    private fun buildDownloadPage(content: LinearLayout): DownloadController {
        val view = DownloadPageView(context, content)
        val controller = DownloadController(context)
        view.build(controller)
        controller.attach(view)
        controller.start()
        return controller
    }

    private fun buildPrivacyPage(content: LinearLayout): PrivacyController {
        val view = PrivacyPageView(context, content)
        val controller = PrivacyController(context)
        view.build(controller)
        controller.attach(view)
        controller.start()
        return controller
    }

    private fun buildAboutPage(content: LinearLayout): AboutController {
        val view = AboutPageView(context, content)
        val controller = AboutController(context)
        view.build(controller)
        controller.attach(view)
        controller.start()
        return controller
    }

    private fun feedSummary(): String = Category.FEED.summary

    private fun privacySummary(): String {
        return if (CaptchaSettings.isEnabled(context)) "CAPTCHA hidden." else "CAPTCHA shown."
    }

    private fun downloadSummary(): String {
        return if (DownloadSettings.isEnabled(context)) {
            "On. Watermark, share sheets and quality."
        } else {
            "Off. Nothing is downloaded unless the share sheet asks for it."
        }
    }

    private fun miscSummary(): String {
        return "Refresh rate: " +
            MISC_RATE_LABELS[miscRateIndex(RefreshRateSettings.fps(context))]
    }

    /**
     * The imported fonts, one row each, the one in use named in
     * its summary. Tapping a row picks that face, rebuilds the
     * list, and asks for the restart the text already on screen
     * needs. A name runs at most seven tenths of the row's width,
     * so a long one cannot push the trailing controls out of view.
     * Each row carries its own way out, and the bottom of the list
     * carries the way out of all of it.
     */
    /** What a font row carries on its right: the way out of the list for this one font. */
    /** The bottom of the list: the way out of every imported font at once. */
    /**
     * The system's document picker, filtered to font files. The
     * picked file's answer comes back through the hooked
     * activity result, not through a callback here.
     */
    /** The flag picker: every flag TikTok asked for, with its override. */
    private fun showFlags() {
        if (isTransitioning()) return
        current = Category.MISC
        flagsPage = true
        searching = false
        flushSeenFlags(context)
        closeActivePage()

        val bar = topBar(
            "Feature flags",
            false,
            false,
            object : Runnable {
                // The arrow goes back to the group that opened this page, not to the category list.
                override fun run() {
                    showCategory(Category.MISC, null, false)
                }
            },
        )
        val page = PageScaffold.pageWithList(context, bar)
        val list = page.scroll as? ListView
        if (list == null) {
            flagsPage = false
            showCategory(Category.MISC, null, false)
            return
        }
        val controller = FlagsPageController(context, page.content, list)
        activePage = controller
        // The header is already built; async data work waits until the transition finishes.
        show(
            page,
            true,
            PAGE_KEY_FLAGS,
            object : Runnable {
                override fun run() {
                    controller.start()
                }
            },
        )
    }

}

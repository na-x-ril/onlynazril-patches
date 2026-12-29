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
import app.onlynazril.extension.tiktok.ui.components.ChevronView
import app.onlynazril.extension.tiktok.ui.components.PageHeader
import app.onlynazril.extension.tiktok.ui.components.RowView
import app.onlynazril.extension.tiktok.ui.components.SettingRow
import app.onlynazril.extension.tiktok.ui.components.Shimmer
import app.onlynazril.extension.tiktok.ui.dialogs.Prompt
import app.onlynazril.extension.tiktok.ui.navigation.CategoryRoute
import app.onlynazril.extension.tiktok.ui.navigation.FlagsRoute
import app.onlynazril.extension.tiktok.ui.navigation.NavEntry
import app.onlynazril.extension.tiktok.ui.navigation.NavHost
import app.onlynazril.extension.tiktok.ui.navigation.NavRoute
import app.onlynazril.extension.tiktok.ui.navigation.RootRoute
import app.onlynazril.extension.tiktok.ui.navigation.SearchRoute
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
import app.onlynazril.extension.tiktok.ui.support.CATEGORY_ABOUT
import app.onlynazril.extension.tiktok.ui.support.CATEGORY_CONTENT
import app.onlynazril.extension.tiktok.ui.support.CATEGORY_DOWNLOAD
import app.onlynazril.extension.tiktok.ui.support.CATEGORY_FEED
import app.onlynazril.extension.tiktok.ui.support.CATEGORY_MISC
import app.onlynazril.extension.tiktok.ui.support.CATEGORY_PRIVACY
import app.onlynazril.extension.tiktok.ui.support.Category
import app.onlynazril.extension.tiktok.ui.support.CategoryInfo
import app.onlynazril.extension.tiktok.ui.theme.Tokens
import app.onlynazril.extension.tiktok.settings.CaptchaSettings
import app.onlynazril.extension.tiktok.settings.DownloadSettings
import app.onlynazril.extension.tiktok.settings.RefreshRateSettings
import app.onlynazril.extension.tiktok.settings.flushSeen as flushSeenFlags

/**
 * Tweaks screen: a root category list and one full page per category, all held by a typed
 * backstack. Each page keeps its view and state while covered, so returning restores it.
 */
internal class TweaksScreen(context: Context) : NavHost(context) {
    init {
        navigate(RootRoute(), true, true)
    }

    /** Returns one page; false when the root is already showing. */
    fun goBack(): Boolean = popBack()

    override fun createEntry(id: Long, route: NavRoute): NavEntry? {
        if (route is RootRoute) return buildRootEntry(id, route)
        if (route is SearchRoute) return buildSearchEntry(id, route)
        if (route is CategoryRoute) return buildCategoryEntry(id, route)
        if (route is FlagsRoute) return buildFlagsEntry(id, route)
        return null
    }

    private fun buildRootEntry(id: Long, route: NavRoute): NavEntry {
        val page = PageScaffold.page(context, topBar("Tweaks", true, true))
        page.content.addView(
            PageHeader.create(context, "Choose a group. Every change is saved as you make it."),
        )

        val feedRow = categoryRow(Category.FEED, feedSummary())
        val firstParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT,
        )
        firstParams.topMargin = Tokens.dp(context, Tokens.SPACE_3)
        page.content.addView(feedRow, firstParams)
        page.content.addView(SettingRow.divider(context))
        val contentRow = categoryRow(Category.CONTENT, Category.CONTENT.summary)
        page.content.addView(contentRow)
        page.content.addView(SettingRow.divider(context))
        val privacyRow = categoryRow(Category.PRIVACY, privacySummary())
        page.content.addView(privacyRow)
        page.content.addView(SettingRow.divider(context))
        val downloadRow = categoryRow(Category.DOWNLOAD, downloadSummary())
        page.content.addView(downloadRow)
        page.content.addView(SettingRow.divider(context))
        val miscRow = categoryRow(Category.MISC, miscSummary())
        page.content.addView(miscRow)
        page.content.addView(SettingRow.divider(context))
        val aboutRow = categoryRow(Category.ABOUT, Category.ABOUT.summary)
        page.content.addView(aboutRow)

        val refresh = object : Runnable {
            override fun run() {
                feedRow.bind(Category.FEED.title, feedSummary())
                contentRow.bind(Category.CONTENT.title, Category.CONTENT.summary)
                privacyRow.bind(Category.PRIVACY.title, privacySummary())
                downloadRow.bind(Category.DOWNLOAD.title, downloadSummary())
                miscRow.bind(Category.MISC.title, miscSummary())
                aboutRow.bind(Category.ABOUT.title, Category.ABOUT.summary)
            }
        }
        return NavEntry(id, route, page, null, null, refresh)
    }

    private fun buildCategoryEntry(id: Long, route: CategoryRoute): NavEntry? {
        val category = route.category
        val page = PageScaffold.page(context, topBar(category.title, false, false))
        page.content.addView(PageHeader.create(context, category.summary))
        val session = addCategoryContent(page.content, category)
        val highlight = route.highlight
        var started: Runnable? = null
        if (highlight != null) {
            val target = highlight
            started = object : Runnable {
                override fun run() {
                    page.root.post(object : Runnable {
                        override fun run() {
                            reveal(page, target)
                        }
                    })
                }
            }
        }
        return NavEntry(id, route, page, session, started, null)
    }

    private fun buildSearchEntry(id: Long, route: SearchRoute): NavEntry? {
        try {
            val page = PageScaffold.pageWithList(context, topBar("Search", false, false))
            val list = page.scroll as? ListView
            if (list == null) return null
            val controller = SearchController(context)
            val view = SearchPageView(
                context,
                page.content,
                list,
                controller,
                object : SearchResultListener {
                    override fun onSearchResultClicked(entry: SearchEntry) {
                        val category = categoryForTitle(entry.category)
                        if (category != null) {
                            navigate(CategoryRoute(category, entry.title), true, false)
                        }
                    }
                },
            )
            controller.attach(view)
            view.render(controller.snapshot())
            val onStarted = object : Runnable {
                override fun run() {
                    view.focusField()
                }
            }
            val onResumed = object : Runnable {
                override fun run() {
                    view.restoreScroll()
                }
            }
            return NavEntry(id, route, page, controller, onStarted, onResumed)
        } catch (t: Throwable) {
            // A search screen that cannot be built must not take the app down with it.
            Debug.print("search: could not open: " + t)
            return null
        }
    }

    private fun buildFlagsEntry(id: Long, route: FlagsRoute): NavEntry? {
        flushSeenFlags(context)
        val page = PageScaffold.pageWithList(
            context,
            topBar("Feature flags", false, false),
        )
        val list = page.scroll as? ListView
        if (list == null) return null
        val controller = FlagsPageController(context, page.content, list)
        return NavEntry(id, route, page, controller, null, null)
    }

    private fun showCategory(category: CategoryInfo) {
        navigate(CategoryRoute(category, null), true, false)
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
        if (!navigate(SearchRoute(), true, false)) {
            Debug.print("search: could not open")
            navigate(RootRoute(), true, true)
        }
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
    ): LinearLayout {
        return PageScaffold.topBar(
            context,
            titleText,
            root,
            search,
            object : Runnable {
                override fun run() {
                    if (root) {
                        finishScreen()
                    } else {
                        popBack()
                    }
                }
            },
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

    private fun categoryRow(category: CategoryInfo, summary: String): RowView {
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
        val view = FeedPageView(context, content)
        view.build(controller, controller.snapshot())
        controller.attach(view)
        view.render(controller.snapshot())
        return controller
    }

    private fun buildContentPage(content: LinearLayout): ContentController {
        val view = ContentPageView(context, content)
        val controller = ContentController(context)
        view.build(controller)
        controller.attach(view)
        view.render(controller.snapshot())
        return controller
    }

    private fun buildMiscPage(content: LinearLayout): MiscController {
        val controller = MiscController(
            context,
            object : MiscHost {
                override fun openFlags() {
                    navigate(FlagsRoute(), true, false)
                }

                override fun settingsReset() {
                    navigate(RootRoute(), true, true)
                }
            },
        )
        val view = MiscPageView(context, content)
        view.build(controller, controller.snapshot())
        controller.attach(view)
        view.render(controller.snapshot())
        return controller
    }

    private fun buildDownloadPage(content: LinearLayout): DownloadController {
        val view = DownloadPageView(context, content)
        val controller = DownloadController(context)
        view.build(controller)
        controller.attach(view)
        view.render(controller.snapshot())
        return controller
    }

    private fun buildPrivacyPage(content: LinearLayout): PrivacyController {
        val view = PrivacyPageView(context, content)
        val controller = PrivacyController(context)
        view.build(controller)
        controller.attach(view)
        view.render(controller.snapshot())
        return controller
    }

    private fun buildAboutPage(content: LinearLayout): AboutController {
        val view = AboutPageView(context, content)
        val controller = AboutController(context)
        view.build(controller)
        controller.attach(view)
        view.render(controller.snapshot())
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
}

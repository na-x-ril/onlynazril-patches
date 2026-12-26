@file:Suppress("PLATFORM_CLASS_MAPPED_TO_KOTLIN")

package app.onlynazril.extension.tiktok.ui

import android.R
import android.animation.TimeInterpolator
import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.os.Handler
import android.os.Looper
import android.text.Editable
import android.text.TextUtils
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.ViewTreeObserver
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

import java.io.File
import java.util.ArrayList
import java.util.Collections
import java.util.Comparator
import java.util.Locale
import java.util.Map
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.Future

import app.onlynazril.extension.tiktok.AppLocale
import app.onlynazril.extension.tiktok.CountryName
import app.onlynazril.extension.tiktok.KeepScreenBridge
import app.onlynazril.extension.tiktok.REQUEST_PICK_FONT
import app.onlynazril.extension.tiktok.Surfaces
import app.onlynazril.extension.tiktok.feedfilter.FeedFilterStats
import app.onlynazril.extension.tiktok.internal.Activities
import app.onlynazril.extension.tiktok.internal.Debug
import app.onlynazril.extension.tiktok.internal.RestartPrompt
import app.onlynazril.extension.tiktok.playback.ResumePlayback
import app.onlynazril.extension.tiktok.refreshrate.RefreshRate
import app.onlynazril.extension.tiktok.settings.AlwaysShowSeekBarSettings
import app.onlynazril.extension.tiktok.settings.CaptchaSettings
import app.onlynazril.extension.tiktok.settings.CommentCopySettings
import app.onlynazril.extension.tiktok.settings.CommentTranslateSettings
import app.onlynazril.extension.tiktok.settings.ContactsSettings
import app.onlynazril.extension.tiktok.settings.DebugSettings
import app.onlynazril.extension.tiktok.settings.DownloadSettings
import app.onlynazril.extension.tiktok.settings.FeedFilterSettings
import app.onlynazril.extension.tiktok.settings.FeedSearchSettings
import app.onlynazril.extension.tiktok.settings.HandleSettings
import app.onlynazril.extension.tiktok.settings.HoldTweaksSettings
import app.onlynazril.extension.tiktok.settings.KeepScreenSettings
import app.onlynazril.extension.tiktok.settings.PauseImageSearchSettings
import app.onlynazril.extension.tiktok.settings.PostDateFormat
import app.onlynazril.extension.tiktok.settings.ProfileBgSettings
import app.onlynazril.extension.tiktok.settings.RefreshRateSettings
import app.onlynazril.extension.tiktok.settings.ResumePlaybackSettings
import app.onlynazril.extension.tiktok.settings.SettingsBackup
import app.onlynazril.extension.tiktok.settings.SettingsReset
import app.onlynazril.extension.tiktok.settings.SpeedOnlySettings
import app.onlynazril.extension.tiktok.settings.ZoomOutSettings
import app.onlynazril.extension.tiktok.settings.clearFonts as clearFontFiles
import app.onlynazril.extension.tiktok.settings.clearOverrides as clearAllFlagOverrides
import app.onlynazril.extension.tiktok.settings.deleteFont as deleteFontFile
import app.onlynazril.extension.tiktok.settings.flushSeen as flushSeenFlags
import app.onlynazril.extension.tiktok.settings.isEnabled as fontEnabled
import app.onlynazril.extension.tiktok.settings.list as fontNames
import app.onlynazril.extension.tiktok.settings.overrideCount as flagOverrideCount
import app.onlynazril.extension.tiktok.settings.overrides as overrideFlags
import app.onlynazril.extension.tiktok.settings.refresh as refreshFonts
import app.onlynazril.extension.tiktok.settings.removeOverride as removeFlagOverride
import app.onlynazril.extension.tiktok.settings.select as selectFont
import app.onlynazril.extension.tiktok.settings.selected as fontSelected
import app.onlynazril.extension.tiktok.settings.seen as seenFlags
import app.onlynazril.extension.tiktok.settings.seenCount as seenFlagCount
import app.onlynazril.extension.tiktok.settings.setEnabled as setFontEnabled
import app.onlynazril.extension.tiktok.settings.setOverride as setFlagOverride
import app.onlynazril.extension.tiktok.settings.split as splitFlag

private class CategoryInfo(val title: String, val summary: String)

private object Category {
    @JvmField val FEED = CategoryInfo("Feed", "Handle, region, post time, feed filters and pause search.")
    @JvmField val CONTENT = CategoryInfo("Content & appearance", "Comment copy, custom font and profile background.")
    @JvmField val PRIVACY = CategoryInfo("Privacy", "The risk-control CAPTCHA puzzle.")
    @JvmField val DOWNLOAD = CategoryInfo("Download", "Watermark, share sheets and quality.")
    @JvmField val MISC = CategoryInfo("Misc", "More tweaks, display refresh rate, feature flags and the settings backup.")
    @JvmField val ABOUT = CategoryInfo("About", "Build, diagnostics and restart.")
    @JvmField val ALL: Array<CategoryInfo> = arrayOf(FEED, CONTENT, PRIVACY, DOWNLOAD, MISC, ABOUT)
}

/** {surface id, title, summary} for the surface rows. */
private val SURFACE_ROWS: Array<Array<String>> = arrayOf(
    arrayOf(Surfaces.FEED, "Feed videos", "The author line, the region and the post time in the feed."),
    arrayOf(Surfaces.COMMENTS, "Comments", "Comment authors and their region."),
)

private val RATE_LABELS: Array<String> = arrayOf("Default", "60 fps", "90 fps", "120 fps")

private val REGION_MODES: Array<String> = arrayOf("Off", "Code", "Name")

private val HOLD_TARGET_LABELS: Array<String> = arrayOf("Home tab", "Profile tab")

private val ZOOM_POSITION_LABELS: Array<String> =
    arrayOf("TikTok default", "Top", "Center", "Bottom")

/**
 * Dialog indexes follow [ZOOM_POSITION_LABELS], while the stored values keep the original
 * Top/Center/Bottom/TikTok-order numbers so existing preferences stay valid.
 */
private val ZOOM_POSITION_VALUES: IntArray = intArrayOf(
    ZoomOutSettings.POSITION_TIKTOK_DEFAULT,
    ZoomOutSettings.POSITION_TOP,
    ZoomOutSettings.POSITION_CENTER,
    ZoomOutSettings.POSITION_BOTTOM,
)

private fun zoomPositionIndex(value: Int): Int {
    var index = 0
    while (index < ZOOM_POSITION_VALUES.size) {
        if (ZOOM_POSITION_VALUES[index] == value) return index
        index++
    }
    return 0
}

/** A search never needs more rows than the screen holds; the cap keeps a bad query cheap. */
private const val MAX_SEARCH_ROWS = 80

/** Search rows added before yielding a frame, so a broad query does not stall the transition. */
private const val SEARCH_CHUNK = 10

/** One render per pause in typing, not one per keystroke. */
private const val SEARCH_DEBOUNCE_MS = 200L

/** Higher score first; earlier original order breaks ties. */
private fun compareRanked(leftScore: Int, leftOrder: Int, rightScore: Int, rightOrder: Int): Int {
    if (leftScore != rightScore) return if (leftScore > rightScore) -1 else 1
    if (leftOrder != rightOrder) return if (leftOrder < rightOrder) -1 else 1
    return 0
}

/** How far the outgoing page trails the incoming one. */
private const val PARALLAX_FACTOR = 0.25f

/** Page easing: easeOutQuint with a stronger settle at the end. */
private val PAGE_EASE: TimeInterpolator = object : TimeInterpolator {
    override fun getInterpolation(t: Float): Float {
        return if (t >= 1f) {
            1f
        } else {
            ((1 - Math.pow(2.0, -7.0 * t)) / (1 - Math.pow(2.0, -7.0))).toFloat()
        }
    }
}

private const val PAGE_KEY_ROOT = "root"
private const val PAGE_KEY_SEARCH = "search"
private const val PAGE_KEY_FLAGS = "flags"

/** Flag rows a fill adds before yielding a frame. */
private const val FLAG_CHUNK = 10
/** Rows one pull of the infinite list adds; the rest follow as the page is scrolled. */
private const val FLAG_PAGE = 40

/** Matches and sorts flag queries away from the UI thread; results return through the main handler. */
private val FLAG_WORKER: ExecutorService = Executors.newSingleThreadExecutor { runnable ->
    val thread = Thread(runnable, "tiktokhandle-flag-search")
    thread.isDaemon = true
    thread
}

private fun flagSummary(type: String, appValue: String, override: String?): String {
    return FlagDialog.typeName(type) + " \u00b7 default " +
        appValue +
        (if (override != null) " \u00b7 override " + override else "")
}

/**
 * Tweaks screen: a root category list and one full page per category.
 * <p>
 * Each page is one unit: its top bar, arrow and content slide together, while only the rows
 * scroll. {@link #goBack()} returns to the root before the activity handles back.
 */
class TweaksScreen(context: Context) : FrameLayout(context) {
    private val PAGE_ANIMATION_MS =
        getResources().getInteger(R.integer.config_shortAnimTime) + 40

    private val host: FrameLayout
    private val searchHandler = Handler(Looper.getMainLooper())
    private var current: CategoryInfo? = null
    /** The flag picker is a leaf page under Misc, so back returns to Misc rather than to the root. */
    private var flagsPage = false
    /** Bumped on every render and page change, so a fill queued for an older list stops. */
    private var flagGeneration = 0
    private var flagEntriesCache: List<FlagEntry>? = null
    private var flagSearchTask: Future<*>? = null
    private var flagMatches: List<FlagEntry>? = null
    private var flagResults: LinearLayout? = null
    private var flagQuery = ""
    /** Empty for every type, otherwise a type code such as "b", "i", "j", "f", "d", "s" or "o". */
    private var flagType = ""
    private var flagShown = 0
    private var flagLoading = false
    private var flagFooter: TextView? = null
    /** Shown only while an override exists, so it follows the list it clears. */
    private var flagResetRow: View? = null
    private var currentView: View? = null
    private var currentScroll: ScrollView? = null
    private var currentKey = PAGE_KEY_ROOT
    private val scrollPositions = HashMap<String, Int>()
    private var transitioning = false
    private var searching = false
    private var pendingSearch: Runnable? = null
    /** Bumped on every search render and page change, so a queued row fill stops. */
    private var searchGeneration = 0

    init {
        setBackgroundColor(Tokens.BACKGROUND)

        host = FrameLayout(context)
        host.setBackgroundColor(Tokens.BACKGROUND)
        addView(
            host,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT,
            ),
        )

        showRoot(false)
    }

    override fun onDetachedFromWindow() {
        cancelPendingSearch()
        super.onDetachedFromWindow()
    }

    /** Returns one page; false when the root is already showing. */
    fun goBack(): Boolean {
        if (flagsPage) {
            showCategory(Category.MISC, null, false)
            return true
        }
        if (current == null && !searching) return false
        showRoot(true)
        return true
    }

    private fun showRoot(animateBack: Boolean) {
        current = null
        flagsPage = false
        flagGeneration++
        flagResults = null
        flagResetRow = null
        searching = false
        searchGeneration++
        cancelPendingSearch()
        val page = page(topBar("Tweaks", true, true))
        page.content.addView(pageIntro("Choose a group. Every change is saved as you make it."))

        val first = categoryRow(Category.FEED, feedSummary())
        val firstParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT,
        )
        firstParams.topMargin = Tokens.dp(context, Tokens.SPACE_3)
        page.content.addView(first, firstParams)
        page.content.addView(divider(context))
        page.content.addView(categoryRow(Category.CONTENT, Category.CONTENT.summary))
        page.content.addView(divider(context))
        page.content.addView(categoryRow(Category.PRIVACY, privacySummary()))
        page.content.addView(divider(context))
        page.content.addView(categoryRow(Category.DOWNLOAD, downloadSummary()))
        page.content.addView(divider(context))
        page.content.addView(categoryRow(Category.MISC, miscSummary()))
        page.content.addView(divider(context))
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
        current = category
        flagsPage = false
        flagGeneration++
        flagResults = null
        flagResetRow = null
        searching = false
        searchGeneration++
        cancelPendingSearch()
        val page = page(topBar(category.title, false, false))
        page.content.addView(pageIntro(category.summary))
        addCategoryContent(page.content, category)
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
            page.scroll.smoothScrollTo(0, Math.max(0, top - Tokens.dp(context, Tokens.SPACE_12)))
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

    private fun addCategoryContent(content: LinearLayout, category: CategoryInfo) {
        if (category === Category.FEED) {
            addFeed(content)
        } else if (category === Category.CONTENT) {
            addContent(content)
        } else if (category === Category.PRIVACY) {
            addPrivacy(content)
        } else if (category === Category.DOWNLOAD) {
            addDownload(content)
        } else if (category === Category.MISC) {
            addMisc(content)
        } else if (category === Category.ABOUT) {
            addAbout(content)
        }
    }

    /** Search results built from the real rows, filtered as the field changes. */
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
        if (searching) return
        searching = true
        val page = page(topBar("Search", false, false))
        page.content.addView(
            pageIntro("Find a row by its name or what it does. Hold a row to open its group."),
        )

        val field = searchField()
        val fieldParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            Tokens.dp(context, 44),
        )
        fieldParams.setMargins(
            Tokens.dp(context, Tokens.SPACE_4),
            Tokens.dp(context, Tokens.SPACE_2),
            Tokens.dp(context, Tokens.SPACE_4),
            Tokens.dp(context, Tokens.SPACE_1),
        )
        page.content.addView(field, fieldParams)

        val results = LinearLayout(context)
        results.setOrientation(LinearLayout.VERTICAL)
        page.content.addView(results)

        val hits = buildHits()
        val outerField = field
        val outerHits = hits
        field.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}

            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}

            override fun afterTextChanged(s: Editable?) {
                cancelPendingSearch()
                val query = if (s == null) "" else s.toString()
                val job = object : Runnable {
                    override fun run() {
                        renderHits(results, outerHits, query)
                    }
                }
                pendingSearch = job
                searchHandler.postDelayed(job, SEARCH_DEBOUNCE_MS)
            }
        })
        renderHits(results, hits, "")
        show(page, true, PAGE_KEY_SEARCH, null)

        field.post(object : Runnable {
            override fun run() {
                outerField.requestFocus()
                val keyboard = context.getSystemService(Context.INPUT_METHOD_SERVICE)
                    as? InputMethodManager
                if (keyboard != null) {
                    keyboard.showSoftInput(outerField, InputMethodManager.SHOW_IMPLICIT)
                }
            }
        })
    }

    private fun cancelPendingSearch() {
        val pending = pendingSearch ?: return
        searchHandler.removeCallbacks(pending)
        pendingSearch = null
    }

    private fun searchField(): EditText {
        return TextField.create(context)
            .hint("Search settings")
            .imeOptions(EditorInfo.IME_ACTION_SEARCH)
            .horizontalPaddingDp(Tokens.SPACE_4)
            .alignStart()
            .build()
    }

    /**
     * Lays every group out once, in a detached container, and keeps the real rows. The same views
     * the pages build are moved into the result list, so a setting is changed right there instead
     * of in a copy of itself.
     */
    private fun buildHits(): List<RowHit> {
        val hits = ArrayList<RowHit>()
        var categoryIndex = 0
        while (categoryIndex < Category.ALL.size) {
            val category = Category.ALL[categoryIndex]
            categoryIndex++
            val scratch = LinearLayout(context)
            scratch.setOrientation(LinearLayout.VERTICAL)
            addCategoryContent(scratch, category)
            collectHits(scratch, category, hits)
        }
        return hits
    }

    private fun collectHits(group: ViewGroup, category: CategoryInfo, out: MutableList<RowHit>) {
        var index = 0
        while (index < group.getChildCount()) {
            val child = group.getChildAt(index)
            if (child is RowView) {
                val title = child.title()
                if (title.length > 0) out.add(RowHit(category, title, child.summary(), child))
            } else if (child is ViewGroup) {
                collectHits(child, category, out)
            }
            index++
        }
    }

    private fun renderHits(results: LinearLayout, hits: List<RowHit>, query: String) {
        try {
            renderHitsUnsafe(results, hits, query)
        } catch (t: Throwable) {
            Debug.print("search: could not render results: " + t)
        }
    }

    private fun renderHitsUnsafe(results: LinearLayout, hits: List<RowHit>, query: String) {
        val generation = ++searchGeneration
        results.removeAllViews()
        val needle = FuzzySearch.normalizeQuery(query)
        if (needle.length == 0) {
            results.addView(searchNote("Type a name, or a word from a description."))
            return
        }
        val ranked = ArrayList<ScoredRowHit>()
        var index = 0
        while (index < hits.size) {
            val hit = hits.get(index)
            val score = hit.score(needle)
            if (score >= 0) ranked.add(ScoredRowHit(hit, score, index))
            index++
        }
        Collections.sort(ranked, object : Comparator<ScoredRowHit> {
            override fun compare(left: ScoredRowHit, right: ScoredRowHit): Int {
                return compareRanked(left.score, left.order, right.score, right.order)
            }
        })
        if (ranked.isEmpty()) {
            results.addView(searchNote("No setting matches \"" + trimText(query) + "\"."))
            return
        }
        val limit = Math.min(ranked.size, MAX_SEARCH_ROWS)
        fillSearchHits(results, ranked, generation, 0, limit)
    }

    private fun fillSearchHits(
        results: LinearLayout,
        ranked: List<ScoredRowHit>,
        generation: Int,
        from: Int,
        end: Int,
    ) {
        if (generation != searchGeneration) return
        val next = Math.min(from + SEARCH_CHUNK, end)
        var index = from
        while (index < next) {
            val hit = ranked.get(index).hit
            hit.row.setOnLongClickListener(object : View.OnLongClickListener {
                override fun onLongClick(view: View?): Boolean {
                    showCategory(hit.category, hit.title)
                    return true
                }
            })
            // A row still lives in the scratch container it was built in, or in a nested group
            // there; a view can only have one parent, so it is detached before it is reused.
            val parent = hit.row.parent
            if (parent is ViewGroup) parent.removeView(hit.row)
            results.addView(hit.row)
            results.addView(divider(context))
            index++
        }
        if (next < end) {
            results.postOnAnimation(object : Runnable {
                override fun run() {
                    fillSearchHits(results, ranked, generation, next, end)
                }
            })
        }
    }

    private fun searchNote(text: String): TextView {
        val view = TextView(context)
        view.setText(text)
        view.setTextSize(Tokens.SUBTITLE_SP)
        view.setTextColor(Tokens.TEXT_SECONDARY)
        view.setTypeface(Fonts.face(false))
        view.setPadding(
            Tokens.dp(context, Tokens.SPACE_4),
            Tokens.dp(context, Tokens.SPACE_3),
            Tokens.dp(context, Tokens.SPACE_4),
            Tokens.dp(context, Tokens.SPACE_3),
        )
        return view
    }

    /** A real row, and the group it was built for. */
    private class RowHit(
        val category: CategoryInfo,
        val title: String,
        val summary: String?,
        val row: RowView,
    ) {
        private val lowerTitle = lowerAsciiText(title)
        private val lowerSummary = if (summary == null) null else lowerAsciiText(summary)

        fun score(needle: String): Int {
            return FuzzySearch.scoreNormalized(needle, lowerTitle, lowerSummary)
        }
    }

    private class ScoredRowHit(
        val hit: RowHit,
        val score: Int,
        val order: Int,
    )

    /**
     * Slides the old page out and the new one in with a 1/4 parallax; the whole page moves. The
     * caller's work runs after the transition, so building content never competes with it.
     * Each page keeps its own scroll offset, so returning to a list restores where it was.
     */
    private fun show(page: Page, forward: Boolean, key: String, after: Runnable?) {
        if (transitioning) return
        saveCurrentScroll()
        val incoming = page.root
        currentScroll = page.scroll
        currentKey = key
        restoreScroll(page.scroll, key)

        val outgoing = currentView
        if (outgoing == null) {
            currentView = incoming
            host.addView(incoming, pageParams())
            if (after != null) after.run()
            return
        }

        val distance = if (width > 0) width else resources.displayMetrics.widthPixels
        val trailing = distance * PARALLAX_FACTOR
        val start = if (forward) distance.toFloat() else -trailing
        val endOld = if (forward) -trailing else distance.toFloat()

        incoming.translationX = start
        if (forward) {
            // The new page enters above the old one, so it covers it as it slides in.
            host.addView(incoming, pageParams())
        } else {
            // On the way back the old page must stay above the root until it has slid out;
            // adding the root at index 0 keeps the outgoing page visible for the whole animation.
            host.addView(incoming, 0, pageParams())
        }

        transitioning = true
        outgoing.animate()
            .translationX(endOld)
            .setDuration(PAGE_ANIMATION_MS.toLong())
            .setInterpolator(PAGE_EASE)
            .start()
        incoming.animate()
            .translationX(0f)
            .setDuration(PAGE_ANIMATION_MS.toLong())
            .setInterpolator(PAGE_EASE)
            .withEndAction(object : Runnable {
                override fun run() {
                    host.removeView(outgoing)
                    outgoing.translationX = 0f
                    this@TweaksScreen.currentView = incoming
                    transitioning = false
                    if (after != null) after.run()
                }
            })
            .start()
    }

    private fun saveCurrentScroll() {
        val scroll = currentScroll ?: return
        scrollPositions.put(currentKey, scroll.scrollY)
    }

    private fun restoreScroll(scroll: ScrollView, key: String) {
        val saved = scrollPositions.get(key)
        if (saved == null || saved <= 0) return
        scroll.getViewTreeObserver().addOnGlobalLayoutListener(
            object : ViewTreeObserver.OnGlobalLayoutListener {
                override fun onGlobalLayout() {
                    scroll.getViewTreeObserver().removeOnGlobalLayoutListener(this)
                    scroll.scrollTo(0, saved)
                }
            },
        )
    }

    private fun pageParams(): FrameLayout.LayoutParams {
        return FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.MATCH_PARENT,
        )
    }

    /** Builds a full page: top bar above, scrollable content below. */
    private fun page(bar: View): Page {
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
        scroll.setOverScrollMode(OVER_SCROLL_NEVER)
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

    /** A page's root (bar + scroll), the scroll itself, and the content inside it. */
    private class Page(
        val root: LinearLayout,
        val scroll: ScrollView,
        val content: LinearLayout,
    )

    /** Shared top bar. The arrow goes back, or closes the screen on the root page. */
    private fun topBar(titleText: String, root: Boolean, search: Boolean): LinearLayout {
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
                if (root) {
                    finishScreen()
                } else {
                    showRoot(true)
                }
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
                    showDisclaimer()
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
                    showSearch()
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

    /** The page's one-line summary: the first thing that scrolls, right under the bar. */
    private fun pageIntro(text: String): View {
        val view = TextView(context)
        view.setText(text)
        view.setTextSize(Tokens.SUBTITLE_SP)
        view.setTextColor(Tokens.TEXT_SECONDARY)
        view.setTypeface(Fonts.face(false))
        view.setPadding(
            Tokens.dp(context, Tokens.SPACE_4),
            Tokens.dp(context, Tokens.SPACE_1),
            Tokens.dp(context, Tokens.SPACE_4),
            0,
        )
        return view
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

    private fun addFeed(page: LinearLayout) {
        page.addView(section(context, "Name"))
        val masterOn = HandleSettings.isEnabled(context)
        val dependents = ArrayList<RowView>()

        val masterToggle = ToggleView(context)
        masterToggle.setChecked(masterOn)
        page.addView(
            RowView(
                context,
                "Handle stamp",
                "Only the @handle. The region and the post time have their own switches below.",
                masterToggle,
            ),
        )

        page.addView(divider(context))
        page.addView(
            RowView(
                context,
                "Copy handle on hold",
                "Hold the name on a feed video or comment to copy its handle. "
                    + "Off leaves the hold to TikTok.",
                toggle(
                    context,
                    HandleSettings.isCopyOnHoldEnabled(context),
                    object : ToggleView.OnCheckedChangeListener {
                        override fun onCheckedChanged(checked: Boolean) {
                            HandleSettings.setCopyOnHoldEnabled(context, checked)
                        }
                    },
                ),
            ),
        )

        var surfaceIndex = 0
        while (surfaceIndex < SURFACE_ROWS.size) {
            val surfaceRow = SURFACE_ROWS[surfaceIndex]
            surfaceIndex++
            page.addView(divider(context))
            val row = RowView(
                context,
                surfaceRow[1],
                surfaceRow[2],
                surfaceToggle(context, surfaceRow[0]),
            )
            dependents.add(row)
            page.addView(row)
        }

        page.addView(divider(context))
        val country = CountryName.of(context, "ID")
        val regionExamples = arrayOf(
            "28m ago",
            "28m ago \u00b7 ID",
            "28m ago \u00b7 " + country,
        )
        page.addView(
            RowView(
                context,
                "Display country",
                "Show the country after the time. Off hides it; Code is the two-letter code; "
                    + "Name follows the app language.",
                ChoiceAction.create(
                    context,
                    "Display country",
                    "Name follows the app language.",
                    REGION_MODES,
                    regionExamples,
                    HandleSettings.regionMode(context),
                    object : ChoiceAction.OnChoiceChangeListener {
                        override fun onChoiceChanged(index: Int) {
                            HandleSettings.setRegionMode(context, index)
                        }
                    },
                ),
            ),
        )
        page.addView(divider(context))

        val postTimeOn = HandleSettings.isPostTimeEnabled(context)
        val compactRow = RowView(
            context,
            "Compact time units",
            "Remove the space between the number and the unit: 2h, 2mnt. Off keeps the "
                + "language's own spacing.",
            toggle(
                context,
                HandleSettings.isCompactEnabled(context),
                object : ToggleView.OnCheckedChangeListener {
                    override fun onCheckedChanged(checked: Boolean) {
                        HandleSettings.setCompactEnabled(context, checked)
                    }
                },
            ),
        )
        val patternRow = RowView(
            context,
            "Custom pattern",
            "A SimpleDateFormat pattern, checked against a real date before it is saved.",
            ActionView(
                context,
                "Edit",
                object : Runnable {
                    override fun run() {
                        PatternDialog.show(
                            context,
                            "Custom pattern",
                            "Letters: d day, M month, y year, H hour, m minute. Quote text with '...'.",
                            HandleSettings.customDatePattern(context),
                            object : PatternDialog.OnPatternListener {
                                override fun onPatternChanged(pattern: String) {
                                    HandleSettings.setCustomDatePattern(context, pattern)
                                    HandleSettings.setDateFormat(context, PostDateFormat.CUSTOM)
                                }
                            },
                        )
                    }
                },
            ),
        )
        // The pattern only exists while Custom is the chosen format, so the row and its divider
        // travel together and stay out of the page otherwise.
        val patternGroup = LinearLayout(context)
        patternGroup.setOrientation(LinearLayout.VERTICAL)
        patternGroup.addView(divider(context))
        patternGroup.addView(patternRow)

        val dateRow = RowView(
            context,
            "Date format",
            "How a post or comment older than a week is written. Auto follows the app "
                + "language and adds the year once the post is from another year; Custom "
                + "asks for a pattern right below.",
            ChoiceAction.create(
                context,
                "Date format",
                "Auto adds the year for posts and comments from another year.",
                PostDateFormat.labels(),
                object : ChoiceAction.Details {
                    override fun get(): Array<String> = dateExamples(context)
                },
                HandleSettings.dateFormat(context).ordinal(),
                object : ChoiceAction.OnChoiceChangeListener {
                    override fun onChoiceChanged(index: Int) {
                        HandleSettings.setDateFormat(context, PostDateFormat.at(index))
                        syncPatternGroup(context, patternGroup)
                    }
                },
            ),
        )
        val clockRow = RowView(
            context,
            "Hour in dates",
            "Show the hour and minute next to the date, on a post and on a comment, once it "
                + "is four weeks old. Recent items keep their relative age.",
            toggle(
                context,
                HandleSettings.isClockEnabled(context),
                object : ToggleView.OnCheckedChangeListener {
                    override fun onCheckedChanged(checked: Boolean) {
                        HandleSettings.setClockEnabled(context, checked)
                    }
                },
            ),
        )
        val postTimeToggle = toggle(
            context,
            postTimeOn,
            object : ToggleView.OnCheckedChangeListener {
                override fun onCheckedChanged(checked: Boolean) {
                    HandleSettings.setPostTimeEnabled(context, checked)
                    compactRow.setRowEnabled(checked)
                    dateRow.setRowEnabled(checked)
                    patternRow.setRowEnabled(checked)
                    clockRow.setRowEnabled(checked)
                }
            },
        )
        page.addView(
            RowView(
                context,
                "Post time",
                "Show when the video was posted, even when TikTok hides it. Comments are dated the "
                    + "same way. Off leaves comments as TikTok wrote them and removes the time in "
                    + "the feed, including TikTok's own. Other languages use CLDR wording, so the "
                    + "text may differ slightly from TikTok's own.",
                postTimeToggle,
            ),
        )
        page.addView(divider(context))
        page.addView(compactRow)
        page.addView(divider(context))
        page.addView(dateRow)
        page.addView(patternGroup)
        page.addView(divider(context))
        page.addView(clockRow)
        syncPatternGroup(context, patternGroup)
        compactRow.setRowEnabled(postTimeOn)
        dateRow.setRowEnabled(postTimeOn)
        patternRow.setRowEnabled(postTimeOn)
        clockRow.setRowEnabled(postTimeOn)

        masterToggle.setOnCheckedChangeListener(object : ToggleView.OnCheckedChangeListener {
            override fun onCheckedChanged(checked: Boolean) {
                HandleSettings.setEnabled(context, checked)
                var index = 0
                while (index < dependents.size) {
                    dependents.get(index).setRowEnabled(checked)
                    index++
                }
            }
        })
        var depIndex = 0
        while (depIndex < dependents.size) {
            dependents.get(depIndex).setRowEnabled(masterOn)
            depIndex++
        }

        val views = FeedFilterSettings.minMaxViews()
        val likes = FeedFilterSettings.minMaxLikes()
        page.addView(sectionWithInfo(context, "Feed filter"))
        page.addView(
            RowView(
                context,
                "Remove ads",
                "Drop ads and promotional-music posts from the feed.",
                toggle(
                    context,
                    FeedFilterSettings.isAdsEnabled(context),
                    object : ToggleView.OnCheckedChangeListener {
                        override fun onCheckedChanged(checked: Boolean) {
                            FeedFilterSettings.setAdsEnabled(context, checked)
                        }
                    },
                ),
            ),
        )
        page.addView(divider(context))
        page.addView(
            RowView(
                context,
                "Filter survey cards",
                "Hide TikTok's survey cards from the feed.",
                toggle(
                    context,
                    FeedFilterSettings.isSurveyEnabled(context),
                    object : ToggleView.OnCheckedChangeListener {
                        override fun onCheckedChanged(checked: Boolean) {
                            FeedFilterSettings.setSurveyEnabled(context, checked)
                        }
                    },
                ),
            ),
        )
        page.addView(divider(context))
        page.addView(
            RowView(
                context,
                "Filter LIVE",
                "Hide LIVE videos and the LIVE entry from the feed.",
                toggle(
                    context,
                    FeedFilterSettings.isLiveEnabled(context),
                    object : ToggleView.OnCheckedChangeListener {
                        override fun onCheckedChanged(checked: Boolean) {
                            FeedFilterSettings.setLiveEnabled(context, checked)
                        }
                    },
                ),
            ),
        )
        page.addView(divider(context))
        page.addView(
            RowView(
                context,
                "Filter drama",
                "Hide mini-drama and series videos from the feed.",
                toggle(
                    context,
                    FeedFilterSettings.isDramaEnabled(context),
                    object : ToggleView.OnCheckedChangeListener {
                        override fun onCheckedChanged(checked: Boolean) {
                            FeedFilterSettings.setDramaEnabled(context, checked)
                        }
                    },
                ),
            ),
        )
        page.addView(divider(context))
        page.addView(
            RowView(
                context,
                "Filter TikTok Shop posts",
                "Hide videos with TikTok Shop product or shop anchors from the feed.",
                toggle(
                    context,
                    FeedFilterSettings.isShopEnabled(context),
                    object : ToggleView.OnCheckedChangeListener {
                        override fun onCheckedChanged(checked: Boolean) {
                            FeedFilterSettings.setShopEnabled(context, checked)
                        }
                    },
                ),
            ),
        )
        page.addView(divider(context))
        page.addView(
            RowView(
                context,
                "Min/Max views",
                "Hide videos outside this play-count range from feed and local cache. Set the range to turn it on.",
                RangeAction.create(
                    context,
                    "Min/Max views",
                    views[0],
                    views[1],
                    object : RangeAction.OnRangeChangeListener {
                        override fun onRangeChanged(min: Long, max: Long) {
                            FeedFilterSettings.setViewsRange(context, min, max)
                        }
                    },
                ),
            ),
        )
        page.addView(divider(context))
        page.addView(
            RowView(
                context,
                "Min/Max likes",
                "Hide videos outside this digg-count range from feed and local cache. Set the range to turn it on.",
                RangeAction.create(
                    context,
                    "Min/Max likes",
                    likes[0],
                    likes[1],
                    object : RangeAction.OnRangeChangeListener {
                        override fun onRangeChanged(min: Long, max: Long) {
                            FeedFilterSettings.setLikesRange(context, min, max)
                        }
                    },
                ),
            ),
        )
        page.addView(section(context, "Video"))
        page.addView(
            RowView(
                context,
                "Always show seekbar",
                "Show the seekbar on every video, not only long ones.",
                toggle(
                    context,
                    AlwaysShowSeekBarSettings.isEnabled(context),
                    object : ToggleView.OnCheckedChangeListener {
                        override fun onCheckedChanged(checked: Boolean) {
                            AlwaysShowSeekBarSettings.setEnabled(context, checked)
                        }
                    },
                ),
            ),
        )

        val zoomOutOn = ZoomOutSettings.isEnabled(context)
        val zoomOutToggle = ToggleView(context)
        zoomOutToggle.setChecked(zoomOutOn)
        val zoomScaleRow = RowView(
            context,
            "Zoom-out scale",
            "Size of the fitted video: 100% keeps the exact fit, 90% makes it 0.9x " +
                "that size (10% smaller).",
            NumberAction.create(
                context,
                "Zoom-out scale",
                "90 to 100 percent of the fitted frame. 90 makes it 0.9x the fitted size.",
                "%",
                ZoomOutSettings.scalePercent(context).toLong(),
                object : NumberAction.OnValueChangeListener {
                    override fun onValueChanged(value: Long) {
                        ZoomOutSettings.setScalePercent(context, value.toInt())
                    }
                },
                ZoomOutSettings.MIN_SCALE_PERCENT.toLong(),
                ZoomOutSettings.MAX_SCALE_PERCENT.toLong(),
            ),
        )
        val zoomPositionRow = RowView(
            context,
            "Vertical position",
            "Where the fitted video or photo sits inside the player. Top is the default; " +
                "TikTok default leaves placement to TikTok.",
            ChoiceAction.create(
                context,
                "Vertical position",
                "Choose the vertical anchor for zoomed-out videos and photos.",
                ZOOM_POSITION_LABELS,
                zoomPositionIndex(ZoomOutSettings.verticalPosition(context)),
                object : ChoiceAction.OnChoiceChangeListener {
                    override fun onChoiceChanged(index: Int) {
                        if (index >= 0 && index < ZOOM_POSITION_VALUES.size) {
                            ZoomOutSettings.setVerticalPosition(
                                context,
                                ZOOM_POSITION_VALUES[index],
                            )
                        }
                    }
                },
            ),
        )
        page.addView(
            RowView(
                context,
                "Zoom out video and photos",
                "Fit the whole video or photo instead of center-cropping it. The scale row " +
                    "shrinks that fitted frame by up to 10%.",
                zoomOutToggle,
            ),
        )
        page.addView(divider(context))
        page.addView(zoomScaleRow)
        page.addView(divider(context))
        page.addView(zoomPositionRow)
        zoomScaleRow.setRowEnabled(zoomOutOn)
        zoomPositionRow.setRowEnabled(zoomOutOn)
        zoomOutToggle.setOnCheckedChangeListener(object : ToggleView.OnCheckedChangeListener {
            override fun onCheckedChanged(checked: Boolean) {
                ZoomOutSettings.setEnabled(context, checked)
                zoomScaleRow.setRowEnabled(checked)
                zoomPositionRow.setRowEnabled(checked)
            }
        })

        page.addView(section(context, "Resume playback"))
        val resumeOn = ResumePlaybackSettings.isEnabled(context)
        val resumeToggle = ToggleView(context)
        resumeToggle.setChecked(resumeOn)

        val startRow = RowView(
            context,
            "Skip from start",
            "Seconds before a stored position is used.",
            NumberAction.create(
                context,
                "Skip from start",
                "Shorter watch does not resume; the video starts over.",
                "s",
                ResumePlaybackSettings.startSeconds(context).toLong(),
                object : NumberAction.OnValueChangeListener {
                    override fun onValueChanged(value: Long) {
                        ResumePlaybackSettings.setStartSeconds(context, value)
                    }
                },
            ),
        )
        val endRow = RowView(
            context,
            "Skip from end",
            "Seconds before the end that are not resumed.",
            NumberAction.create(
                context,
                "Skip from end",
                "A video left this close to its end starts over.",
                "s",
                ResumePlaybackSettings.endSeconds(context).toLong(),
                object : NumberAction.OnValueChangeListener {
                    override fun onValueChanged(value: Long) {
                        ResumePlaybackSettings.setEndSeconds(context, value)
                    }
                },
            ),
        )

        page.addView(
            RowView(
                context,
                "Resume playback",
                "Continue a video from where you stopped. The position is the one TikTok keeps; "
                    + "a video that reached its end starts over.",
                resumeToggle,
            ),
        )
        page.addView(divider(context))
        page.addView(startRow)
        page.addView(divider(context))
        page.addView(endRow)

        resumeToggle.setOnCheckedChangeListener(object : ToggleView.OnCheckedChangeListener {
            override fun onCheckedChanged(checked: Boolean) {
                ResumePlaybackSettings.setEnabled(context, checked)
                startRow.setRowEnabled(checked)
                endRow.setRowEnabled(checked)
            }
        })
        startRow.setRowEnabled(resumeOn)
        endRow.setRowEnabled(resumeOn)

        page.addView(section(context, "Speed up"))
        page.addView(
            RowView(
                context,
                "Speed up only",
                "A hold on the like or comment button speeds the video up without liking it or "
                    + "opening its comments. A tap still does both.",
                toggle(
                    context,
                    SpeedOnlySettings.isEnabled(context),
                    object : ToggleView.OnCheckedChangeListener {
                        override fun onCheckedChanged(checked: Boolean) {
                            SpeedOnlySettings.setEnabled(context, checked)
                        }
                    },
                ),
            ),
        )

        page.addView(section(context, "Pause"))
        page.addView(
            RowView(
                context,
                "Disable image search on pause",
                "Hide the image-search entries while a video is paused. Off restores TikTok's entries.",
                toggle(
                    context,
                    PauseImageSearchSettings.isDisabled(context),
                    object : ToggleView.OnCheckedChangeListener {
                        override fun onCheckedChanged(checked: Boolean) {
                            PauseImageSearchSettings.setDisabled(context, checked)
                        }
                    },
                ),
            ),
        )

        page.addView(section(context, "Search"))
        page.addView(
            RowView(
                context,
                "Hide feed search suggestion",
                "Hide the Search \u00b7 <query> bar TikTok adds under a video in the feed. "
                    + "Off restores it.",
                toggle(
                    context,
                    FeedSearchSettings.isHidden(context),
                    object : ToggleView.OnCheckedChangeListener {
                        override fun onCheckedChanged(checked: Boolean) {
                            FeedSearchSettings.setHidden(context, checked)
                        }
                    },
                ),
            ),
        )
    }

    private fun addMoreTweaks(page: LinearLayout) {
        page.addView(section(context, "More tweaks"))
        val holdTarget = HoldTweaksSettings.target(context)
        var holdTargetIndex = 0
        while (holdTargetIndex < HoldTweaksSettings.TARGETS.size) {
            if (HoldTweaksSettings.TARGETS[holdTargetIndex] == holdTarget) break
            holdTargetIndex++
        }
        page.addView(
            RowView(
                context,
                "Hold to open Tweaks",
                "Long-press this bottom-bar tab to open Tweaks. Applies immediately.",
                ChoiceAction.create(
                    context,
                    "Hold to open Tweaks",
                    "Choose which bottom-bar tab opens Tweaks on a long press.",
                    HOLD_TARGET_LABELS,
                    holdTargetIndex,
                    object : ChoiceAction.OnChoiceChangeListener {
                        override fun onChoiceChanged(index: Int) {
                            HoldTweaksSettings.setTarget(
                                context,
                                HoldTweaksSettings.TARGETS[index],
                            )
                        }
                    },
                ),
            ),
        )
        page.addView(divider(context))
        page.addView(
            RowView(
                context,
                "Avatar on the left",
                "Forces the full profile left-alignment flag set so the picture and info block "
                    + "stay on the left.",
                toggle(
                    context,
                    FeedSearchSettings.isProfileAvatarLeftEnabled(context),
                    object : ToggleView.OnCheckedChangeListener {
                        override fun onCheckedChanged(checked: Boolean) {
                            FeedSearchSettings.setProfileAvatarLeftEnabled(context, checked)
                        }
                    },
                ),
            ),
        )
        page.addView(divider(context))
        page.addView(
            RowView(
                context,
                "Improve app startup",
                "Forces the startup and splash flags: skips the live splash and splash ads, "
                    + "and enables the feed queue buffer optimization. Takes effect after a restart.",
                toggle(
                    context,
                    FeedSearchSettings.isAppStartupEnabled(context),
                    object : ToggleView.OnCheckedChangeListener {
                        override fun onCheckedChanged(checked: Boolean) {
                            FeedSearchSettings.setAppStartupEnabled(context, checked)
                        }
                    },
                ),
            ),
        )
        page.addView(divider(context))
        page.addView(
            RowView(
                context,
                "Lite mode startup boost",
                "Forces exp_lite_mode_config=511, enabling every TikTok lite mode downgrade. "
                    + "May speed cold start and background tasks, but can hide or simplify app "
                    + "features. Off by default; takes effect after a restart.",
                toggle(
                    context,
                    FeedSearchSettings.isLiteModeEnabled(context),
                    object : ToggleView.OnCheckedChangeListener {
                        override fun onCheckedChanged(checked: Boolean) {
                            FeedSearchSettings.setLiteModeEnabled(context, checked)
                        }
                    },
                ),
            ),
        )
        page.addView(divider(context))
        page.addView(
            RowView(
                context,
                "Unlock comment media",
                "Forces TikTok's comment photo, live photo, multi-photo and sticker flags. "
                    + "Photo uploads use higher quality. Off by default; takes effect after a restart.",
                toggle(
                    context,
                    FeedSearchSettings.isCommentMediaEnabled(context),
                    object : ToggleView.OnCheckedChangeListener {
                        override fun onCheckedChanged(checked: Boolean) {
                            FeedSearchSettings.setCommentMediaEnabled(context, checked)
                        }
                    },
                ),
            ),
        )
        page.addView(divider(context))
        page.addView(
            RowView(
                context,
                "3x playback speed",
                "Forces TikTok's 3x speed and long-press speed-up flags. Off by default; "
                    + "takes effect after a restart.",
                toggle(
                    context,
                    FeedSearchSettings.isSpeed3xEnabled(context),
                    object : ToggleView.OnCheckedChangeListener {
                        override fun onCheckedChanged(checked: Boolean) {
                            FeedSearchSettings.setSpeed3xEnabled(context, checked)
                        }
                    },
                ),
            ),
        )
        page.addView(divider(context))
        page.addView(
            RowView(
                context,
                "Background and PiP playback",
                "Forces background audio and picture-in-picture feed flags. Off by default; "
                    + "takes effect after a restart.",
                toggle(
                    context,
                    FeedSearchSettings.isBackgroundPlayEnabled(context),
                    object : ToggleView.OnCheckedChangeListener {
                        override fun onCheckedChanged(checked: Boolean) {
                            FeedSearchSettings.setBackgroundPlayEnabled(context, checked)
                        }
                    },
                ),
            ),
        )
        page.addView(divider(context))
        page.addView(
            RowView(
                context,
                "HD and 4K creator upload",
                "Forces HD/4K import and recording, high-quality video, long video, auto captions "
                    + "and direct source upload flags. Larger files and uploads may be heavier. "
                    + "Off by default; takes effect after a restart.",
                toggle(
                    context,
                    FeedSearchSettings.isCreatorHdEnabled(context),
                    object : ToggleView.OnCheckedChangeListener {
                        override fun onCheckedChanged(checked: Boolean) {
                            FeedSearchSettings.setCreatorHdEnabled(context, checked)
                        }
                    },
                ),
            ),
        )
        page.addView(divider(context))
        page.addView(
            RowView(
                context,
                "Improve search animation",
                "Open videos from search results with a smoother, or quicker transition.",
                toggle(
                    context,
                    FeedSearchSettings.isSearchAnimationEnabled(context),
                    object : ToggleView.OnCheckedChangeListener {
                        override fun onCheckedChanged(checked: Boolean) {
                            FeedSearchSettings.setSearchAnimationEnabled(context, checked)
                        }
                    },
                ),
            ),
        )
    }

    private fun addContent(page: LinearLayout) {
        page.addView(section(context, "Comments"))
        page.addView(
            RowView(
                context,
                "Copy without username",
                "Copy a comment's own text and leave the username in front of it out.",
                toggle(
                    context,
                    CommentCopySettings.isEnabled(context),
                    object : ToggleView.OnCheckedChangeListener {
                        override fun onCheckedChanged(checked: Boolean) {
                            CommentCopySettings.setEnabled(context, checked)
                        }
                    },
                ),
            ),
        )
        page.addView(divider(context))
        page.addView(
            RowView(
                context,
                "Always auto-translate comments",
                "Translate comments as they load with TikTok's own translator.",
                toggle(
                    context,
                    CommentTranslateSettings.isEnabled(context),
                    object : ToggleView.OnCheckedChangeListener {
                        override fun onCheckedChanged(checked: Boolean) {
                            CommentTranslateSettings.setEnabled(context, checked)
                        }
                    },
                ),
            ),
        )

        page.addView(section(context, "Profile background"))
        page.addView(
            RowView(
                context,
                "Profile background",
                "Set a static image or a video as the profile background, on "
                    + "accounts TikTok has not rolled it out to. You may not see it on your "
                    + "own profile; only other people do when they open it. Pick an image you "
                    + "are happy to publish, or choose one from your posts.",
                toggle(
                    context,
                    ProfileBgSettings.isEnabled(context),
                    object : ToggleView.OnCheckedChangeListener {
                        override fun onCheckedChanged(checked: Boolean) {
                            ProfileBgSettings.setEnabled(context, checked)
                        }
                    },
                ),
            ),
        )

        val fontOn = fontEnabled(context)
        val fontDependents = ArrayList<RowView>()

        page.addView(section(context, "Custom font"))
        val fontMaster = ToggleView(context)
        fontMaster.setChecked(fontOn)
        page.addView(
            RowView(
                context,
                "Custom font",
                "Render TikTok's own text with an imported font file.",
                fontMaster,
            ),
        )

        page.addView(divider(context))
        val importRow = RowView(
            context,
            "Import a font file",
            "Pick a .ttf or .otf. It is copied into the app's own files.",
            ActionView(
                context,
                "Pick",
                object : Runnable {
                    override fun run() {
                        pickFontFile(context)
                    }
                },
            ),
        )
        fontDependents.add(importRow)
        page.addView(importRow)

        val fontList = LinearLayout(context)
        fontList.setOrientation(LinearLayout.VERTICAL)
        fillFontList(context, fontList)
        page.addView(fontList)
        var fontDepIndex = 0
        while (fontDepIndex < fontDependents.size) {
            fontDependents.get(fontDepIndex).setRowEnabled(fontOn)
            fontDepIndex++
        }
        setFontRowsEnabled(fontList, fontOn)

        fontMaster.setOnCheckedChangeListener(object : ToggleView.OnCheckedChangeListener {
            override fun onCheckedChanged(checked: Boolean) {
                setFontEnabled(context, checked)
                var index = 0
                while (index < fontDependents.size) {
                    fontDependents.get(index).setRowEnabled(checked)
                    index++
                }
                setFontRowsEnabled(fontList, checked)
            }
        })
    }

    private fun addPrivacy(page: LinearLayout) {
        page.addView(section(context, "Captcha"))
        page.addView(
            RowView(
                context,
                "Hide CAPTCHA popups",
                "Skip the risk-control puzzle while browsing. Account verification (login, SMS, "
                    + "two-factor) is never hidden.",
                toggle(
                    context,
                    CaptchaSettings.isEnabled(context),
                    object : ToggleView.OnCheckedChangeListener {
                        override fun onCheckedChanged(checked: Boolean) {
                            CaptchaSettings.setEnabled(context, checked)
                        }
                    },
                ),
            ),
        )

        page.addView(section(context, "Contacts"))
        page.addView(
            RowView(
                context,
                "Remove contacts access popup",
                "Stops the contacts access and Facebook friends/email prompts.",
                toggle(
                    context,
                    ContactsSettings.isEnabled(context),
                    object : ToggleView.OnCheckedChangeListener {
                        override fun onCheckedChanged(checked: Boolean) {
                            ContactsSettings.setEnabled(context, checked)
                        }
                    },
                ),
            ),
        )
    }

    private fun addDownload(page: LinearLayout) {
        val downloadOn = DownloadSettings.isEnabled(context)
        val dependents = ArrayList<RowView>()

        page.addView(section(context, "Download"))
        val master = ToggleView(context)
        master.setChecked(downloadOn)
        page.addView(
            RowView(
                context,
                "Download",
                "Fetch the media from the share sheet. Each part below has its own switch.",
                master,
            ),
        )

        page.addView(divider(context))
        val noWatermarkRow = RowView(
            context,
            "No watermark",
            "Take the address that carries no watermark.",
            toggle(
                context,
                DownloadSettings.isNoWatermarkEnabled(context),
                object : ToggleView.OnCheckedChangeListener {
                    override fun onCheckedChanged(checked: Boolean) {
                        DownloadSettings.setNoWatermarkEnabled(context, checked)
                    }
                },
            ),
        )
        dependents.add(noWatermarkRow)
        page.addView(noWatermarkRow)

        page.addView(divider(context))
        val everySheetRow = RowView(
            context,
            "Every share sheet",
            "Offer the row for a video as well, not only for a photo post.",
            toggle(
                context,
                DownloadSettings.isEverySheetEnabled(context),
                object : ToggleView.OnCheckedChangeListener {
                    override fun onCheckedChanged(checked: Boolean) {
                        DownloadSettings.setEverySheetEnabled(context, checked)
                    }
                },
            ),
        )
        dependents.add(everySheetRow)
        page.addView(everySheetRow)

        page.addView(divider(context))
        val bestQualityRow = RowView(
            context,
            "Best quality",
            "Take the highest quality among the variants this feed carries, not the highest "
                + "the server has: a lower one is possible when the feed omits the top.",
            toggle(
                context,
                DownloadSettings.isBestQualityEnabled(context),
                object : ToggleView.OnCheckedChangeListener {
                    override fun onCheckedChanged(checked: Boolean) {
                        DownloadSettings.setBestQualityEnabled(context, checked)
                    }
                },
            ),
        )
        dependents.add(bestQualityRow)
        page.addView(bestQualityRow)

        master.setOnCheckedChangeListener(object : ToggleView.OnCheckedChangeListener {
            override fun onCheckedChanged(checked: Boolean) {
                DownloadSettings.setEnabled(context, checked)
                var index = 0
                while (index < dependents.size) {
                    dependents.get(index).setRowEnabled(checked)
                    index++
                }
            }
        })
        var depIndex = 0
        while (depIndex < dependents.size) {
            dependents.get(depIndex).setRowEnabled(downloadOn)
            depIndex++
        }
    }

    private fun addMisc(page: LinearLayout) {
        addMoreTweaks(page)
        page.addView(section(context, "Display"))
        page.addView(
            RowView(
                context,
                "Keep screen on",
                "Keep the display awake while TikTok is open. Off returns the system screen timeout.",
                toggle(
                    context,
                    KeepScreenSettings.isEnabled(context),
                    object : ToggleView.OnCheckedChangeListener {
                        override fun onCheckedChanged(checked: Boolean) {
                            KeepScreenSettings.setEnabled(context, checked)
                            KeepScreenBridge.apply(Activities.of(context))
                        }
                    },
                ),
            ),
        )

        page.addView(section(context, "Refresh rate"))
        val rateIndex = rateIndex(RefreshRateSettings.fps(context))
        page.addView(
            RowView(
                context,
                "App refresh rate",
                "Ask the app for a fixed rate. Default leaves the choice to Android and TikTok.",
                ChoiceAction.create(
                    context,
                    "App refresh rate",
                    "The panel may pick the closest rate it supports.",
                    RATE_LABELS,
                    rateIndex,
                    object : ChoiceAction.OnChoiceChangeListener {
                        override fun onChoiceChanged(index: Int) {
                            RefreshRateSettings.setFps(
                                context,
                                RefreshRateSettings.CHOICES[index],
                            )
                            if (RefreshRate.isInstalled()) RefreshRate.applyNow(context)
                        }
                    },
                ),
            ),
        )
        page.addView(divider(context))
        page.addView(
            RowView(
                context,
                "Keep the refresh rate",
                "Stops TikTok from lowering the screen's refresh rate. The fixed app rate above wins while set.",
                toggle(
                    context,
                    RefreshRateSettings.isKeepRefreshRateEnabled(context),
                    object : ToggleView.OnCheckedChangeListener {
                        override fun onCheckedChanged(checked: Boolean) {
                            RefreshRateSettings.setKeepRefreshRateEnabled(context, checked)
                        }
                    },
                ),
            ),
        )

        page.addView(section(context, "Feature flags"))
        val flagsSummary = seenFlagCount().toString() + " flags recorded, " +
            flagOverrideCount().toString() + " overridden. " +
            "Tap to override one."
        val flagsRow = RowView(
            context,
            "Feature flags",
            flagsSummary,
            chevron(),
        )
        flagsRow.setOnClickListener(object : View.OnClickListener {
            override fun onClick(view: View?) {
                showFlags()
            }
        })
        page.addView(flagsRow)

        page.addView(section(context, "Settings backup"))
        page.addView(
            RowView(
                context,
                "Export settings",
                "Save every setting and the imported fonts to a JSON file.",
                ActionView(
                    context,
                    "Export",
                    object : Runnable {
                        override fun run() {
                            exportSettings(context)
                        }
                    },
                ),
            ),
        )
        page.addView(divider(context))
        page.addView(
            RowView(
                context,
                "Import settings",
                "Load settings and the imported fonts from a JSON file.",
                ActionView(
                    context,
                    "Import",
                    object : Runnable {
                        override fun run() {
                            importSettings(context)
                        }
                    },
                ),
            ),
        )
        page.addView(divider(context))
        page.addView(
            RowView(
                context,
                "Reset to defaults",
                "Every switch in this bundle goes back to its default. This cannot be undone.",
                ActionView(
                    context,
                    "Reset",
                    object : Runnable {
                        override fun run() {
                            Prompt.show(
                                context,
                                "Reset settings?",
                                "Every switch goes back to its default. Imported filters, the chosen font "
                                    + "and the saved surfaces are cleared too.",
                                "Reset",
                                object : Runnable {
                                    override fun run() {
                                        SettingsReset.reset(context)
                                        showRoot(false)
                                        RestartPrompt.askNow(context)
                                    }
                                },
                            )
                        }
                    },
                ),
            ),
        )
    }

    private fun addAbout(page: LinearLayout) {
        page.addView(section(context, "Diagnostics"))
        page.addView(
            RowView(
                context,
                "Verbose diagnostics",
                "On, the extension logs every line, the app frames and the higher budgets. Off, "
                    + "it writes nothing. Costs CPU; off by default.",
                toggle(
                    context,
                    DebugSettings.isVerbose(context),
                    object : ToggleView.OnCheckedChangeListener {
                        override fun onCheckedChanged(checked: Boolean) {
                            DebugSettings.setVerbose(context, checked)
                            Debug.setVerbose(checked)
                        }
                    },
                ),
            ),
        )
        page.addView(divider(context))
        page.addView(
            description(
                context,
                "Tweaks for TikTok" + appVersionSuffix(context) + ". "
                    + "The display name is read, never rewritten. Build " + Debug.BUILD + ".",
            ),
        )
        page.addView(diagnostics(context))
        page.addView(actions(context))
    }

    /** The pattern row only means something while Custom is the chosen format. */
    private fun syncPatternGroup(context: Context, group: View) {
        val custom = HandleSettings.dateFormat(context) === PostDateFormat.CUSTOM
        group.setVisibility(if (custom) View.VISIBLE else View.GONE)
    }

    /**
     * The sample under each date format. Custom shows what the saved pattern writes, or says it is
     * unset, so the choice never claims a shape the app would not produce.
     */
    private fun dateExamples(context: Context): Array<String> {
        val locale = AppLocale.of(context)
        val custom = HandleSettings.customDatePattern(context)
        val usable = if (PostDateFormat.isValidPattern(custom, locale)) trimText(custom) else null
        val examples = PostDateFormat.examples(
            locale,
            System.currentTimeMillis() - 400L * 24L * 60L * 60L * 1000L,
            HandleSettings.isClockEnabled(context),
            usable,
        )
        val customIndex = PostDateFormat.CUSTOM.ordinal()
        if (usable == null && customIndex < examples.size) {
            examples[customIndex] = "no pattern set"
        }
        return examples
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
        return "Refresh rate: " + RATE_LABELS[rateIndex(RefreshRateSettings.fps(context))]
    }

    /**
     * The filter's own tally, tappable to copy.
     * <p>
     * This is the one piece of state a device report needs, and reading it off a screenshot is not
     * the same as pasting it: the block is also written to the log on every tap, so the log carries
     * the state as it was when it was read.
     */
    private fun diagnostics(context: Context): View {
        val view = TextView(context)
        view.setText(body() + "\nTap to copy")
        view.setTextSize(Tokens.ROW_SUMMARY_SP)
        view.setTextColor(Tokens.TEXT_SECONDARY)
        view.setTypeface(Fonts.face(false))
        view.setLineSpacing(Tokens.dp(context, Tokens.SPACE_1).toFloat(), 1f)
        view.setPadding(
            Tokens.dp(context, Tokens.SPACE_4),
            Tokens.dp(context, Tokens.SPACE_2),
            Tokens.dp(context, Tokens.SPACE_4),
            Tokens.dp(context, Tokens.SPACE_4),
        )
        view.setClickable(true)
        view.setOnClickListener(object : View.OnClickListener {
            override fun onClick(clicked: View?) {
                val text = body()
                Debug.print("state: " + replaceChar(text, '\n', ' '))
                copy(context, text)
            }
        })
        return view
    }

    /** What a report needs: which build, what the filter saw, and where the log went. */
    private fun body(): String {
        val sink = Debug.sink()
        return "Build " + Debug.BUILD + "\n" +
            "Feed filter: " + FeedFilterStats.summary() + "\n" +
            "Resume playback: " + ResumePlayback.summary() + "\n" +
            "Log: " + (if (sink == null) "not written yet" else sink.absolutePath)
    }

    private fun copy(context: Context, text: String) {
        val manager = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        if (manager == null) return
        manager.setPrimaryClip(ClipData.newPlainText("Tweaks", text))
    }

    /**
     * The screen's one control that acts on the app rather than on a setting, set at the bottom
     * right where a thumb reaches it. It is not a row: the list is the settings.
     */
    private fun actions(context: Context): View {
        val row = LinearLayout(context)
        row.setOrientation(LinearLayout.HORIZONTAL)
        row.setGravity(Gravity.END)
        row.setPadding(
            Tokens.dp(context, Tokens.SPACE_4),
            Tokens.dp(context, Tokens.SPACE_2),
            Tokens.dp(context, Tokens.SPACE_4),
            Tokens.dp(context, Tokens.SPACE_6),
        )
        row.addView(
            ActionView(
                context,
                "Restart",
                object : Runnable {
                    override fun run() {
                        RestartPrompt.restartNow(context)
                    }
                },
                true,
            ),
        )
        return row
    }

    private fun section(context: Context, label: String): View {
        val view = sectionLabel(context, label)
        view.setPadding(
            Tokens.dp(context, Tokens.SPACE_4),
            Tokens.dp(context, Tokens.SPACE_6),
            Tokens.dp(context, Tokens.SPACE_4),
            0,
        )
        return view
    }

    /** The heading's own text, without the page padding: the bar around it supplies that. */
    private fun sectionLabel(context: Context, label: String): TextView {
        val view = TextView(context)
        view.setText(upperAsciiText(label))
        view.setTextSize(Tokens.SECTION_SP)
        view.setLetterSpacing(0.14f)
        view.setTextColor(Tokens.TEXT_SECONDARY)
        view.setTypeface(Fonts.face(false))
        return view
    }

    /**
     * A section heading with the information mark at its trailing edge, for a section whose own
     * controls carry a warning too long to sit on the page: the mark opens the same dialog the top
     * bar does, so the warning is one tap away from the controls it describes and the page stays a
     * list of switches.
     */
    private fun sectionWithInfo(context: Context, label: String): View {
        val bar = LinearLayout(context)
        bar.setOrientation(LinearLayout.HORIZONTAL)
        bar.setGravity(Gravity.CENTER_VERTICAL)
        // The same 16dp at the section heading's start, so the mark lines up with the rows below it
        // instead of sitting a few dp inside the edge.
        bar.setPadding(
            Tokens.dp(context, Tokens.SPACE_4),
            Tokens.dp(context, Tokens.SPACE_6),
            Tokens.dp(context, Tokens.SPACE_4),
            0,
        )
        bar.addView(
            sectionLabel(context, label),
            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f),
        )

        val info = FrameLayout(context)
        info.setClickable(true)
        info.setFocusable(true)
        info.setContentDescription("About the feed filter ranges")
        info.setOnClickListener(object : View.OnClickListener {
            override fun onClick(view: View?) {
                showDisclaimer()
            }
        })
        val icon = InfoIconView(context)
        val iconParams = FrameLayout.LayoutParams(
            Tokens.dp(context, Tokens.SPACE_6),
            Tokens.dp(context, Tokens.SPACE_6),
        )
        iconParams.gravity = Gravity.CENTER
        info.addView(icon, iconParams)
        bar.addView(
            info,
            LinearLayout.LayoutParams(
                Tokens.dp(context, Tokens.SPACE_12),
                Tokens.dp(context, Tokens.SPACE_12),
            ),
        )
        return bar
    }

    private fun description(context: Context, text: String): View {
        val view = TextView(context)
        view.setText(text)
        view.setTextSize(Tokens.ROW_SUMMARY_SP)
        view.setTextColor(Tokens.TEXT_SECONDARY)
        view.setTypeface(Fonts.face(false))
        view.setLineSpacing(Tokens.dp(context, Tokens.SPACE_1).toFloat(), 1f)
        // Even on all four sides: the summary used to carry a larger gap under it than above, which
        // read as a stray blank line rather than as a margin.
        view.setPadding(
            Tokens.dp(context, Tokens.SPACE_4),
            Tokens.dp(context, Tokens.SPACE_2),
            Tokens.dp(context, Tokens.SPACE_4),
            Tokens.dp(context, Tokens.SPACE_2),
        )
        return view
    }

    private fun divider(context: Context): View {
        val view = View(context)
        view.setBackgroundColor(Tokens.HAIRLINE)

        val params = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            Math.max(1, Tokens.dp(context, 0.5f)),
        )
        params.leftMargin = Tokens.dp(context, Tokens.SPACE_4)
        params.rightMargin = Tokens.dp(context, Tokens.SPACE_4)
        view.setLayoutParams(params)
        return view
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
    private fun fillFontList(context: Context, list: LinearLayout) {
        list.removeAllViews()
        // The rows are rebuilt right after a delete, so the listing must not come from its cache.
        refreshFonts()
        val names = fontNames(context)
        if (names.isEmpty()) {
            val hint = RowView(
                context,
                "No font imported yet",
                "Pick a .ttf or .otf file to add one.",
                null,
            )
            hint.setRowEnabled(false)
            list.addView(hint)
            return
        }
        val selected = fontSelected(context)
        var index = 0
        while (index < names.size) {
            val name = names.get(index)
            index++
            list.addView(divider(context))
            val inUse = name.equals(selected)
            val row = RowView(
                context,
                name,
                if (inUse) "In use" else null,
                fontRowControls(context, name, list),
            )
            row.capTitleWidth(0.7f)
            row.setOnClickListener(object : View.OnClickListener {
                override fun onClick(picked: View?) {
                    selectFont(context, name)
                    fillFontList(context, list)
                    RestartPrompt.askNow(context)
                }
            })
            list.addView(row)
        }
        list.addView(clearAllFonts(context, list))
    }

    /** What a font row carries on its right: the way out of the list for this one font. */
    private fun fontRowControls(
        context: Context,
        name: String,
        list: LinearLayout,
    ): View {
        val controls = LinearLayout(context)
        controls.setOrientation(LinearLayout.HORIZONTAL)
        controls.setGravity(Gravity.CENTER_VERTICAL)
        val fullRadius = Tokens.dp(context, 999).toFloat()
        val delete = ActionView(
            context,
            "Delete",
            Color.TRANSPARENT,
            Tokens.TEXT_DANGER,
            object : Runnable {
                override fun run() {
                    deleteFontFile(context, name)
                    fillFontList(context, list)
                    RestartPrompt.askNow(context)
                }
            },
        )
        val deleteBg = GradientDrawable()
        deleteBg.setColor(Color.TRANSPARENT)
        deleteBg.setCornerRadius(fullRadius)
        deleteBg.setStroke(Tokens.dp(context, 1), Tokens.BORDER_DANGER)
        val deleteMask = GradientDrawable()
        deleteMask.setColor(Color.WHITE)
        deleteMask.setCornerRadius(fullRadius)
        delete.setBackground(
            RippleDrawable(ColorStateList.valueOf(Tokens.RIPPLE_ERROR), deleteBg, deleteMask),
        )
        val params = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.WRAP_CONTENT,
        )
        controls.addView(delete, params)
        return controls
    }

    /** The bottom of the list: the way out of every imported font at once. */
    private fun clearAllFonts(context: Context, list: LinearLayout): View {
        val row = LinearLayout(context)
        row.setOrientation(LinearLayout.HORIZONTAL)
        row.setGravity(Gravity.END)
        row.setPadding(
            Tokens.dp(context, Tokens.SPACE_4),
            Tokens.dp(context, Tokens.SPACE_1),
            Tokens.dp(context, Tokens.SPACE_4),
            Tokens.dp(context, Tokens.SPACE_4),
        )
        row.addView(
            ActionView(
                context,
                "Clear all fonts",
                object : Runnable {
                    override fun run() {
                        Prompt.show(
                            context,
                            "Clear all fonts",
                            "Remove every imported font? The app then draws with its own faces.",
                            "Remove all",
                            object : Runnable {
                                override fun run() {
                                    clearFontFiles(context)
                                    fillFontList(context, list)
                                    RestartPrompt.askNow(context)
                                }
                            },
                        )
                    }
                },
                true,
            ),
        )
        return row
    }

    private fun setFontRowsEnabled(list: LinearLayout, enabled: Boolean) {
        var index = 0
        while (index < list.getChildCount()) {
            val child = list.getChildAt(index)
            if (child is RowView) {
                child.setRowEnabled(enabled)
            }
            index++
        }
    }

    /**
     * The system's document picker, filtered to font files. The
     * picked file's answer comes back through the hooked
     * activity result, not through a callback here.
     */
    private fun pickFontFile(context: Context) {
        val activity = Activities.of(context)
        if (activity == null || activity.isFinishing) return
        val pick = Intent(Intent.ACTION_OPEN_DOCUMENT)
        pick.addCategory(Intent.CATEGORY_OPENABLE)
        pick.setType("*/*")
        pick.putExtra(
            Intent.EXTRA_MIME_TYPES,
            arrayOf(
                "font/ttf",
                "font/otf",
                "application/x-font-ttf",
                "application/x-font-otf",
                "application/octet-stream",
            ),
        )
        activity.startActivityForResult(pick, REQUEST_PICK_FONT)
    }

    /** " 48.0.2" from the installed package, or "" when the name cannot be read. */
    private fun appVersionSuffix(context: Context): String {
        try {
            val version = context.getPackageManager()
                .getPackageInfo(context.getPackageName(), 0).versionName
            return if (version == null || version.length == 0) "" else " " + version
        } catch (_: Throwable) {
            return ""
        }
    }

    private fun exportSettings(context: Context) {
        val activity = Activities.of(context)
        if (activity == null || activity.isFinishing) return
        val create = Intent(Intent.ACTION_CREATE_DOCUMENT)
        create.addCategory(Intent.CATEGORY_OPENABLE)
        create.setType("application/json")
        create.putExtra(Intent.EXTRA_TITLE, "tiktok-tweaks-settings.json")
        activity.startActivityForResult(create, SettingsBackup.REQUEST_EXPORT)
    }

    private fun importSettings(context: Context) {
        val activity = Activities.of(context)
        if (activity == null || activity.isFinishing) return
        val open = Intent(Intent.ACTION_OPEN_DOCUMENT)
        open.addCategory(Intent.CATEGORY_OPENABLE)
        open.setType("*/*")
        open.putExtra(
            Intent.EXTRA_MIME_TYPES,
            arrayOf("application/json", "text/json", "text/plain", "application/octet-stream"),
        )
        activity.startActivityForResult(open, SettingsBackup.REQUEST_IMPORT)
    }

    /** The flag picker: every flag TikTok asked for, with its override. */
    private fun showFlags() {
        if (transitioning) return
        cancelPendingSearch()
        current = Category.MISC
        flagsPage = true
        searching = false
        flushSeenFlags(context)
        // The list is built after the transition starts, so opening the page never waits for it.
        flagEntriesCache = null

        val bar = topBar("Feature flags", false, false)
        // The arrow goes back to the group that opened this page, not to the category list.
        bar.getChildAt(0).setOnClickListener(object : View.OnClickListener {
            override fun onClick(view: View?) {
                showCategory(Category.MISC, null, false)
            }
        })
        val page = page(bar)
        page.content.addView(
            pageIntro(
                "Flags TikTok has asked for. Tap one to override it; Reset hands it back. "
                    + "A flag read once at startup needs a restart.",
            ),
        )

        val resetRow = flagsResetRow()
        flagResetRow = resetRow
        page.content.addView(resetRow)
        resetRow.setVisibility(
            if (flagOverrideCount() > 0) View.VISIBLE else View.GONE,
        )

        val field = TextField.create(context)
            .hint("Search flags")
            .imeOptions(EditorInfo.IME_ACTION_SEARCH)
            .horizontalPaddingDp(Tokens.SPACE_4)
            .alignStart()
            .build()
        val fieldParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            Tokens.dp(context, 44),
        )
        fieldParams.setMargins(
            Tokens.dp(context, Tokens.SPACE_4),
            Tokens.dp(context, Tokens.SPACE_1),
            Tokens.dp(context, Tokens.SPACE_4),
            Tokens.dp(context, Tokens.SPACE_1),
        )
        page.content.addView(field, fieldParams)

        val results = LinearLayout(context)
        results.setOrientation(LinearLayout.VERTICAL)
        page.content.addView(
            flagChips(object : Runnable {
                override fun run() {
                    // A type chip only filters the cached entries; rebuilding them made each
                    // chip tap repeat the full sort and summary work.
                    renderFlags(results, field.getText().toString())
                }
            }),
        )
        page.content.addView(results)

        val render = object : Runnable {
            override fun run() {
                renderFlags(results, field.getText().toString())
            }
        }
        field.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}

            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}

            override fun afterTextChanged(s: Editable?) {
                cancelPendingSearch()
                pendingSearch = render
                searchHandler.postDelayed(render, SEARCH_DEBOUNCE_MS)
            }
        })

        // The rest of a long list arrives as the page is scrolled, not all at once.
        page.scroll.setOnScrollChangeListener(object : View.OnScrollChangeListener {
            override fun onScrollChange(
                view: View,
                scrollX: Int,
                scrollY: Int,
                oldScrollX: Int,
                oldScrollY: Int,
            ) {
                if (view !is ViewGroup) return
                val matches = flagMatches
                if (matches == null || flagLoading || flagShown >= matches.size) return
                val contentBottom = if (view.getChildCount() == 0) {
                    0
                } else {
                    view.getChildAt(0).getBottom()
                }
                if (contentBottom - (view.getHeight() + scrollY) < Tokens.dp(context, 240)) {
                    loadFlagPage(flagGeneration)
                }
            }
        })

        // The list waits for the transition: the animation owns the frames until it is over.
        show(
            page,
            true,
            PAGE_KEY_FLAGS,
            object : Runnable {
                override fun run() {
                    page.root.post(render)
                }
            },
        )
    }

    /** Type chips; exactly one is in force and a change rebuilds the list. */
    private fun flagChips(refresh: Runnable): View {
        val chips = arrayOf(
            arrayOf("", "All"),
            arrayOf("b", "Boolean"),
            arrayOf("i", "Int"),
            arrayOf("j", "Long"),
            arrayOf("f", "Float"),
            arrayOf("d", "Double"),
            arrayOf("s", "String"),
            arrayOf("o", "Object"),
        )
        val scroller = HorizontalScrollView(context)
        scroller.setHorizontalScrollBarEnabled(false)
        val row = LinearLayout(context)
        row.setOrientation(LinearLayout.HORIZONTAL)
        row.setPadding(
            Tokens.dp(context, Tokens.SPACE_4),
            Tokens.dp(context, Tokens.SPACE_2),
            Tokens.dp(context, Tokens.SPACE_4),
            0,
        )
        val views = ArrayList<ActionView>()
        var chipIndex = 0
        while (chipIndex < chips.size) {
            val chip = chips[chipIndex]
            chipIndex++
            val type = chip[0]
            val view = ActionView(
                context,
                chip[1],
                Tokens.SURFACE,
                Tokens.TEXT_SECONDARY,
                object : Runnable {
                    override fun run() {
                        flagType = type
                        var index = 0
                        while (index < views.size) {
                            paintChip(views.get(index), chips[index][0].equals(flagType))
                            index++
                        }
                        refresh.run()
                    }
                },
            )
            val params = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            )
            params.rightMargin = Tokens.dp(context, Tokens.SPACE_2)
            views.add(view)
            row.addView(view, params)
        }
        var index = 0
        while (index < views.size) {
            paintChip(views.get(index), chips[index][0].equals(flagType))
            index++
        }
        scroller.addView(row)
        return scroller
    }

    /**
     * A chip shows its state and nothing else: the fill and the label change, and no ripple runs
     * under the finger, because a filter that is already selected has no press to report.
     */
    private fun paintChip(chip: ActionView, selected: Boolean) {
        chip.setTextColor(if (selected) Tokens.TEXT_ON_LIGHT else Tokens.TEXT_SECONDARY)
        val shape = GradientDrawable()
        shape.setShape(GradientDrawable.RECTANGLE)
        shape.setCornerRadius(Tokens.dp(context, 1000).toFloat())
        shape.setColor(if (selected) Tokens.BG_WHITE else Tokens.SURFACE)
        shape.setStroke(Tokens.dp(context, 1), Tokens.HAIRLINE)
        chip.setBackground(shape)
    }

    /** One flag as the picker shows it: key, type, the value TikTok asked for and the override. */
    private class FlagEntry(
        val key: String,
        val type: String,
        val appValue: String,
        val override: String?,
    ) {
        @Volatile private var summaryText: String? = null
        @Volatile private var loweredKey: String? = null
        @Volatile private var loweredSummary: String? = null

        fun summary(): String {
            var value = summaryText
            if (value == null) {
                value = flagSummary(type, appValue, override)
                summaryText = value
            }
            return value
        }

        fun lowerKey(): String {
            var value = loweredKey
            if (value == null) {
                value = lowerAsciiText(key)
                loweredKey = value
            }
            return value
        }

        fun lowerSummary(): String {
            var value = loweredSummary
            if (value == null) {
                value = lowerAsciiText(summary())
                loweredSummary = value
            }
            return value
        }
    }

    private class ScoredFlagEntry(
        val entry: FlagEntry,
        val score: Int,
        val order: Int,
    )

    /** Overridden flags first, then by key, so the ones in force are the ones on screen. */
    private fun flagEntries(): List<FlagEntry> {
        val cached = flagEntriesCache
        if (cached != null) return cached
        val entries = ArrayList<FlagEntry>()
        val seen = seenFlags()
        val overrides = overrideFlags()
        for (item in seen.entries) {
            val parts = splitFlag(item.value)
            if (parts == null) continue
            val override = overrides.get(item.key)
            entries.add(FlagEntry(item.key, parts[0], parts[1], override))
        }
        Collections.sort(entries, object : Comparator<FlagEntry> {
            override fun compare(left: FlagEntry, right: FlagEntry): Int {
                val leftSet = left.override != null
                val rightSet = right.override != null
                if (leftSet != rightSet) return if (leftSet) -1 else 1
                return compareIgnoreCaseText(left.key, right.key)
            }
        })
        flagEntriesCache = entries
        return entries
    }

    private fun renderFlags(results: LinearLayout, query: String) {
        try {
            renderFlagsUnsafe(results, query)
        } catch (t: Throwable) {
            Debug.print("flags: could not render the list: " + t)
        }
    }

    private fun renderFlagsUnsafe(results: LinearLayout, query: String) {
        val generation = ++flagGeneration
        val previous = flagSearchTask
        flagSearchTask = null
        if (previous != null) previous.cancel(false)
        val resetRow = flagResetRow
        if (resetRow != null) {
            resetRow.setVisibility(
                if (flagOverrideCount() > 0) View.VISIBLE else View.GONE,
            )
        }
        flagResults = results
        flagQuery = query
        flagShown = 0
        flagLoading = false
        flagFooter = null
        results.removeAllViews()
        val entries = flagEntries()
        if (entries.isEmpty()) {
            flagMatches = ArrayList<FlagEntry>()
            results.addView(
                searchNote(
                    "No flag recorded yet. Use TikTok for a while, then open this page again.",
                ),
            )
            return
        }
        if (query.length > 0) results.addView(searchNote("Searching..."))
        val wantedType = flagType
        flagSearchTask = FLAG_WORKER.submit(object : Runnable {
            override fun run() {
                var matches: List<FlagEntry> = ArrayList<FlagEntry>()
                try {
                    matches = computeFlagMatches(entries, query, wantedType)
                } catch (t: Throwable) {
                    Debug.print("flags: search failed: " + t)
                }
                val found = matches
                searchHandler.post(object : Runnable {
                    override fun run() {
                        finishFlagRender(generation, results, query, found)
                    }
                })
            }
        })
    }

    /** Scores and sorts on the worker thread; the UI thread only applies the finished list. */
    private fun computeFlagMatches(
        entries: List<FlagEntry>,
        query: String,
        wantedType: String,
    ): List<FlagEntry> {
        val needle = FuzzySearch.normalizeQuery(query)
        val matches = ArrayList<FlagEntry>()
        if (needle.length == 0) {
            var index = 0
            while (index < entries.size) {
                val entry = entries.get(index)
                index++
                if (flagTypeMatches(wantedType, entry.type)) matches.add(entry)
            }
            return matches
        }
        val ranked = ArrayList<ScoredFlagEntry>()
        var index = 0
        while (index < entries.size) {
            val entry = entries.get(index)
            if (flagTypeMatches(wantedType, entry.type)) {
                val score = FuzzySearch.scoreNormalized(
                    needle,
                    entry.lowerKey(),
                    entry.lowerSummary(),
                )
                if (score >= 0) ranked.add(ScoredFlagEntry(entry, score, index))
            }
            index++
        }
        Collections.sort(ranked, object : Comparator<ScoredFlagEntry> {
            override fun compare(left: ScoredFlagEntry, right: ScoredFlagEntry): Int {
                return compareRanked(left.score, left.order, right.score, right.order)
            }
        })
        index = 0
        while (index < ranked.size) {
            matches.add(ranked.get(index).entry)
            index++
        }
        return matches
    }

    private fun finishFlagRender(
        generation: Int,
        results: LinearLayout,
        query: String,
        matches: List<FlagEntry>,
    ) {
        if (generation != flagGeneration || results !== flagResults) return
        flagSearchTask = null
        flagMatches = matches
        flagShown = 0
        flagLoading = false
        flagFooter = null
        results.removeAllViews()
        val needle = FuzzySearch.normalizeQuery(query)
        if (matches.isEmpty()) {
            results.addView(
                searchNote(
                    if (needle.length == 0) {
                        "No flag of this type recorded yet."
                    } else {
                        "No flag matches \"" + trimText(query) + "\"."
                    },
                ),
            )
            return
        }
        loadFlagPage(generation)
    }

    private fun flagTypeMatches(wanted: String, actual: String): Boolean {
        if (wanted.length == 0) return true
        return wanted.equals(actual)
    }

    /** Adds the next pull of rows, a few per frame. */
    private fun loadFlagPage(generation: Int) {
        if (flagLoading || flagMatches == null || generation != flagGeneration) return
        val from = flagShown
        val matches = flagMatches
        if (matches == null) return
        val to = Math.min(from + FLAG_PAGE, matches.size)
        if (from >= to) {
            updateFlagFooter()
            return
        }
        val footer = flagFooter
        if (footer != null) {
            val parent = footer.parent
            if (parent is ViewGroup) parent.removeView(footer)
        }
        flagLoading = true
        fillFlags(generation, from, to)
    }

    private fun fillFlags(generation: Int, from: Int, end: Int) {
        if (generation != flagGeneration) return
        val results = flagResults
        val matches = flagMatches
        if (results == null || matches == null) return
        val next = Math.min(from + FLAG_CHUNK, end)
        var index = from
        while (index < next) {
            val entry = matches.get(index)
            results.addView(
                flagRow(
                    entry,
                    object : Runnable {
                        override fun run() {
                            flagEntriesCache = null
                            val currentResults = flagResults
                            if (currentResults != null) {
                                renderFlags(currentResults, flagQuery)
                            }
                        }
                    },
                ),
            )
            results.addView(divider(context))
            index++
        }
        if (next < end) {
            results.postOnAnimation(object : Runnable {
                override fun run() {
                    fillFlags(generation, next, end)
                }
            })
        } else {
            flagShown = end
            flagLoading = false
            updateFlagFooter()
        }
    }

    private fun updateFlagFooter() {
        val results = flagResults
        val matches = flagMatches
        if (results == null || matches == null) return
        val existing = flagFooter
        if (existing != null) {
            val parent = existing.parent
            if (parent is ViewGroup) parent.removeView(existing)
        }
        val text: String
        if (flagShown < matches.size) {
            text = "Showing " + flagShown + " of " + matches.size + " flags. Scroll for more."
        } else {
            text = matches.size.toString() + " flag" + (if (matches.size == 1) "" else "s") + "."
        }
        val footer = searchNote(text)
        flagFooter = footer
        results.addView(footer)
    }

    private fun flagRow(entry: FlagEntry, refresh: Runnable): View {
        val overridable = !"o".equals(entry.type)
        val row = RowView(
            context,
            entry.key,
            entry.summary(),
            if (overridable) chevron() else null,
        )
        row.capTitleWidth(0.62f)
        if (!overridable) return row
        row.setOnClickListener(object : View.OnClickListener {
            override fun onClick(view: View?) {
                FlagDialog.show(
                    context,
                    entry.key,
                    entry.type,
                    entry.appValue,
                    entry.override,
                    object : FlagDialog.OnValueListener {
                        override fun onValue(value: String?) {
                            if (value == null) {
                                removeFlagOverride(context, entry.key)
                            } else {
                                setFlagOverride(context, entry.key, value)
                            }
                            refreshFlags()
                        }
                    },
                )
            }
        })
        return row
    }

    /** Rebuilds the list after an override changed, from a fresh entry list. */
    private fun refreshFlags() {
        val results = flagResults
        if (results == null) return
        flagEntriesCache = null
        renderFlags(results, flagQuery)
    }

    private fun flagsResetRow(): View {
        val row = LinearLayout(context)
        row.setOrientation(LinearLayout.HORIZONTAL)
        row.setGravity(Gravity.END)
        row.setPadding(
            Tokens.dp(context, Tokens.SPACE_4),
            Tokens.dp(context, Tokens.SPACE_1),
            Tokens.dp(context, Tokens.SPACE_4),
            Tokens.dp(context, Tokens.SPACE_1),
        )
        row.addView(
            ActionView(
                context,
                "Reset all overrides",
                object : Runnable {
                    override fun run() {
                        Prompt.show(
                            context,
                            "Reset overrides",
                            "Every override is cleared and TikTok's own values return.",
                            "Reset",
                            object : Runnable {
                                override fun run() {
                                    clearAllFlagOverrides(context)
                                    refreshFlags()
                                }
                            },
                        )
                    }
                },
                true,
            ),
        )
        return row
    }

    private fun surfaceToggle(context: Context, surface: String): ToggleView {
        return toggle(
            context,
            HandleSettings.isSurfaceEnabled(context, surface),
            object : ToggleView.OnCheckedChangeListener {
                override fun onCheckedChanged(checked: Boolean) {
                    HandleSettings.setSurfaceEnabled(context, surface, checked)
                }
            },
        )
    }

    /** The index of the saved rate in the option list, or the default option when it is unknown. */
    private fun rateIndex(fps: Int): Int {
        var index = 0
        while (index < RefreshRateSettings.CHOICES.size) {
            if (RefreshRateSettings.CHOICES[index] == fps) return index
            index++
        }
        return 0
    }

    private fun toggle(
        context: Context,
        initial: Boolean,
        listener: ToggleView.OnCheckedChangeListener,
    ): ToggleView {
        val view = ToggleView(context)
        view.setChecked(initial)
        view.setOnCheckedChangeListener(listener)
        return view
    }
}

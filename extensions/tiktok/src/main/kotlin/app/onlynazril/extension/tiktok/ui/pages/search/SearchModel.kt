@file:Suppress("PLATFORM_CLASS_MAPPED_TO_KOTLIN")

package app.onlynazril.extension.tiktok.ui.pages.search

import java.util.ArrayList
import java.util.Collections
import java.util.Comparator

import app.onlynazril.extension.tiktok.ui.support.CATEGORY_ABOUT
import app.onlynazril.extension.tiktok.ui.support.CATEGORY_CONTENT
import app.onlynazril.extension.tiktok.ui.support.CATEGORY_DOWNLOAD
import app.onlynazril.extension.tiktok.ui.support.CATEGORY_FEED
import app.onlynazril.extension.tiktok.ui.support.CATEGORY_MISC
import app.onlynazril.extension.tiktok.ui.support.CATEGORY_PRIVACY
import app.onlynazril.extension.tiktok.ui.support.FuzzySearch
import app.onlynazril.extension.tiktok.ui.support.compareRanked
import app.onlynazril.extension.tiktok.ui.support.lowerAsciiText

/** A search never needs more rows than the screen holds; the cap keeps a bad query cheap. */
internal const val SEARCH_RESULT_LIMIT = 80

/** One indexable setting row, with its lowered keys precomputed for ranking. */
internal class SearchEntry(
    val id: Long,
    val category: String,
    val title: String,
    val summary: String?,
) {
    private val lowerTitle = lowerAsciiText(title)
    private val lowerSummary = if (summary == null) null else lowerAsciiText(summary)

    fun score(needle: String): Int {
        return FuzzySearch.scoreNormalized(needle, lowerTitle, lowerSummary)
    }
}

private class ScoredSearchEntry(
    val entry: SearchEntry,
    val score: Int,
    val order: Int,
)

/** Shared generation token read by the worker, so stale searches stop early. */
internal class SearchGeneration {
    @Volatile var value = 0

    fun next(): Int {
        value++
        return value
    }

    fun matches(generation: Int): Boolean = generation == value
}

private fun addEntry(
    out: ArrayList<SearchEntry>,
    category: String,
    title: String,
    summary: String?,
) {
    out.add(SearchEntry(out.size.toLong(), category, title, summary))
}

private fun addFeedEntries(out: ArrayList<SearchEntry>) {
    addEntry(
        out,
        CATEGORY_FEED,
        "Handle stamp",
        "Only the @handle. The region and the post time have their own switches below.",
    )
    addEntry(
        out,
        CATEGORY_FEED,
        "Copy handle on hold",
        "Hold the name on a feed video or comment to copy its handle. Off leaves the hold to TikTok.",
    )
    addEntry(
        out,
        CATEGORY_FEED,
        "Feed videos",
        "The author line, the region and the post time in the feed.",
    )
    addEntry(
        out,
        CATEGORY_FEED,
        "Comments",
        "Comment authors and their region.",
    )
    addEntry(
        out,
        CATEGORY_FEED,
        "Display country",
        "Show the country after the time. Off hides it; Code is the two-letter code; Name follows the app language.",
    )
    addEntry(
        out,
        CATEGORY_FEED,
        "Compact time units",
        "Remove the space between the number and the unit: 2h, 2mnt. Off keeps the language's own spacing.",
    )
    addEntry(
        out,
        CATEGORY_FEED,
        "Custom pattern",
        "A SimpleDateFormat pattern, checked against a real date before it is saved.",
    )
    addEntry(
        out,
        CATEGORY_FEED,
        "Date format",
        "How a post or comment older than a week is written. Auto follows the app language and adds the year once the post is from another year; Custom asks for a pattern right below.",
    )
    addEntry(
        out,
        CATEGORY_FEED,
        "Hour in dates",
        "Show the hour and minute next to the date, on a post and on a comment, once it is four weeks old. Recent items keep their relative age.",
    )
    addEntry(
        out,
        CATEGORY_FEED,
        "Post time",
        "Show when the video was posted, even when TikTok hides it. Comments are dated the same way. Off leaves comments as TikTok wrote them and removes the time in the feed, including TikTok's own. Other languages use CLDR wording, so the text may differ slightly from TikTok's own.",
    )
    addEntry(
        out,
        CATEGORY_FEED,
        "Remove ads",
        "Drop ads and promotional-music posts from the feed.",
    )
    addEntry(
        out,
        CATEGORY_FEED,
        "Filter survey cards",
        "Hide TikTok's survey cards from the feed.",
    )
    addEntry(
        out,
        CATEGORY_FEED,
        "Filter LIVE",
        "Hide LIVE videos and the LIVE entry from the feed.",
    )
    addEntry(
        out,
        CATEGORY_FEED,
        "Filter drama",
        "Hide mini-drama and series videos from the feed.",
    )
    addEntry(
        out,
        CATEGORY_FEED,
        "Filter TikTok Shop posts",
        "Hide videos with TikTok Shop product or shop anchors from the feed.",
    )
    addEntry(
        out,
        CATEGORY_FEED,
        "Min/Max views",
        "Hide videos outside this play-count range from feed and local cache. Set the range to turn it on.",
    )
    addEntry(
        out,
        CATEGORY_FEED,
        "Min/Max likes",
        "Hide videos outside this digg-count range from feed and local cache. Set the range to turn it on.",
    )
    addEntry(
        out,
        CATEGORY_FEED,
        "Always show seekbar",
        "Show the seekbar on every video, not only long ones.",
    )
    addEntry(
        out,
        CATEGORY_FEED,
        "Zoom out video and photos",
        "Fit the whole video or photo instead of center-cropping it. The scale row shrinks that fitted frame by up to 10%.",
    )
    addEntry(
        out,
        CATEGORY_FEED,
        "Zoom-out scale",
        "Size of the fitted video: 100% keeps the exact fit, 90% makes it 0.9x that size (10% smaller).",
    )
    addEntry(
        out,
        CATEGORY_FEED,
        "Vertical position",
        "Where the fitted video or photo sits inside the player, clear of the status and navigation bars. Top is the default; TikTok default leaves placement to TikTok.",
    )
    addEntry(
        out,
        CATEGORY_FEED,
        "Resume playback",
        "Continue a video from where you stopped. The position is the one TikTok keeps; a video that reached its end starts over.",
    )
    addEntry(
        out,
        CATEGORY_FEED,
        "Skip from start",
        "Seconds before a stored position is used.",
    )
    addEntry(
        out,
        CATEGORY_FEED,
        "Skip from end",
        "Seconds before the end that are not resumed.",
    )
    addEntry(
        out,
        CATEGORY_FEED,
        "Speed up only",
        "A hold on the like or comment button speeds the video up without liking it or opening its comments. A tap still does both.",
    )
    addEntry(
        out,
        CATEGORY_FEED,
        "Disable image search on pause",
        "Hide the image-search entries while a video is paused. Off restores TikTok's entries.",
    )
    addEntry(
        out,
        CATEGORY_FEED,
        "Hide feed search suggestion",
        "Hide the Search \u00b7 <query> bar TikTok adds under a video in the feed. Off restores it.",
    )
}

private fun addContentEntries(out: ArrayList<SearchEntry>) {
    addEntry(
        out,
        CATEGORY_CONTENT,
        "Copy without username",
        "Copy a comment's own text and leave the username in front of it out.",
    )
    addEntry(
        out,
        CATEGORY_CONTENT,
        "Always auto-translate comments",
        "Translate comments as they load with TikTok's own translator.",
    )
    addEntry(
        out,
        CATEGORY_CONTENT,
        "Profile background",
        "Set a static image or a video as the profile background, on accounts TikTok has not rolled it out to. You may not see it on your own profile; only other people do when they open it. Pick an image you are happy to publish, or choose one from your posts.",
    )
    addEntry(
        out,
        CATEGORY_CONTENT,
        "Custom font",
        "Render TikTok's own text with an imported font file.",
    )
    addEntry(
        out,
        CATEGORY_CONTENT,
        "Import a font file",
        "Pick a .ttf or .otf. It is copied into the app's own files.",
    )
}

private fun addPrivacyEntries(out: ArrayList<SearchEntry>) {
    addEntry(
        out,
        CATEGORY_PRIVACY,
        "Hide CAPTCHA popups",
        "Skip the risk-control puzzle while browsing. Account verification (login, SMS, two-factor) is never hidden.",
    )
    addEntry(
        out,
        CATEGORY_PRIVACY,
        "Remove contacts access popup",
        "Stops the contacts access and Facebook friends/email prompts.",
    )
}

private fun addDownloadEntries(out: ArrayList<SearchEntry>) {
    addEntry(
        out,
        CATEGORY_DOWNLOAD,
        "Download",
        "Fetch the media from the share sheet. Each part below has its own switch.",
    )
    addEntry(
        out,
        CATEGORY_DOWNLOAD,
        "No watermark",
        "Take the address that carries no watermark.",
    )
    addEntry(
        out,
        CATEGORY_DOWNLOAD,
        "Every share sheet",
        "Offer the row for a video as well, not only for a photo post.",
    )
    addEntry(
        out,
        CATEGORY_DOWNLOAD,
        "Best quality",
        "Take the highest quality among the variants this feed carries, not the highest the server has: a lower one is possible when the feed omits the top.",
    )
}

private fun addMiscEntries(out: ArrayList<SearchEntry>) {
    addEntry(
        out,
        CATEGORY_MISC,
        "Hold to open Tweaks",
        "Long-press this bottom-bar tab to open Tweaks. Applies immediately.",
    )
    addEntry(
        out,
        CATEGORY_MISC,
        "Avatar on the left",
        "Forces the full profile left-alignment flag set so the picture and info block stay on the left.",
    )
    addEntry(
        out,
        CATEGORY_MISC,
        "Improve app startup",
        "Forces the startup and splash flags: skips the live splash and splash ads, and enables the feed queue buffer optimization. Takes effect after a restart.",
    )
    addEntry(
        out,
        CATEGORY_MISC,
        "Lite mode startup boost",
        "Forces exp_lite_mode_config=511, enabling every TikTok lite mode downgrade. May speed cold start and background tasks, but can hide or simplify app features. Off by default; takes effect after a restart.",
    )
    addEntry(
        out,
        CATEGORY_MISC,
        "Unlock comment media",
        "Forces TikTok's comment photo, live photo, multi-photo and sticker flags. Photo uploads use higher quality. Off by default; takes effect after a restart.",
    )
    addEntry(
        out,
        CATEGORY_MISC,
        "3x playback speed",
        "Forces TikTok's 3x speed and long-press speed-up flags. Off by default; takes effect after a restart.",
    )
    addEntry(
        out,
        CATEGORY_MISC,
        "HD and 4K creator upload",
        "Forces HD/4K import and recording, high-quality video, long video, auto captions and direct source upload flags. Larger files and uploads may be heavier. Off by default; takes effect after a restart.",
    )
    addEntry(
        out,
        CATEGORY_MISC,
        "Improve search animation",
        "Open videos from search results with a smoother, or quicker transition.",
    )
    addEntry(
        out,
        CATEGORY_MISC,
        "Keep screen on",
        "Keep the display awake while TikTok is open. Off returns the system screen timeout.",
    )
    addEntry(
        out,
        CATEGORY_MISC,
        "App refresh rate",
        "Ask the app for a fixed rate. Default leaves the choice to Android and TikTok.",
    )
    addEntry(
        out,
        CATEGORY_MISC,
        "Keep the refresh rate",
        "Stops TikTok from lowering the screen's refresh rate. The fixed app rate above wins while set.",
    )
    addEntry(
        out,
        CATEGORY_MISC,
        "Feature flags",
        "View and override the flags TikTok has asked for.",
    )
    addEntry(
        out,
        CATEGORY_MISC,
        "Export settings",
        "Save every setting and the imported fonts to a JSON file.",
    )
    addEntry(
        out,
        CATEGORY_MISC,
        "Import settings",
        "Load settings and the imported fonts from a JSON file.",
    )
    addEntry(
        out,
        CATEGORY_MISC,
        "Reset to defaults",
        "Every switch in this bundle goes back to its default. This cannot be undone.",
    )
}

private fun addAboutEntries(out: ArrayList<SearchEntry>) {
    addEntry(
        out,
        CATEGORY_ABOUT,
        "Verbose diagnostics",
        "On, the extension logs every line, the app frames and the higher budgets. Off, it writes nothing. Costs CPU; off by default.",
    )
}

/** Builds the complete immutable index; imported font names are searchable content rows. */
internal fun buildSearchIndex(fontNames: List<String>): List<SearchEntry> {
    val entries = ArrayList<SearchEntry>()
    addFeedEntries(entries)
    addContentEntries(entries)
    var fontIndex = 0
    while (fontIndex < fontNames.size) {
        val name = fontNames.get(fontIndex)
        fontIndex++
        addEntry(entries, CATEGORY_CONTENT, name, "Imported custom font.")
    }
    addPrivacyEntries(entries)
    addDownloadEntries(entries)
    addMiscEntries(entries)
    addAboutEntries(entries)
    return Collections.unmodifiableList(entries)
}

/**
 * Ranks the entries for one query. Returns null when a newer search or page close makes the
 * token stale, so the caller can drop the result without touching UI state.
 */
internal fun computeSearchResults(
    entries: List<SearchEntry>,
    query: String,
    limit: Int,
    generation: Int,
    isCurrent: SearchGeneration,
): List<SearchEntry>? {
    if (!isCurrent.matches(generation)) return null
    val needle = FuzzySearch.normalizeQuery(query)
    if (needle.length == 0 || limit <= 0) return Collections.emptyList()
    val ranked = ArrayList<ScoredSearchEntry>()
    var index = 0
    while (index < entries.size) {
        if ((index and 63) == 0 && !isCurrent.matches(generation)) return null
        val entry = entries.get(index)
        index++
        val score = entry.score(needle)
        if (score >= 0) ranked.add(ScoredSearchEntry(entry, score, index - 1))
    }
    if (!isCurrent.matches(generation)) return null
    Collections.sort(ranked, object : Comparator<ScoredSearchEntry> {
        override fun compare(left: ScoredSearchEntry, right: ScoredSearchEntry): Int {
            return compareRanked(left.score, left.order, right.score, right.order)
        }
    })
    val end = Math.min(ranked.size, limit)
    val results = ArrayList<SearchEntry>(end)
    index = 0
    while (index < end) {
        results.add(ranked.get(index).entry)
        index++
    }
    return Collections.unmodifiableList(results)
}

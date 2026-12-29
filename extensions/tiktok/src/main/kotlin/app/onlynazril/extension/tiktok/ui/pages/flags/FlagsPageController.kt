@file:Suppress("PLATFORM_CLASS_MAPPED_TO_KOTLIN")

package app.onlynazril.extension.tiktok.ui.pages.flags

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.widget.LinearLayout
import android.widget.ListView

import java.util.ArrayList
import java.util.Collections
import java.util.HashMap
import java.util.LinkedHashMap
import java.util.concurrent.Future

import app.onlynazril.extension.tiktok.internal.Debug
import app.onlynazril.extension.tiktok.ui.shell.PageSession
import app.onlynazril.extension.tiktok.ui.support.FuzzySearch
import app.onlynazril.extension.tiktok.ui.support.trimText
import app.onlynazril.extension.tiktok.settings.clearOverrides as clearAllFlagOverrides
import app.onlynazril.extension.tiktok.settings.overrideCount as flagOverrideCount
import app.onlynazril.extension.tiktok.settings.removeOverride as removeFlagOverride
import app.onlynazril.extension.tiktok.settings.setOverride as setFlagOverride

private const val FLAG_SEARCH_DEBOUNCE_MS = 300L
private const val FLAG_SEARCH_CACHE_MAX = 32

/**
 * Owns the flag picker's data and async work. Every visible change goes through one immutable
 * [FlagsUiState] snapshot that [FlagsPageView] renders.
 */
internal class FlagsPageController(
    private val context: Context,
    header: LinearLayout,
    list: ListView,
) : FlagsViewListener, PageSession {
    private val handler = Handler(Looper.getMainLooper())
    private val generation = FlagSearchGeneration()
    private val view = FlagsPageView(context, header, list, this)
    private val searchCache = LinkedHashMap<String, List<FlagEntry>>(16, 0.75f, true)

    @Volatile private var closing = false
    private var pendingSearch: Runnable? = null
    private var searchTask: Future<*>? = null
    private var indexTask: Future<*>? = null
    private var entriesCache: ArrayList<FlagEntry>? = null
    private var entriesByType: HashMap<String, ArrayList<FlagEntry>>? = null
    private var overrideCount = 0
    private var uiState = flagsLoadingState("", "", 0)
    private var started = false

    override fun start() {
        if (closing || started) return
        started = true
        overrideCount = flagOverrideCount()
        render(flagsLoadingState(uiState.query, uiState.type, overrideCount))
        loadIndex()
    }

    override fun pause() {
        if (closing) return
        cancelWork()
        val load = indexTask
        indexTask = null
        if (load != null) load.cancel(false)
    }

    override fun resume() {
        if (closing) return
        if (entriesCache == null) {
            loadIndex()
            render(uiState)
            return
        }
        if (uiState.phase == FLAGS_PHASE_LOADING) {
            onFlagQueryChanged(uiState.query)
            return
        }
        render(uiState)
    }

    override fun close() {
        closing = true
        generation.next()
        cancelPendingSearch()
        val search = searchTask
        searchTask = null
        if (search != null) search.cancel(false)
        val index = indexTask
        indexTask = null
        if (index != null) index.cancel(false)
        handler.removeCallbacksAndMessages(null)
    }

    private fun render(state: FlagsUiState) {
        uiState = state
        view.render(state)
    }

    override fun onFlagTypeSelected(type: String) {
        if (closing) return
        val query = uiState.query
        val token = cancelWork()
        if (entriesCache == null) {
            render(flagsLoadingState(query, type, overrideCount))
            return
        }
        if (query.length == 0) {
            applyMatches(query, type, flagEntriesOfType(type))
            return
        }
        val cached = searchCache.get(searchKey(type, query))
        if (cached != null) {
            applyMatches(query, type, cached)
            return
        }
        render(flagsLoadingState(query, type, overrideCount))
        submitSearch(query, type, token)
    }

    override fun onFlagQueryChanged(query: String) {
        if (closing) return
        val type = uiState.type
        val token = cancelWork()
        if (entriesCache == null) {
            render(flagsLoadingState(query, type, overrideCount))
            return
        }
        if (query.length == 0) {
            applyMatches(query, type, flagEntriesOfType(type))
            return
        }
        val cached = searchCache.get(searchKey(type, query))
        if (cached != null) {
            applyMatches(query, type, cached)
            return
        }
        render(flagsLoadingState(query, type, overrideCount))
        val job = object : Runnable {
            override fun run() {
                pendingSearch = null
                if (closing || !generation.matches(token)) return
                submitSearch(query, type, token)
            }
        }
        pendingSearch = job
        handler.postDelayed(job, FLAG_SEARCH_DEBOUNCE_MS)
    }

    private fun cancelPendingSearch() {
        val pending = pendingSearch
        pendingSearch = null
        if (pending != null) handler.removeCallbacks(pending)
    }

    private fun cancelWork(): Int {
        cancelPendingSearch()
        val previous = searchTask
        searchTask = null
        if (previous != null) previous.cancel(false)
        return generation.next()
    }

    private fun loadIndex() {
        val task = FLAG_WORKER.submit(object : Runnable {
            override fun run() {
                var index: FlagIndex? = null
                try {
                    index = buildFlagIndex()
                } catch (t: Throwable) {
                    Debug.print("flags: index failed: " + t)
                }
                val built = index
                handler.post(object : Runnable {
                    override fun run() {
                        if (closing) return
                        indexTask = null
                        installIndex(built)
                        onIndexReady()
                    }
                })
            }
        })
        indexTask = task
    }

    private fun installIndex(index: FlagIndex?) {
        if (index == null) {
            entriesCache = ArrayList<FlagEntry>()
            entriesByType = HashMap<String, ArrayList<FlagEntry>>()
            return
        }
        entriesCache = index.entries
        entriesByType = index.byType
    }

    private fun reloadIndex() {
        cancelWork()
        val index = indexTask
        indexTask = null
        if (index != null) index.cancel(false)
        entriesCache = null
        entriesByType = null
        searchCache.clear()
        overrideCount = flagOverrideCount()
        render(flagsLoadingState(uiState.query, uiState.type, overrideCount))
        loadIndex()
    }

    private fun onIndexReady() {
        if (closing) return
        val query = uiState.query
        val type = uiState.type
        val entries = entriesCache
        if (entries == null || entries.isEmpty()) {
            applyMatches(query, type, Collections.emptyList<FlagEntry>())
            return
        }
        val token = cancelWork()
        if (query.length == 0) {
            applyMatches(query, type, flagEntriesOfType(type))
            return
        }
        val cached = searchCache.get(searchKey(type, query))
        if (cached != null) {
            applyMatches(query, type, cached)
            return
        }
        render(flagsLoadingState(query, type, overrideCount))
        submitSearch(query, type, token)
    }

    private fun submitSearch(
        query: String,
        wantedType: String,
        token: Int,
    ) {
        val entries = entriesCache
        if (entries == null) {
            render(flagsLoadingState(query, wantedType, overrideCount))
            return
        }
        val task = FLAG_WORKER.submit(object : Runnable {
            override fun run() {
                var matches: List<FlagEntry>? = null
                try {
                    matches = computeFlagMatches(entries, query, wantedType, token, generation)
                } catch (t: Throwable) {
                    Debug.print("flags: search failed: " + t)
                }
                val found = matches
                if (found == null) return
                handler.post(object : Runnable {
                    override fun run() {
                        if (closing || !generation.matches(token)) return
                        searchTask = null
                        rememberSearch(searchKey(wantedType, query), found)
                        applyMatches(query, wantedType, found)
                    }
                })
            }
        })
        searchTask = task
    }

    private fun applyMatches(query: String, type: String, matches: List<FlagEntry>) {
        if (closing) return
        searchTask = null
        if (matches.isEmpty()) {
            val entries = entriesCache
            val needle = FuzzySearch.normalizeQuery(query)
            val message = if (needle.length == 0) {
                if (entries == null || entries.isEmpty()) {
                    "No flag recorded yet. Use TikTok for a while, then open this page again."
                } else {
                    "No flag of this type recorded yet."
                }
            } else {
                "No flag matches \"" + trimText(query) + "\"."
            }
            render(flagsEmptyState(query, type, message, overrideCount))
            return
        }
        render(flagsContentState(query, type, matches, overrideCount))
    }

    private fun searchKey(type: String, query: String): String = type + "\u0000" + query

    private fun rememberSearch(key: String, matches: List<FlagEntry>) {
        if (searchCache.size >= FLAG_SEARCH_CACHE_MAX) {
            val iterator = searchCache.entries.iterator()
            if (iterator.hasNext()) {
                iterator.next()
                iterator.remove()
            }
        }
        searchCache.put(key, matches)
    }

    private fun flagEntriesOfType(type: String): List<FlagEntry> {
        val entries: List<FlagEntry>? = entriesByType?.get(type)
        return entries ?: Collections.emptyList<FlagEntry>()
    }

    override fun onFlagClicked(entry: FlagEntry) {
        if (closing) return
        FlagDialog.show(
            context,
            entry.key,
            entry.type,
            entry.appValue,
            entry.override,
            object : FlagDialog.OnValueListener {
                override fun onValue(value: String?) {
                    if (closing) return
                    if (value == null) {
                        removeFlagOverride(context, entry.key)
                    } else {
                        setFlagOverride(context, entry.key, value)
                    }
                    onOverrideChanged(entry, value)
                }
            },
        )
    }

    override fun onResetOverridesConfirmed() {
        if (closing) return
        clearAllFlagOverrides(context)
        overrideCount = flagOverrideCount()
        reloadIndex()
    }

    private fun onOverrideChanged(entry: FlagEntry, value: String?) {
        // Invalidate running work before publishing a new immutable entry/list snapshot.
        val token = cancelWork()
        val updated = entry.withOverride(value)
        overrideCount = flagOverrideCount()
        val entries = entriesCache
        if (entries == null) {
            reloadIndex()
            return
        }
        if (updated !== entry) {
            val nextEntries = replaceSortedEntry(entries, entry, updated)
            entriesCache = nextEntries
            entriesByType?.put("", nextEntries)
            val typed = entriesByType?.get(entry.type)
            if (typed != null && typed !== nextEntries) {
                entriesByType?.put(entry.type, replaceSortedEntry(typed, entry, updated))
            }
        }
        searchCache.clear()
        val query = uiState.query
        val type = uiState.type
        if (query.length == 0) {
            applyMatches(query, type, flagEntriesOfType(type))
            return
        }
        val current = uiState.matches
        if (current.isEmpty()) {
            render(flagsEmptyState(query, type, uiState.message, overrideCount))
        } else {
            val matches = replaceMatchEntry(current, entry.key, updated)
            render(flagsContentState(query, type, matches, overrideCount))
        }
        submitSearch(query, type, token)
    }
}

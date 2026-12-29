@file:Suppress("PLATFORM_CLASS_MAPPED_TO_KOTLIN")

package app.onlynazril.extension.tiktok.ui.pages.search

import android.content.Context
import android.os.Handler
import android.os.Looper

import java.util.LinkedHashMap
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.Future

import app.onlynazril.extension.tiktok.internal.Debug
import app.onlynazril.extension.tiktok.ui.pages.support.StateController
import app.onlynazril.extension.tiktok.ui.support.FuzzySearch
import app.onlynazril.extension.tiktok.ui.support.trimText
import app.onlynazril.extension.tiktok.settings.list as fontNames

private const val SEARCH_DEBOUNCE_MS = 200L
private const val SEARCH_CACHE_MAX = 32

private val SEARCH_WORKER: ExecutorService = Executors.newSingleThreadExecutor { runnable ->
    val thread = Thread(runnable, "tiktokhandle-settings-search")
    thread.isDaemon = true
    thread
}

internal interface SearchQueryListener {
    fun onQueryChanged(query: String)
}

/**
 * Owns the search index, debounce, worker and immutable result snapshots. Navigation stays in
 * the view/shell pair, so the controller only answers query events.
 */
internal class SearchController(context: Context) :
    StateController<SearchUiState>(context),
    SearchQueryListener {

    private val handler = Handler(Looper.getMainLooper())
    private val generation = SearchGeneration()
    private val cache = LinkedHashMap<String, List<SearchEntry>>(16, 0.75f, true)

    @Volatile
    private var index: List<SearchEntry>? = null
    private var pendingSearch: Runnable? = null
    private var searchTask: Future<*>? = null
    private var indexTask: Future<*>? = null
    private var uiState = searchIdleState("")

    override fun onStarted() {
        loadIndex()
    }

    override fun onPaused() {
        if (closing) return
        cancelWork()
        val load = indexTask
        indexTask = null
        if (load != null) load.cancel(false)
    }

    override fun onResumed() {
        if (closing) return
        if (index == null) {
            loadIndex()
            return
        }
        if (uiState.phase == SEARCH_PHASE_LOADING) onQueryChanged(uiState.query)
    }

    override fun close() {
        super.close()
        generation.next()
        cancelPendingSearch()
        val search = searchTask
        searchTask = null
        if (search != null) search.cancel(false)
        val load = indexTask
        indexTask = null
        if (load != null) load.cancel(false)
        handler.removeCallbacksAndMessages(null)
    }

    override fun readState(): SearchUiState = uiState

    override fun onQueryChanged(query: String) {
        if (closing) return
        val token = cancelWork()
        val currentIndex = index
        if (currentIndex == null) {
            render(searchLoadingState(query))
            loadIndex()
            return
        }
        val needle = FuzzySearch.normalizeQuery(query)
        if (needle.length == 0) {
            render(searchIdleState(query))
            return
        }
        val cached = cache.get(needle)
        if (cached != null) {
            applyResults(query, cached)
            return
        }
        render(searchLoadingState(query))
        scheduleSearch(query, token, SEARCH_DEBOUNCE_MS)
    }

    private fun loadIndex() {
        if (closing || index != null || indexTask != null) return
        val task = SEARCH_WORKER.submit(object : Runnable {
            override fun run() {
                var built: List<SearchEntry>? = null
                try {
                    built = buildSearchIndex(fontNames(context))
                } catch (t: Throwable) {
                    Debug.print("search: index failed: " + t)
                }
                val ready = built
                handler.post(object : Runnable {
                    override fun run() {
                        if (closing) return
                        indexTask = null
                        installIndex(ready)
                        onIndexReady()
                    }
                })
            }
        })
        indexTask = task
    }

    private fun installIndex(ready: List<SearchEntry>?) {
        if (ready == null) {
            index = null
            return
        }
        index = ready
    }

    private fun onIndexReady() {
        if (closing) return
        val query = uiState.query
        val currentIndex = index
        if (currentIndex == null) {
            if (FuzzySearch.normalizeQuery(query).length == 0) {
                render(searchIdleState(query))
            } else {
                render(searchErrorState(query, "Search is unavailable right now. Type again to retry."))
            }
            return
        }
        val token = cancelWork()
        val needle = FuzzySearch.normalizeQuery(query)
        if (needle.length == 0) {
            render(searchIdleState(query))
            return
        }
        val cached = cache.get(needle)
        if (cached != null) {
            applyResults(query, cached)
            return
        }
        render(searchLoadingState(query))
        scheduleSearch(query, token, 0L)
    }

    private fun scheduleSearch(query: String, token: Int, delayMs: Long) {
        if (delayMs <= 0L) {
            submitSearch(query, token)
            return
        }
        val job = object : Runnable {
            override fun run() {
                pendingSearch = null
                if (closing || !generation.matches(token)) return
                submitSearch(query, token)
            }
        }
        pendingSearch = job
        handler.postDelayed(job, delayMs)
    }

    private fun submitSearch(query: String, token: Int) {
        val currentIndex = index
        if (currentIndex == null) {
            render(searchLoadingState(query))
            return
        }
        val task = SEARCH_WORKER.submit(object : Runnable {
            override fun run() {
                var matches: List<SearchEntry>? = null
                try {
                    matches = computeSearchResults(
                        currentIndex,
                        query,
                        SEARCH_RESULT_LIMIT,
                        token,
                        generation,
                    )
                } catch (t: Throwable) {
                    Debug.print("search: search failed: " + t)
                }
                val found = matches
                if (found == null) return
                handler.post(object : Runnable {
                    override fun run() {
                        if (closing || !generation.matches(token)) return
                        searchTask = null
                        rememberSearch(FuzzySearch.normalizeQuery(query), found)
                        applyResults(query, found)
                    }
                })
            }
        })
        searchTask = task
    }

    private fun applyResults(query: String, results: List<SearchEntry>) {
        if (closing) return
        if (results.isEmpty()) {
            render(searchEmptyState(query, "No setting matches \"" + trimText(query) + "\"."))
            return
        }
        render(searchResultsState(query, results))
    }

    private fun render(state: SearchUiState) {
        if (closing) return
        uiState = state
        publish(state)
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

    private fun rememberSearch(key: String, results: List<SearchEntry>) {
        if (key.length == 0) return
        if (cache.size >= SEARCH_CACHE_MAX) {
            val iterator = cache.entries.iterator()
            if (iterator.hasNext()) {
                iterator.next()
                iterator.remove()
            }
        }
        cache.put(key, results)
    }
}

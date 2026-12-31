package app.onlynazril.extension.tiktok.ui.pages.search

import java.util.Collections

import junit.framework.TestCase.assertEquals
import junit.framework.TestCase.assertNotNull
import junit.framework.TestCase.assertNull
import junit.framework.TestCase.assertTrue
import org.junit.Test

import app.onlynazril.extension.tiktok.ui.support.CATEGORY_CONTENT

class SearchModelTest {
    @Test
    fun indexContainsAllBaseCategoryRows() {
        val index = buildSearchIndex(Collections.emptyList<String>())

        assertEquals(54, index.size)
        assertEquals("Handle stamp", index.get(0).title)
        assertEquals("Verbose diagnostics", index.get(53).title)
    }

    @Test
    fun importedFontsAreIndexedAsContentRows() {
        val fonts = Collections.singletonList("MyFont.ttf")
        val index = buildSearchIndex(fonts)
        val generation = SearchGeneration()

        val results = computeSearchResults(index, "myfont", 80, generation.value, generation)
        assertNotNull(results)
        var found: SearchEntry? = null
        var resultIndex = 0
        while (results != null && resultIndex < results.size) {
            val entry = results.get(resultIndex)
            resultIndex++
            if ("MyFont.ttf".equals(entry.title)) found = entry
        }
        assertNotNull(found)
        assertEquals(CATEGORY_CONTENT, found?.category)
    }

    @Test
    fun summaryOnlyMatchFindsTheRow() {
        val index = buildSearchIndex(Collections.emptyList<String>())
        val generation = SearchGeneration()

        val results = computeSearchResults(index, "two-factor", 80, generation.value, generation)
        assertNotNull(results)
        assertTrue(results != null && results.size == 1)
        assertEquals("Hide CAPTCHA popups", results?.get(0)?.title)
    }

    @Test
    fun exactTitleRanksBeforeSummaryMatches() {
        val index = buildSearchIndex(Collections.emptyList<String>())
        val generation = SearchGeneration()

        val results = computeSearchResults(index, "download", 80, generation.value, generation)
        assertNotNull(results)
        assertEquals("Download", results?.get(0)?.title)
    }

    @Test
    fun blankQueryAndResultLimitAreHandled() {
        val index = buildSearchIndex(Collections.emptyList<String>())
        val generation = SearchGeneration()

        val blank = computeSearchResults(index, "   ", 80, generation.value, generation)
        assertNotNull(blank)
        assertEquals(0, blank?.size)

        val limited = computeSearchResults(index, "e", 3, generation.value, generation)
        assertNotNull(limited)
        assertEquals(3, limited?.size)
    }

    @Test
    fun staleGenerationAbortsRanking() {
        val index = buildSearchIndex(Collections.emptyList<String>())
        val generation = SearchGeneration()
        val token = generation.next()
        generation.next()

        assertNull(computeSearchResults(index, "download", 80, token, generation))
        assertNull(computeSearchResults(index, "", 80, token, generation))
    }

    @Test
    fun stateFactoriesExposeExplicitPhases() {
        val index = buildSearchIndex(Collections.emptyList<String>())
        val results = computeSearchResults(index, "download", 80, 0, SearchGeneration())
        assertNotNull(results)

        val resultsState = searchResultsState("download", results ?: Collections.emptyList())
        assertEquals(SEARCH_PHASE_RESULTS, resultsState.phase)
        assertTrue(resultsState.results.size > 0)
        assertEquals(SEARCH_PHASE_IDLE, searchIdleState("").phase)
        assertEquals(SEARCH_PHASE_LOADING, searchLoadingState("d").phase)
        assertEquals(SEARCH_PHASE_EMPTY, searchEmptyState("zzz", "No match").phase)
        assertEquals(SEARCH_PHASE_ERROR, searchErrorState("d", "Failed").phase)
    }
}

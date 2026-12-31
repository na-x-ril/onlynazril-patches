package app.onlynazril.extension.tiktok.ui.pages.search

internal const val SEARCH_PHASE_IDLE = 0
internal const val SEARCH_PHASE_LOADING = 1
internal const val SEARCH_PHASE_RESULTS = 2
internal const val SEARCH_PHASE_EMPTY = 3
internal const val SEARCH_PHASE_ERROR = 4

/** Immutable snapshot the search renderer reads; the controller owns all transitions. */
internal data class SearchUiState(
    val phase: Int,
    val query: String,
    val results: List<SearchEntry>,
    val message: String,
)

private fun immutableResults(results: List<SearchEntry>): List<SearchEntry> {
    if (results.isEmpty()) return emptyList()
    return results.toList()
}

internal fun searchIdleState(query: String): SearchUiState {
    return SearchUiState(
        SEARCH_PHASE_IDLE,
        query,
        emptyList(),
        "Type a name, or a word from a description.",
    )
}

internal fun searchLoadingState(query: String): SearchUiState {
    return SearchUiState(
        SEARCH_PHASE_LOADING,
        query,
        emptyList(),
        "Searching...",
    )
}

internal fun searchResultsState(query: String, results: List<SearchEntry>): SearchUiState {
    return SearchUiState(
        SEARCH_PHASE_RESULTS,
        query,
        immutableResults(results),
        "",
    )
}

internal fun searchEmptyState(query: String, message: String): SearchUiState {
    return SearchUiState(
        SEARCH_PHASE_EMPTY,
        query,
        emptyList(),
        message,
    )
}

internal fun searchErrorState(query: String, message: String): SearchUiState {
    return SearchUiState(
        SEARCH_PHASE_ERROR,
        query,
        emptyList(),
        message,
    )
}

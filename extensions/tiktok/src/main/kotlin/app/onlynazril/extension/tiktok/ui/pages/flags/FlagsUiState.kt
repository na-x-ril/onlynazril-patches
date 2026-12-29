package app.onlynazril.extension.tiktok.ui.pages.flags

internal const val FLAGS_PHASE_LOADING = 0
internal const val FLAGS_PHASE_CONTENT = 1
internal const val FLAGS_PHASE_EMPTY = 2

/** Immutable snapshot the flags renderer reads; the controller owns all transitions. */
internal data class FlagsUiState(
    val phase: Int,
    val query: String,
    val type: String,
    val matches: List<FlagEntry>,
    val message: String,
    val total: Int,
    val overrideCount: Int,
)

private fun immutableMatches(matches: List<FlagEntry>): List<FlagEntry> {
    if (matches.isEmpty()) return emptyList<FlagEntry>()
    return matches.toList()
}

internal fun flagsLoadingState(
    query: String,
    type: String,
    overrideCount: Int,
): FlagsUiState {
    return FlagsUiState(
        FLAGS_PHASE_LOADING,
        query,
        type,
        emptyList<FlagEntry>(),
        "",
        0,
        overrideCount,
    )
}

internal fun flagsContentState(
    query: String,
    type: String,
    matches: List<FlagEntry>,
    overrideCount: Int,
): FlagsUiState {
    return FlagsUiState(
        FLAGS_PHASE_CONTENT,
        query,
        type,
        immutableMatches(matches),
        "",
        matches.size,
        overrideCount,
    )
}

internal fun flagsEmptyState(
    query: String,
    type: String,
    message: String,
    overrideCount: Int,
): FlagsUiState {
    return FlagsUiState(
        FLAGS_PHASE_EMPTY,
        query,
        type,
        emptyList<FlagEntry>(),
        message,
        0,
        overrideCount,
    )
}

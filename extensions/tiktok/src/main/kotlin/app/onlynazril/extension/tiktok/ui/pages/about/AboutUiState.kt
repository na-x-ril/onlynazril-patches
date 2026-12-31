package app.onlynazril.extension.tiktok.ui.pages.about

/** Immutable snapshot the About page renders; the controller owns all transitions. */
internal data class AboutUiState(
    val verbose: Boolean,
    val versionSummary: String,
    val diagnostics: String,
)

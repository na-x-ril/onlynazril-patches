@file:Suppress("PLATFORM_CLASS_MAPPED_TO_KOTLIN")

package app.onlynazril.extension.tiktok.ui.pages.about

/** Immutable snapshot the About page renders; the controller owns all transitions. */
internal class AboutUiState(
    val verbose: Boolean,
    val versionSummary: String,
    val diagnostics: String,
)

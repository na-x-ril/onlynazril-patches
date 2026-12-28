@file:Suppress("PLATFORM_CLASS_MAPPED_TO_KOTLIN")

package app.onlynazril.extension.tiktok.ui.pages.download

/** Immutable snapshot the Download page renders; the controller owns all transitions. */
internal class DownloadUiState(
    val downloadEnabled: Boolean,
    val noWatermark: Boolean,
    val everySheet: Boolean,
    val bestQuality: Boolean,
)

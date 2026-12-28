@file:Suppress("PLATFORM_CLASS_MAPPED_TO_KOTLIN")

package app.onlynazril.extension.tiktok.ui.pages.download

internal fun downloadUiState(
    downloadEnabled: Boolean,
    noWatermark: Boolean,
    everySheet: Boolean,
    bestQuality: Boolean,
): DownloadUiState {
    return DownloadUiState(downloadEnabled, noWatermark, everySheet, bestQuality)
}

@file:Suppress("PLATFORM_CLASS_MAPPED_TO_KOTLIN")

package app.onlynazril.extension.tiktok.ui.pages.misc

/** Immutable snapshot the Misc page renders; the controller owns all transitions. */
internal class MiscUiState(
    val holdTargetIndex: Int,
    val avatarLeft: Boolean,
    val appStartup: Boolean,
    val liteMode: Boolean,
    val commentMedia: Boolean,
    val speed3x: Boolean,
    val creatorHd: Boolean,
    val searchAnimation: Boolean,
    val keepScreenOn: Boolean,
    val refreshRateIndex: Int,
    val keepRefreshRate: Boolean,
    val flagsSummary: String,
)

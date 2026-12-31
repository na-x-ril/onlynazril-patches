package app.onlynazril.extension.tiktok.ui.pages.misc

/** Immutable snapshot the Misc page renders; the controller owns all transitions. */
internal data class MiscUiState(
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
    val streakRenewEnabled: Boolean,
    val streakRenewSecondsOfDay: Int,
    val streakRenewMessageText: String,
    val streakRenewModeIndex: Int,
    val streakRenewRetryAttempts: Int,
    val streakRenewTargetCount: Int,
    val streakRenewStickerLabel: String,
    val streakRenewLastFiredDay: Long,
    val streakRenewTodayEpochDay: Long,
    val flagsSummary: String,
)

package app.onlynazril.extension.tiktok.ui.pages.misc

import app.onlynazril.extension.tiktok.settings.HoldTweaksSettings
import app.onlynazril.extension.tiktok.settings.RefreshRateSettings
import app.onlynazril.extension.tiktok.settings.StreakRenewSettings

internal val MISC_RATE_LABELS: Array<String> = arrayOf("Default", "60 fps", "90 fps", "120 fps")

internal val MISC_HOLD_TARGET_LABELS: Array<String> = arrayOf("Home tab", "Profile tab")

internal fun miscFlagsSummary(seenCount: Int, overrideCount: Int): String {
    return seenCount.toString() + " flags recorded, " +
        overrideCount.toString() + " overridden. " +
        "Tap to override one."
}

internal val STREAK_MODE_LABELS: Array<String> =
    arrayOf("Text only", "Favorite sticker", "Text + sticker")

internal val STREAK_MODE_VALUES: IntArray = intArrayOf(
    StreakRenewSettings.MODE_TEXT,
    StreakRenewSettings.MODE_STICKER,
    StreakRenewSettings.MODE_BOTH,
)

internal val STREAK_RETRY_LABELS: Array<String> =
    arrayOf("1 attempt", "3 attempts", "6 attempts", "10 attempts")

internal val STREAK_RETRY_DETAILS: Array<String> =
    arrayOf("No retries.", "2 retries.", "5 retries.", "9 retries.")

internal val STREAK_RETRY_VALUES: IntArray = intArrayOf(1, 3, 6, 10)

internal fun streakRenewTimeSummary(secondsOfDay: Int): String {
    val time = StreakRenewSettings.formatTime(secondsOfDay)
    return "Sends daily at $time local time. Tap to change."
}

internal fun streakRenewTextSummary(text: String): String {
    if (text.isBlank()) return "No text set. Tap to write the daily message."
    val preview = if (text.length > 40) text.take(40) + "…" else text
    return "\"$preview\" Tap to change."
}

internal fun streakTargetsSummary(count: Int): String {
    if (count <= 0) return "No chats picked yet. Tap to choose your streak chats."
    if (count == 1) return "1 streak chat will get the daily message. Tap to change."
    return "$count streak chats will get the daily message. Tap to change."
}

internal fun streakStickerSummary(label: String): String {
    // No sticker title on the row: the grid has no labels either. Only the action remains.
    return "Tap to change."
}

internal fun streakFiredSummary(lastFiredDay: Long, todayEpochDay: Long): String {
    if (lastFiredDay < 0L) return "Not sent today yet. Tap to reset the sent mark."
    if (lastFiredDay == todayEpochDay) {
        return "Already sent today. Tap to reset so it can send again."
    }
    return "Last sent earlier. Tap to reset the sent mark."
}

internal fun streakRetrySummary(attempts: Int): String {
    val retries = attempts.coerceAtLeast(1) - 1
    val retryText = if (retries == 1) "1 retry" else "$retries retries"
    return "Up to $attempts attempts total, $retryText, 5 seconds apart. Tap to change."
}

internal fun streakRetryIndex(attempts: Int): Int {
    var index = 0
    while (index < STREAK_RETRY_VALUES.size) {
        if (STREAK_RETRY_VALUES[index] == attempts) return index
        index++
    }
    return 2
}

internal fun streakModeIndex(mode: Int): Int {
    var index = 0
    while (index < STREAK_MODE_VALUES.size) {
        if (STREAK_MODE_VALUES[index] == mode) return index
        index++
    }
    return 0
}

internal fun miscHoldTargetIndex(target: Int): Int {
    var index = 0
    while (index < HoldTweaksSettings.TARGETS.size) {
        if (HoldTweaksSettings.TARGETS[index] == target) return index
        index++
    }
    return 0
}

internal fun miscRateIndex(fps: Int): Int {
    var index = 0
    while (index < RefreshRateSettings.CHOICES.size) {
        if (RefreshRateSettings.CHOICES[index] == fps) return index
        index++
    }
    return 0
}

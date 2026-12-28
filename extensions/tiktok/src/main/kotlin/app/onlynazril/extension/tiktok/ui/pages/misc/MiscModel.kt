@file:Suppress("PLATFORM_CLASS_MAPPED_TO_KOTLIN")

package app.onlynazril.extension.tiktok.ui.pages.misc

import app.onlynazril.extension.tiktok.settings.HoldTweaksSettings
import app.onlynazril.extension.tiktok.settings.RefreshRateSettings

internal val MISC_RATE_LABELS: Array<String> = arrayOf("Default", "60 fps", "90 fps", "120 fps")

internal val MISC_HOLD_TARGET_LABELS: Array<String> = arrayOf("Home tab", "Profile tab")

internal fun miscFlagsSummary(seenCount: Int, overrideCount: Int): String {
    return seenCount.toString() + " flags recorded, " +
        overrideCount.toString() + " overridden. " +
        "Tap to override one."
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

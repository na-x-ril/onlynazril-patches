package app.onlynazril.extension.tiktok.ui.pages.misc

import junit.framework.TestCase.assertEquals
import org.junit.Test

class MiscModelTest {
    @Test
    fun flagsSummaryNamesBothCounts() {
        assertEquals(
            "12 flags recorded, 3 overridden. Tap to override one.",
            miscFlagsSummary(12, 3),
        )
    }

    @Test
    fun holdTargetIndexFallsBackToHome() {
        assertEquals(0, miscHoldTargetIndex(-1))
    }

    @Test
    fun rateIndexFallsBackToDefault() {
        assertEquals(0, miscRateIndex(-1))
    }

    @Test
    fun streakRetrySummaryNamesAttemptsAndRetries() {
        assertEquals(
            "Up to 6 attempts total, 5 retries, 5 seconds apart. Tap to change.",
            streakRetrySummary(6),
        )
    }

    @Test
    fun streakRetryIndexFallsBackToDefaultAttempts() {
        assertEquals(2, streakRetryIndex(7))
    }
}

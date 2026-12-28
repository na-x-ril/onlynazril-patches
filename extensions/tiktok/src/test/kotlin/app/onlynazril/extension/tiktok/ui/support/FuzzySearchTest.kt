package app.onlynazril.extension.tiktok.ui.support

import junit.framework.TestCase.assertEquals
import junit.framework.TestCase.assertTrue
import org.junit.Test

class FuzzySearchTest {
    @Test
    fun matchesContiguousSubstring() {
        val score = FuzzySearch.score("feed", "Feed filter", "Filter the feed by post time.")
        assertTrue(score > 0)
    }

    @Test
    fun matchesNonContiguousCharactersInOrder() {
        val score = FuzzySearch.score("ff", "Feed filter", "Filter videos in the feed.")
        assertTrue(score > 0)
    }

    @Test
    fun rejectsCharactersOutOfOrder() {
        assertEquals(
            FuzzySearch.NO_MATCH,
            FuzzySearch.score("deep", "Feed", "Filter videos in the feed."),
        )
    }

    @Test
    fun rejectsMissingCharacter() {
        assertEquals(FuzzySearch.NO_MATCH, FuzzySearch.score("zzz", "Feed filter", "Filter videos."))
    }

    @Test
    fun matchesSummaryWhenTitleDoesNotMatch() {
        val score = FuzzySearch.score("captcha", "Privacy", "The risk-control CAPTCHA puzzle.")
        assertTrue(score > 0)
    }

    @Test
    fun titleMatchOutranksSummaryOnlyMatch() {
        val titleScore = FuzzySearch.score("feed", "Feed", "Filter videos in the feed.")
        val summaryScore = FuzzySearch.score("feed", "Timer", "Filter videos in the feed.")
        assertTrue(titleScore > summaryScore)
    }

    @Test
    fun titleMatchOutranksSummaryEvenWhenSummaryIsExact() {
        val titleScore = FuzzySearch.score("f", "Feed", "f")
        val summaryScore = FuzzySearch.score("f", "Timer", "f")
        assertTrue(titleScore > summaryScore)
    }

    @Test
    fun betterTitleMatchRanksHigher() {
        val exact = FuzzySearch.score("filter", "Filter", null)
        val partial = FuzzySearch.score("filter", "Feed filter", null)
        assertTrue(exact > partial)
    }

    @Test
    fun summaryBreaksTiesBetweenEqualTitleMatches() {
        val withSummary = FuzzySearch.score("filter", "Feed filter", "Filter videos")
        val withoutSummary = FuzzySearch.score("filter", "Feed filter", "Other text")
        assertTrue(withSummary > withoutSummary)
    }

    @Test
    fun ignoresCaseAndWhitespaceInQuery() {
        val spaced = FuzzySearch.score("  FEED   FILTER  ", "Feed filter", null)
        val joined = FuzzySearch.score("feedfilter", "Feed filter", null)
        assertEquals(spaced, joined)
    }

    @Test
    fun emptyQueryIsNotAMatchForFilteringCallers() {
        assertEquals(0, FuzzySearch.score("   ", "Feed filter", "Anything"))
    }

    @Test
    fun precomputedScoreMatchesFullScore() {
        val full = FuzzySearch.score("feed", "Feed filter", "Filter videos in the feed.")
        val precomputed = FuzzySearch.scoreNormalized(
            FuzzySearch.normalizeQuery("feed"),
            "feed filter",
            "filter videos in the feed.",
        )
        assertEquals(full, precomputed)
    }
}

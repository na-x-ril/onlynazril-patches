package app.onlynazril.extension.tiktok.ui.support


/**
 * Ranks fuzzy matches for a title and an optional summary.
 * <p>
 * Query characters must appear in order, not necessarily next to each other. A title match always
 * outranks a summary-only match; within title matches the summary score only breaks ties. The
 * score is returned as an integer for sorting, and [NO_MATCH] when the query does not fit.
 */
internal object FuzzySearch {
    const val NO_MATCH = -1

    private const val TITLE_BASE = 10_000_000
    private const val TITLE_SCORE_UNIT = 1_000
    private const val TITLE_TIE_LIMIT = 999

    private const val MATCH_SCORE = 20
    private const val CONSECUTIVE_BONUS = 25
    private const val WORD_START_BONUS = 20
    private const val PREFIX_BONUS = 40
    private const val GAP_PENALTY = 2
    private const val MAX_GAP_PENALTY = 30

    /** Returns the ranking score, 0 for an empty query, or [NO_MATCH] when nothing matches. */
    fun score(query: String, title: String, summary: String?): Int {
        val needle = normalizeQuery(query)
        if (needle.length == 0) return 0
        val lowerTitle = lowerAsciiText(title)
        val lowerSummary = if (summary == null) null else lowerAsciiText(summary)
        return scoreNormalized(needle, lowerTitle, lowerSummary)
    }

    /**
     * Scores a query that was normalized once and fields that were lowercased when they were
     * built, so a search render does not allocate copies of every row's text.
     */
    fun scoreNormalized(needle: String, lowerTitle: String, lowerSummary: String?): Int {
        if (needle.length == 0) return 0
        val titleScore = scoreField(needle, lowerTitle)
        val summaryScore = if (lowerSummary == null || lowerSummary.length == 0) {
            NO_MATCH
        } else {
            scoreField(needle, lowerSummary)
        }
        if (titleScore < 0 && summaryScore < 0) return NO_MATCH
        if (titleScore >= 0) {
            val tie = if (summaryScore < 0) {
                0
            } else {
                Math.min(summaryScore, TITLE_TIE_LIMIT)
            }
            return TITLE_BASE + titleScore * TITLE_SCORE_UNIT + tie
        }
        return summaryScore
    }

    /** Lowercases ASCII and drops whitespace so "feed filter" and "feedfilter" rank alike. */
    fun normalizeQuery(query: String): String {
        val trimmed = lowerAsciiText(trimText(query))
        val out = StringBuilder(trimmed.length)
        var index = 0
        while (index < trimmed.length) {
            val ch = trimmed[index]
            if (ch > ' ') out.append(ch)
            index++
        }
        return out.toString()
    }

    private fun scoreField(needle: String, text: String): Int {
        if (needle.length > text.length) return NO_MATCH
        var needleIndex = 0
        var textIndex = 0
        var lastMatch = -2
        var firstMatch = -1
        var score = 0
        while (textIndex < text.length && needleIndex < needle.length) {
            if (text[textIndex] == needle[needleIndex]) {
                score += MATCH_SCORE
                if (textIndex == lastMatch + 1) score += CONSECUTIVE_BONUS
                if (isWordStart(text, textIndex)) score += WORD_START_BONUS
                if (lastMatch < 0) {
                    firstMatch = textIndex
                    if (textIndex == 0) {
                        score += PREFIX_BONUS
                    } else {
                        score -= Math.min(textIndex * GAP_PENALTY, MAX_GAP_PENALTY)
                    }
                } else {
                    val gap = textIndex - lastMatch - 1
                    if (gap > 0) score -= Math.min(gap * GAP_PENALTY, MAX_GAP_PENALTY)
                }
                lastMatch = textIndex
                needleIndex++
            }
            textIndex++
        }
        if (needleIndex < needle.length) return NO_MATCH
        if (firstMatch == 0 && lastMatch == text.length - 1
            && lastMatch - firstMatch + 1 == needle.length
        ) {
            score += PREFIX_BONUS
        }
        return if (score < 0) 0 else score
    }

    private fun isWordStart(text: String, index: Int): Boolean {
        if (index == 0) return true
        val previous = text[index - 1]
        return !((previous >= 'a' && previous <= 'z') || (previous >= '0' && previous <= '9'))
    }
}

/** Higher score first; earlier original order breaks ties. */
internal fun compareRanked(leftScore: Int, leftOrder: Int, rightScore: Int, rightOrder: Int): Int {
    if (leftScore != rightScore) return if (leftScore > rightScore) -1 else 1
    if (leftOrder != rightOrder) return if (leftOrder < rightOrder) -1 else 1
    return 0
}

@file:Suppress("PLATFORM_CLASS_MAPPED_TO_KOTLIN")

package app.onlynazril.extension.tiktok.ui.pages.flags

import java.util.ArrayList
import java.util.Collections
import java.util.Comparator
import java.util.HashMap
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

import app.onlynazril.extension.tiktok.ui.support.FuzzySearch
import app.onlynazril.extension.tiktok.ui.support.compareIgnoreCaseText
import app.onlynazril.extension.tiktok.ui.support.compareRanked
import app.onlynazril.extension.tiktok.ui.support.lowerAsciiText
import app.onlynazril.extension.tiktok.settings.overrides as overrideFlags
import app.onlynazril.extension.tiktok.settings.seen as seenFlags
import app.onlynazril.extension.tiktok.settings.split as splitFlag

internal val FLAG_WORKER: ExecutorService = Executors.newSingleThreadExecutor { runnable ->
    val thread = Thread(runnable, "tiktokhandle-flag-search")
    thread.isDaemon = true
    thread
}


private fun flagSummary(type: String, appValue: String, override: String?): String {
    return FlagDialog.typeName(type) + " \u00b7 default " +
        appValue +
        (if (override != null) " \u00b7 override " + override else "")
}

internal class FlagEntry(
    val key: String,
    val type: String,
    val appValue: String,
    val override: String?,
) {
    @Volatile private var summaryText: String? = null
    @Volatile private var loweredKey: String? = null
    @Volatile private var loweredSummary: String? = null

    /** Returns this entry when the override is unchanged, else a new immutable entry. */
    fun withOverride(value: String?): FlagEntry {
        val current = override
        if (current === value) return this
        if (current != null && value != null && current.equals(value)) return this
        return FlagEntry(key, type, appValue, value)
    }

    fun summary(): String {
        var value = summaryText
        if (value == null) {
            value = flagSummary(type, appValue, override)
            summaryText = value
        }
        return value
    }

    fun lowerKey(): String {
        var value = loweredKey
        if (value == null) {
            value = lowerAsciiText(key)
            loweredKey = value
        }
        return value
    }

    fun lowerSummary(): String {
        var value = loweredSummary
        if (value == null) {
            value = lowerAsciiText(summary())
            loweredSummary = value
        }
        return value
    }
}

private class ScoredFlagEntry(
    val entry: FlagEntry,
    val score: Int,
    val order: Int,
    val overridden: Boolean,
)

private val FLAG_ENTRY_ORDER: Comparator<FlagEntry> = object : Comparator<FlagEntry> {
    override fun compare(left: FlagEntry, right: FlagEntry): Int {
        val leftSet = left.override != null
        val rightSet = right.override != null
        if (leftSet != rightSet) return if (leftSet) -1 else 1
        return compareIgnoreCaseText(left.key, right.key)
    }
}

internal fun buildFlagIndex(): FlagIndex {
    val entries = ArrayList<FlagEntry>()
    val seen = seenFlags()
    val overrides = overrideFlags()
    for (item in seen.entries) {
        val parts = splitFlag(item.value)
        if (parts == null) continue
        val override = overrides.get(item.key)
        entries.add(FlagEntry(item.key, parts[0], parts[1], override))
    }
    Collections.sort(entries, FLAG_ENTRY_ORDER)
    val byType = HashMap<String, ArrayList<FlagEntry>>()
    byType[""] = entries
    var entryIndex = 0
    while (entryIndex < entries.size) {
        val entry = entries.get(entryIndex)
        entryIndex++
        var typed = byType.get(entry.type)
        if (typed == null) {
            typed = ArrayList<FlagEntry>()
            byType[entry.type] = typed
        }
        typed.add(entry)
    }
    return FlagIndex(entries, byType)
}

internal class FlagIndex(
    val entries: ArrayList<FlagEntry>,
    val byType: HashMap<String, ArrayList<FlagEntry>>,
)

internal fun sortedInsert(entries: ArrayList<FlagEntry>, entry: FlagEntry) {
    val found = Collections.binarySearch(entries, entry, FLAG_ENTRY_ORDER)
    val index = if (found < 0) -found - 1 else found
    entries.add(index, entry)
}

/** Copy-on-write list replacement so a published snapshot is never mutated by a newer state. */
internal fun replaceSortedEntry(
    entries: List<FlagEntry>,
    previous: FlagEntry,
    updated: FlagEntry,
): ArrayList<FlagEntry> {
    val copy = ArrayList<FlagEntry>(entries.size)
    var index = 0
    while (index < entries.size) {
        val item = entries.get(index)
        if (!item.key.equals(previous.key)) copy.add(item)
        index++
    }
    sortedInsert(copy, updated)
    return copy
}

/** Replaces one entry in a rendered result while keeping its score/order until search reruns. */
internal fun replaceMatchEntry(
    matches: List<FlagEntry>,
    key: String,
    updated: FlagEntry,
): ArrayList<FlagEntry> {
    val copy = ArrayList<FlagEntry>(matches.size)
    var index = 0
    while (index < matches.size) {
        val item = matches.get(index)
        copy.add(if (item.key.equals(key)) updated else item)
        index++
    }
    return copy
}

private fun flagTypeMatches(wanted: String, actual: String): Boolean {
    if (wanted.length == 0) return true
    return wanted.equals(actual)
}

internal fun computeFlagMatches(
    entries: List<FlagEntry>,
    query: String,
    wantedType: String,
    generation: Int,
    isCurrent: FlagSearchGeneration,
): List<FlagEntry>? {
    val needle = FuzzySearch.normalizeQuery(query)
    val matches = ArrayList<FlagEntry>()
    if (needle.length == 0) {
        var index = 0
        while (index < entries.size) {
            if ((index and 63) == 0 && !isCurrent.matches(generation)) return null
            val entry = entries.get(index)
            index++
            if (flagTypeMatches(wantedType, entry.type)) matches.add(entry)
        }
        return matches
    }
    val ranked = ArrayList<ScoredFlagEntry>()
    var index = 0
    while (index < entries.size) {
        if ((index and 63) == 0 && !isCurrent.matches(generation)) return null
        val entry = entries.get(index)
        if (flagTypeMatches(wantedType, entry.type)) {
            val score = FuzzySearch.scoreNormalized(
                needle,
                entry.lowerKey(),
                entry.lowerSummary(),
            )
            if (score >= 0) {
                ranked.add(ScoredFlagEntry(entry, score, index, entry.override != null))
            }
        }
        index++
    }
    if (!isCurrent.matches(generation)) return null
    Collections.sort(ranked, object : Comparator<ScoredFlagEntry> {
        override fun compare(left: ScoredFlagEntry, right: ScoredFlagEntry): Int {
            if (left.overridden != right.overridden) {
                return if (left.overridden) -1 else 1
            }
            return compareRanked(left.score, left.order, right.score, right.order)
        }
    })
    index = 0
    while (index < ranked.size) {
        matches.add(ranked.get(index).entry)
        index++
    }
    return matches
}

/** Shared generation token read by the worker, so stale searches stop early. */
internal class FlagSearchGeneration {
    @Volatile var value = 0

    fun next(): Int {
        value++
        return value
    }

    fun matches(generation: Int): Boolean = generation == value
}


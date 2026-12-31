package app.onlynazril.extension.tiktok.ui.pages.flags

import java.util.ArrayList

import junit.framework.TestCase.assertEquals
import junit.framework.TestCase.assertNull
import junit.framework.TestCase.assertSame
import junit.framework.TestCase.assertTrue
import org.junit.Test

class FlagsModelTest {
    @Test
    fun sortedInsertKeepsOverridesFirstThenKeyOrder() {
        val entries = ArrayList<FlagEntry>()
        sortedInsert(entries, FlagEntry("b", "b", "false", null))
        sortedInsert(entries, FlagEntry("a", "b", "false", "true"))
        sortedInsert(entries, FlagEntry("c", "b", "false", null))

        assertEquals("a", entries.get(0).key)
        assertEquals("b", entries.get(1).key)
        assertEquals("c", entries.get(2).key)
    }

    @Test
    fun withOverridePublishesANewEntryAndLeavesOldSnapshotUntouched() {
        val original = FlagEntry("feed_enabled", "b", "false", null)
        val updated = original.withOverride("true")

        assertTrue(original !== updated)
        assertNull(original.override)
        assertEquals("true", updated.override)
        assertTrue("boolean \u00b7 default false \u00b7 override true".equals(updated.summary()))
        assertTrue("boolean \u00b7 default false".equals(original.summary()))
        assertSame(updated, updated.withOverride("true"))
    }

    @Test
    fun replaceSortedEntryCopiesTheListAndResortsTheUpdatedEntry() {
        val first = FlagEntry("a", "b", "false", null)
        val second = FlagEntry("b", "b", "false", null)
        val old = ArrayList<FlagEntry>()
        sortedInsert(old, first)
        sortedInsert(old, second)

        val updated = second.withOverride("true")
        val published = replaceSortedEntry(old, second, updated)

        assertTrue(old !== published)
        assertEquals("a", old.get(0).key)
        assertNull(old.get(0).override)
        assertEquals("b", published.get(0).key)
        assertEquals("true", published.get(0).override)
        assertEquals("a", published.get(1).key)
    }

    @Test
    fun computeFlagMatchesFiltersByTypeAndQuery() {
        val entries = ArrayList<FlagEntry>()
        entries.add(FlagEntry("feed_enabled", "b", "false", null))
        entries.add(FlagEntry("feed_count", "i", "3", null))
        entries.add(FlagEntry("other_count", "i", "7", null))
        val generation = FlagSearchGeneration()

        val all = computeFlagMatches(entries, "feed", "", generation.value, generation)
        assertTrue(all != null)
        assertEquals(2, all?.size)

        val booleans = computeFlagMatches(entries, "feed", "b", generation.value, generation)
        assertTrue(booleans != null)
        assertEquals(1, booleans?.size)
        assertEquals("feed_enabled", booleans?.get(0)?.key)

        val ints = computeFlagMatches(entries, "", "i", generation.value, generation)
        assertTrue(ints != null)
        assertEquals(2, ints?.size)
    }

    @Test
    fun staleGenerationAbortsSearch() {
        val entries = ArrayList<FlagEntry>()
        entries.add(FlagEntry("feed_enabled", "b", "false", null))
        val generation = FlagSearchGeneration()
        val token = generation.next()
        generation.next()

        assertNull(computeFlagMatches(entries, "feed", "", token, generation))
        assertNull(computeFlagMatches(entries, "", "", token, generation))
    }
}

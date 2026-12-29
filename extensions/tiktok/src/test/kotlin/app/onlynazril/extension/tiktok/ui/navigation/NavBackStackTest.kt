package app.onlynazril.extension.tiktok.ui.navigation

import junit.framework.TestCase.assertEquals
import junit.framework.TestCase.assertFalse
import junit.framework.TestCase.assertNotNull
import junit.framework.TestCase.assertNull
import junit.framework.TestCase.assertSame
import junit.framework.TestCase.assertTrue
import org.junit.Test

import app.onlynazril.extension.tiktok.ui.support.Category
import app.onlynazril.extension.tiktok.ui.support.CategoryInfo

class NavBackStackTest {
    private class Entry(val id: Long, val route: NavRoute)

    @Test
    fun pushPopReturnsLifoReferences() {
        val stack = NavBackStack<Entry>()
        val root = Entry(1L, RootRoute())
        val search = Entry(2L, SearchRoute())
        stack.push(root)
        stack.push(search)

        assertEquals(2, stack.size())
        assertFalse(stack.isEmpty())

        val first = stack.pop()
        assertSame(search, first)
        val second = stack.pop()
        assertSame(root, second)
        assertNull(stack.pop())
        assertTrue(stack.isEmpty())
    }

    @Test
    fun searchCategoryBackReturnsToSearchEntry() {
        val stack = NavBackStack<Entry>()
        val root = Entry(1L, RootRoute())
        val search = Entry(2L, SearchRoute())
        val category = Entry(3L, CategoryRoute(Category.FEED, "Post time"))
        stack.push(root)
        stack.push(search)
        stack.push(category)

        val popped = stack.pop()
        assertSame(category, popped)
        assertSame(search, stack.peek())
    }

    @Test
    fun clearEmptiesStackAndReturnsEntries() {
        val stack = NavBackStack<Entry>()
        val root = Entry(1L, RootRoute())
        val flags = Entry(2L, FlagsRoute())
        stack.push(root)
        stack.push(flags)

        val removed = stack.clear()
        assertEquals(2, removed.size)
        assertSame(root, removed.get(0))
        assertSame(flags, removed.get(1))
        assertTrue(stack.isEmpty())
        assertNull(stack.peek())
    }

    @Test
    fun categoryKeyUsesStableIdNotTitle() {
        val first = CategoryRoute(CategoryInfo("first", "Same title", ""), null)
        val second = CategoryRoute(CategoryInfo("second", "Same title", ""), null)
        assertFalse(first.key.equals(second.key))
        assertEquals("category:feed", CategoryRoute(Category.FEED, null).key)
        val misc = CategoryRoute(Category.MISC, "Keep screen on")
        assertEquals("category:misc", misc.key)
        assertEquals("Keep screen on", misc.highlight)
    }

    @Test
    fun routeKeysAreStableAndTyped() {
        assertEquals("root", RootRoute().key)
        assertEquals("search", SearchRoute().key)
        assertEquals("flags", FlagsRoute().key)
        assertNotNull(Category.ALL)
    }
}

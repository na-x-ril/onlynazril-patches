@file:Suppress("PLATFORM_CLASS_MAPPED_TO_KOTLIN")

package app.onlynazril.extension.tiktok.ui.navigation

import java.util.ArrayList

/**
 * Pure ordered page stack. Entries are stored by reference, so identity comes from the live
 * entry and its unique id, never from route equality or string keys.
 */
internal class NavBackStack<T> {
    private val records = ArrayList<T>()

    fun size(): Int = records.size

    fun isEmpty(): Boolean = records.isEmpty()

    fun peek(): T? {
        if (records.isEmpty()) return null
        return records.get(records.size - 1)
    }

    fun push(entry: T) {
        records.add(entry)
    }

    fun pop(): T? {
        if (records.isEmpty()) return null
        return records.removeAt(records.size - 1)
    }

    fun clear(): ArrayList<T> {
        val removed = ArrayList<T>(records)
        records.clear()
        return removed
    }
}

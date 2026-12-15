package app.onlynazril.extension.tiktok.feedfilter

import app.onlynazril.extension.tiktok.internal.Reflect

/**
 * Reading a counter off an item, the one place the "cannot tell" rule lives.
 *
 * An ad carries no statistics, and a freshly built item may carry statistics whose count is not
 * filled in yet. Both answer -1. An unknown count counts as outside the range: the item is dropped.
 */
object Counts {
    /** The item's counter, or -1 when the statistics or the count cannot be read. */
    @JvmStatic
    fun of(item: Any?, getter: String, field: String): Long {
        val statistics = Reflect.property(item, "getStatistics", "statistics")
        if (statistics == null) return -1L
        val count = asLong(Reflect.property(statistics, getter, field))
        return if (count < 0L) -1L else count
    }

    /** Whether the item's counter is unknown, or known and outside [min, max]. */
    @JvmStatic
    fun outside(item: Any?, getter: String, field: String, range: LongArray): Boolean {
        val count = of(item, getter, field)
        return count < 0L || count < range[0] || count > range[1]
    }

    private fun asLong(value: Any?): Long =
        if (value is Number) value.toLong() else -1L
}

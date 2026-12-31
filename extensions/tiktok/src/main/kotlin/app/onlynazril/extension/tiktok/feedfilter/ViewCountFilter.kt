package app.onlynazril.extension.tiktok.feedfilter

/** Videos whose play count falls outside the set range. */
class ViewCountFilter(private val range: LongArray) : IFilter {
    override fun shouldRemove(item: Any?): Boolean =
        Counts.outside(item, "getPlayCount", "playCount", range)

    override fun reason(item: Any?): String =
        "views=" + Counts.of(item, "getPlayCount", "playCount").toString()
}

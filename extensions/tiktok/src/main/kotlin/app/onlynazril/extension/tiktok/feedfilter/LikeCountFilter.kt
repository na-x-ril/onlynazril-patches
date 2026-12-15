package app.onlynazril.extension.tiktok.feedfilter

/** Videos whose digg count falls outside the set range. */
class LikeCountFilter(private val range: LongArray) : IFilter {
    override fun shouldRemove(item: Any?): Boolean =
        Counts.outside(item, "getDiggCount", "diggCount", range)

    override fun reason(item: Any?): String =
        "likes=" + Counts.of(item, "getDiggCount", "diggCount").toString()
}

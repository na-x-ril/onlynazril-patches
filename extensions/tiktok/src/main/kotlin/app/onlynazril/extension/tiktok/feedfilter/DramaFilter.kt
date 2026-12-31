package app.onlynazril.extension.tiktok.feedfilter


import app.onlynazril.extension.tiktok.internal.Reflect

/**
 * Mini-drama and series videos.
 *
 * The item itself is not marked as a drama; the payload is on its PaidContentInfo. Any of the
 * mini-drama fields is enough: a serialized miniDramaInfo, a drama card, the parsed
 * paidContentMiniDramaInfo, an episode number, or the limited-free short-drama flag. A paid post
 * without those fields is left alone.
 *
 * Stateless, so the process shares one instance.
 */
object DramaFilter : IFilter {
    override fun shouldRemove(item: Any?): Boolean {
        val paid = Reflect.property(item, "getMPaidContentInfo", "mPaidContentInfo") ?: return false
        return nonEmpty(Reflect.property(paid, "getMiniDramaInfo", "miniDramaInfo"))
            || Reflect.property(paid, "getMiniDramaCardInfo", "miniDramaCardInfo") != null
            || Reflect.property(paid, "getPaidContentMiniDramaInfo", "paidContentMiniDramaInfo") != null
            || nonEmpty(Reflect.property(paid, "getEpisodeNumber", "episodeNumber"))
            || Reflect.property(paid, "isLimitedFreeShortDrama", "isLimitedFreeShortDrama") == true
    }

    private fun nonEmpty(value: Any?): Boolean = value is String && value.length != 0

    override fun reason(item: Any?): String = "drama"
}

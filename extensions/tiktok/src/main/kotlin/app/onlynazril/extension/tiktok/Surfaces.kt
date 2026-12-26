package app.onlynazril.extension.tiktok

/**
 * The places a name is rendered and the surface switches that gate them.
 */
object Surfaces {
    const val FEED = "feed"
    const val COMMENTS = "comments"

    @JvmField
    val COMMENT_CLASSES: Array<String> = arrayOf(
        "com.ss.android.ugc.now.interaction.assem.Comment",
        "com.ss.android.ugc.aweme.comment",
        "com.ss.android.ugc.aweme.commentv2",
    )

    @JvmField
    val FEED_HINTS: Array<String> = arrayOf(
        "videoauthorinfo", "FeedBaseViewModel", "VideoItemParams",
    )

    @JvmField
    val OTHER_CLASSES: Array<String> = arrayOf(
        "com.ss.android.ugc.aweme.search",
        "com.ss.android.ugc.aweme.discover",
        "com.ss.android.ugc.aweme.share",
    )

    @JvmStatic
    fun defaultEnabled(surface: String): Boolean = FEED.equals(surface)
}

package app.onlynazril.extension.tiktok

/**
 * The places a name is rendered and the surface switches that gate them.
 *
 * The reposts sheet defaults on with the feed: its rows render through the same name getter and
 * carry their own time view, so the stamp reads the same there as in comments.
 */
object Surfaces {
    const val FEED = "feed"
    const val COMMENTS = "comments"
    const val REPOSTS = "reposts"
    const val SEARCH = "search"

    @JvmField
    val ALL: Array<String> = arrayOf(FEED, COMMENTS, REPOSTS, SEARCH)

    @JvmField
    val COMMENT_CLASSES: Array<String> = arrayOf(
        "com.ss.android.ugc.now.interaction.assem.Comment",
        "com.ss.android.ugc.aweme.comment",
        "com.ss.android.ugc.aweme.commentv2",
    )

    @JvmField
    val REPOST_CLASSES: Array<String> = arrayOf(
        "com.ss.android.ugc.aweme.upvote.detail.replypanel",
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
    fun defaultEnabled(surface: String): Boolean = FEED == surface || REPOSTS == surface
}

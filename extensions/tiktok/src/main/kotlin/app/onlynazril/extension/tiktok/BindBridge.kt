package app.onlynazril.extension.tiktok

/**
 * Entered by the hook at each surface's binder, so the name renderer knows where it is.
 */
object BindBridge {
    private val CURRENT_SURFACE = ThreadLocal<String>()
    private val COMMENT_DEPTH = ThreadLocal<Int>()
    private val FEED_DEPTH = ThreadLocal<Int>()

    @JvmStatic
    fun enterComments() {
        val depth = COMMENT_DEPTH.get()
        COMMENT_DEPTH.set(if (depth == null) 1 else depth + 1)
        CURRENT_SURFACE.set(Surfaces.COMMENTS)
    }

    @JvmStatic
    fun leaveComments() {
        val depth = COMMENT_DEPTH.get()
        if (depth == null || depth <= 1) {
            COMMENT_DEPTH.remove()
            if (Surfaces.COMMENTS.equals(CURRENT_SURFACE.get())) restoreSurface()
        } else {
            COMMENT_DEPTH.set(depth - 1)
        }
    }

    @JvmStatic
    fun enterFeed() {
        val depth = FEED_DEPTH.get()
        FEED_DEPTH.set(if (depth == null) 1 else depth + 1)
        CURRENT_SURFACE.set(Surfaces.FEED)
    }

    @JvmStatic
    fun leaveFeed() {
        val depth = FEED_DEPTH.get()
        if (depth == null || depth <= 1) {
            FEED_DEPTH.remove()
            if (Surfaces.FEED.equals(CURRENT_SURFACE.get())) restoreSurface()
        } else {
            FEED_DEPTH.set(depth - 1)
        }
    }

    private fun restoreSurface() {
        val feedDepth = FEED_DEPTH.get()
        if (feedDepth != null && feedDepth > 0) {
            CURRENT_SURFACE.set(Surfaces.FEED)
            return
        }
        val commentDepth = COMMENT_DEPTH.get()
        if (commentDepth != null && commentDepth > 0) {
            CURRENT_SURFACE.set(Surfaces.COMMENTS)
            return
        }
        CURRENT_SURFACE.remove()
    }

    @JvmStatic
    fun currentSurface(): String? = CURRENT_SURFACE.get()
}

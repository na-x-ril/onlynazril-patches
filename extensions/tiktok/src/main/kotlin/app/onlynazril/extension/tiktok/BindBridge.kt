package app.onlynazril.extension.tiktok

/**
 * Entered by the hook at each surface's binder, so the name renderer knows where it is.
 */
object BindBridge {
    private val CURRENT_SURFACE = ThreadLocal<String>()
    private val COMMENT_DEPTH = ThreadLocal<Int>()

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
            CURRENT_SURFACE.remove()
        } else {
            COMMENT_DEPTH.set(depth - 1)
        }
    }

    @JvmStatic
    fun enterFeed() {
        CURRENT_SURFACE.set(Surfaces.FEED)
    }

    @JvmStatic
    fun leaveFeed() {
        CURRENT_SURFACE.remove()
    }

    @JvmStatic
    fun currentSurface(): String? = CURRENT_SURFACE.get()
}

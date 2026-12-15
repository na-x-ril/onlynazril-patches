package app.onlynazril.extension.tiktok.feedfilter

/**
 * What the filter has seen this process, in one line the Tweaks screen can show.
 *
 * Only the running process writes here, on the feed's thread, and only the screen reads it.
 */
object FeedFilterStats {
    @Volatile
    private var last = "no list seen this run"

    @Volatile
    private var calls = 0

    @Volatile
    private var dropped = 0

    /** Pages this process filtered down to nothing, which the app draws as its own error view. */
    @Volatile
    private var emptied = 0

    /** Every page the page filter judged, so the emptied count has a denominator. */
    @Volatile
    private var pages = 0

    @JvmStatic
    fun record(line: String, removedNow: Int) {
        last = line
        calls++
        dropped += removedNow
    }

    /** Counts one page that no longer has an item to show. */
    @JvmStatic
    fun emptied(was: Int) {
        emptied++
        last = "page emptied (" + was + " items filtered)"
    }

    /** Counts one page handed to the page filter, emptied or not. */
    @JvmStatic
    fun page() {
        pages++
    }

    /** For the Tweaks screen: how much the filter saw, and what it did with the last call. */
    @JvmStatic
    fun summary(): String {
        if (calls == 0) return last
        val out = StringBuilder()
        out.append(calls).append(" call(s), ").append(dropped).append(" dropped")
        if (emptied != 0) out.append(", ").append(emptied).append("/").append(pages)
            .append(" page(s) emptied")
        out.append(" \u00b7 ").append(last)
        val text: String? = out.toString()
        return text ?: last
    }

    /** Whether this run has lost a whole page to the filter, and how many. */
    @JvmStatic
    fun emptiedPages(): Int = emptied

    /** Pages the page filter judged this run, emptied or not. */
    @JvmStatic
    fun judgedPages(): Int = pages
}

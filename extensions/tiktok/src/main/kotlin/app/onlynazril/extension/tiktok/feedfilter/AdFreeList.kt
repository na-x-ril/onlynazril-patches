package app.onlynazril.extension.tiktok.feedfilter

import java.util.ArrayList

/**
 * A list's item storage, with ads refused at insertion.
 *
 * An ad can be added straight into the pager's own ArrayList, without a setter, a fetch or an insert
 * callback the page hooks see. Replacing the field at construction makes every path share one
 * refusal, and the list is still an ArrayList, so casts and iteration are unchanged.
 *
 * Ads only. The same storage class backs the detail feed and a profile's own feed; refusing a LIVE,
 * drama or out-of-range item there would drop the video the user just opened. Those filters belong
 * to the feed's pages, which is where they run.
 */
class AdFreeList(source: Collection<*>?) : ArrayList<Any?>(if (source == null) 0 else source.size) {
    init {
        if (source != null) {
            val iterator = source.iterator()
            while (iterator.hasNext()) {
                val item = iterator.next()
                if (!FeedFilter.shouldRefuse(item)) addDirect(item)
            }
        }
    }

    private fun addDirect(item: Any?) {
        super.add(item)
    }

    override fun add(element: Any?): Boolean {
        if (FeedFilter.shouldRefuse(element)) {
            FeedFilter.logRefusedItem(element)
            return false
        }
        return super.add(element)
    }

    override fun add(index: Int, element: Any?) {
        if (FeedFilter.shouldRefuse(element)) {
            FeedFilter.logRefusedItem(element)
            return
        }
        super.add(index, element)
    }

    override fun addAll(elements: Collection<Any?>): Boolean {
        if (elements.size == 0) return false
        var changed = false
        val iterator = elements.iterator()
        while (iterator.hasNext()) {
            val item = iterator.next()
            if (FeedFilter.shouldRefuse(item)) {
                FeedFilter.logRefusedItem(item)
                continue
            }
            changed = super.add(item) || changed
        }
        return changed
    }

    override fun addAll(index: Int, elements: Collection<Any?>): Boolean {
        if (elements.size == 0) return false
        var at = index
        var changed = false
        val iterator = elements.iterator()
        while (iterator.hasNext()) {
            val item = iterator.next()
            if (FeedFilter.shouldRefuse(item)) {
                FeedFilter.logRefusedItem(item)
                continue
            }
            super.add(at, item)
            at++
            changed = true
        }
        return changed
    }

    override fun set(index: Int, element: Any?): Any? {
        if (FeedFilter.shouldRefuse(element)) {
            FeedFilter.logRefusedItem(element)
            return get(index)
        }
        return super.set(index, element)
    }
}

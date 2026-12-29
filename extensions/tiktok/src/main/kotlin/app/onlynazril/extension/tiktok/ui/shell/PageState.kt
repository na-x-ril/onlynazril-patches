@file:Suppress("PLATFORM_CLASS_MAPPED_TO_KOTLIN")

package app.onlynazril.extension.tiktok.ui.shell

import android.view.View
import android.view.ViewTreeObserver
import android.widget.ListView
import android.widget.ScrollView

import app.onlynazril.extension.tiktok.ui.support.rememberPendingListScroll

internal class SavedScroll(
    val position: Int,
    val offset: Int,
    val scrollY: Int,
)

/**
 * Stateless scroll capture/restore helpers. The owning [app.onlynazril.extension.tiktok.ui.navigation.NavEntry]
 * stores its own [SavedScroll], so there is one source of truth per live page.
 */
internal object ScrollState {
    fun capture(scroll: View?): SavedScroll? {
        if (scroll == null) return null
        if (scroll is ListView) {
            val first = scroll.getChildAt(0)
            val offset = if (first == null) 0 else first.getTop()
            return SavedScroll(scroll.getFirstVisiblePosition(), offset, 0)
        }
        return SavedScroll(0, 0, scroll.getScrollY())
    }

    fun restore(saved: SavedScroll?, scroll: View) {
        if (saved == null) return
        if (scroll is ListView) {
            rememberPendingListScroll(scroll, saved.position, saved.offset)
            return
        }
        if (scroll !is ScrollView) return
        val target = saved.scrollY
        if (target <= 0) return
        scroll.getViewTreeObserver().addOnGlobalLayoutListener(
            object : ViewTreeObserver.OnGlobalLayoutListener {
                override fun onGlobalLayout() {
                    scroll.getViewTreeObserver().removeOnGlobalLayoutListener(this)
                    scroll.scrollTo(0, target)
                }
            },
        )
    }
}

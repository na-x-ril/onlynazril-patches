@file:Suppress("PLATFORM_CLASS_MAPPED_TO_KOTLIN")

package app.onlynazril.extension.tiktok.ui.shell

import android.view.View
import android.view.ViewTreeObserver
import android.widget.ListView
import android.widget.ScrollView

import java.util.HashMap

import app.onlynazril.extension.tiktok.ui.support.rememberPendingListScroll

/** Remembers each page's scroll position for the lifetime of the screen. */
internal class PageState {
    private val scrollPositions = HashMap<String, Int>()

    fun save(key: String, scroll: View?) {
        if (scroll == null) return
        if (scroll is ListView) {
            scrollPositions.put(key, scroll.getFirstVisiblePosition())
            return
        }
        scrollPositions.put(key, scroll.getScrollY())
    }

    fun restore(key: String, scroll: View) {
        val saved = scrollPositions.get(key)
        if (saved == null || saved <= 0) return
        if (scroll is ListView) {
            rememberPendingListScroll(scroll, saved)
            return
        }
        if (scroll !is ScrollView) return
        scroll.getViewTreeObserver().addOnGlobalLayoutListener(
            object : ViewTreeObserver.OnGlobalLayoutListener {
                override fun onGlobalLayout() {
                    scroll.getViewTreeObserver().removeOnGlobalLayoutListener(this)
                    scroll.scrollTo(0, saved)
                }
            },
        )
    }
}

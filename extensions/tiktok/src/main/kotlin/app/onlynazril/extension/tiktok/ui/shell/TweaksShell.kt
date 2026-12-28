@file:Suppress("PLATFORM_CLASS_MAPPED_TO_KOTLIN")

package app.onlynazril.extension.tiktok.ui.shell

import android.content.Context
import android.view.View
import android.widget.FrameLayout

import app.onlynazril.extension.tiktok.ui.theme.Tokens

/**
 * Owns the page host, the current page and its saved scroll state. Subclasses build pages and
 * decide which page back returns to.
 */
abstract class TweaksShell(context: Context) : FrameLayout(context) {
    private val pageAnimationMs =
        getResources().getInteger(android.R.integer.config_shortAnimTime) + 40

    protected val host: FrameLayout
    private val pageState = PageState()
    private var currentView: View? = null
    private var currentScroll: View? = null
    private var currentKey = "root"
    private var transitioning = false

    init {
        setBackgroundColor(Tokens.BACKGROUND)

        host = FrameLayout(context)
        host.setBackgroundColor(Tokens.BACKGROUND)
        addView(
            host,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT,
            ),
        )
    }

    /** Returns one page; false when the root is already showing. */
    open fun goBack(): Boolean = false

    protected fun isTransitioning(): Boolean = transitioning

    /**
     * Slides the old page out and the new one in with a 1/4 parallax; the whole page moves. The
     * caller's work runs after the transition, so building content never competes with it.
     * Each page keeps its own scroll offset, so returning to a list restores where it was.
     */
    protected fun show(page: Page, forward: Boolean, key: String, after: Runnable?) {
        if (transitioning) return
        pageState.save(currentKey, currentScroll)
        val incoming = page.root
        currentScroll = page.scroll
        currentKey = key
        pageState.restore(key, page.scroll)

        val outgoing = currentView
        if (outgoing == null) {
            currentView = incoming
            host.addView(incoming, PageScaffold.params())
            if (after != null) after.run()
            return
        }

        val distance = if (width > 0) width else resources.displayMetrics.widthPixels
        transitioning = true
        PageTransition.slide(
            host,
            outgoing,
            incoming,
            forward,
            distance,
            pageAnimationMs,
            object : Runnable {
                override fun run() {
                    host.removeView(outgoing)
                    outgoing.translationX = 0f
                    this@TweaksShell.currentView = incoming
                    this@TweaksShell.transitioning = false
                    if (after != null) after.run()
                }
            },
        )
    }
}

package app.onlynazril.extension.tiktok.ui.navigation

import android.content.Context
import android.view.View
import android.widget.FrameLayout

import app.onlynazril.extension.tiktok.ui.shell.PageScaffold
import app.onlynazril.extension.tiktok.ui.shell.PageTransition
import app.onlynazril.extension.tiktok.ui.shell.ScrollState
import app.onlynazril.extension.tiktok.ui.theme.Tokens

private class PendingNavigation(
    val route: NavRoute,
    val forward: Boolean,
    val clearStack: Boolean,
)

/**
 * Owns the backstack, the visible page view, transitions and page lifecycle. Destinations are
 * typed routes with their own entry ids; navigation during a transition is queued once.
 */
internal abstract class NavHost(context: Context) : FrameLayout(context) {
    private val pageAnimationMs =
        getResources().getInteger(android.R.integer.config_shortAnimTime) + 40

    protected val host: FrameLayout
    private val stack = NavBackStack<NavEntry>()
    private var nextId = 1L
    private var currentView: View? = null
    private var transitioning = false
    private var pending: PendingNavigation? = null
    private var disposed = false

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

    /** Builds the destination for a typed route and its unique entry id. */
    protected abstract fun createEntry(id: Long, route: NavRoute): NavEntry?

    /** Pushes a route, or replaces the whole stack when [clearStack] is set. */
    protected fun navigate(route: NavRoute, forward: Boolean, clearStack: Boolean): Boolean {
        if (disposed) return false
        if (transitioning) {
            if (pending == null) pending = PendingNavigation(route, forward, clearStack)
            return true
        }
        return performNavigate(route, forward, clearStack)
    }

    /** Re-reads the visible page after settings changed outside its own controls. */
    protected fun refreshCurrent() {
        if (disposed || transitioning) return
        val entry = stack.peek() ?: return
        val session = entry.session
        if (session != null) session.resume()
        val resumed = entry.onResumed
        if (resumed != null) resumed.run()
    }

    /**
     * Pops one page. Returns false only when the root is showing and no transition is running,
     * so the caller can close the screen with the guard already clear.
     */
    protected fun popBack(): Boolean {
        if (disposed) return false
        if (transitioning) return true
        if (stack.size() <= 1) return false
        val popped = stack.pop()
        if (popped == null) return false
        val poppedSession = popped.session
        if (poppedSession != null) poppedSession.close()
        val target = stack.peek()
        if (target == null) return false
        val outgoing = currentView
        if (outgoing == null) return false

        ScrollState.restore(target.savedScroll, target.page.scroll)

        transitioning = true
        PageTransition.slide(
            host,
            outgoing,
            target.page.root,
            false,
            pageDistance(),
            pageAnimationMs,
            {
                    if (disposed) return@slide
                    host.removeView(outgoing)
                    outgoing.translationX = 0f
                    currentView = target.page.root
                    transitioning = false
                    val session = target.session
                    if (session != null) session.resume()
                    val resumed = target.onResumed
                    if (resumed != null) resumed.run()
                    runPending()
                },
        )
        return true
    }

    private fun performNavigate(
        route: NavRoute,
        forward: Boolean,
        clearStack: Boolean,
    ): Boolean {
        val id = nextId
        nextId++
        val entry = createEntry(id, route)
        if (entry == null) return false
        val outgoing = currentView
        if (clearStack) {
            closeStackEntries()
        } else {
            val current = stack.peek()
            if (current != null) {
                current.savedScroll = ScrollState.capture(current.page.scroll)
                val session = current.session
                if (session != null) session.pause()
            }
        }
        stack.push(entry)
        ScrollState.restore(entry.savedScroll, entry.page.scroll)

        val incoming = entry.page.root
        if (outgoing == null) {
            currentView = incoming
            host.addView(incoming, PageScaffold.params())
            activateNewEntry(entry)
            runPending()
            return true
        }

        transitioning = true
        PageTransition.slide(
            host,
            outgoing,
            incoming,
            forward,
            pageDistance(),
            pageAnimationMs,
            {
                    if (disposed) return@slide
                    host.removeView(outgoing)
                    outgoing.translationX = 0f
                    currentView = incoming
                    transitioning = false
                    activateNewEntry(entry)
                    runPending()
                },
        )
        return true
    }

    private fun activateNewEntry(entry: NavEntry) {
        val session = entry.session
        if (session != null) session.start()
        val started = entry.onStarted
        if (started != null) started.run()
    }

    private fun runPending() {
        if (disposed || transitioning) return
        val next = pending
        if (next == null) return
        pending = null
        performNavigate(next.route, next.forward, next.clearStack)
    }

    private fun pageDistance(): Int {
        val hostWidth = host.width
        if (hostWidth > 0) return hostWidth
        return resources.displayMetrics.widthPixels
    }

    private fun closeStackEntries() {
        val removed = stack.clear()
        var index = 0
        while (index < removed.size) {
            val session = removed.get(index).session
            if (session != null) session.close()
            index++
        }
    }

    override fun onDetachedFromWindow() {
        disposed = true
        pending = null
        closeStackEntries()
        host.removeAllViews()
        currentView = null
        transitioning = false
        super.onDetachedFromWindow()
    }
}

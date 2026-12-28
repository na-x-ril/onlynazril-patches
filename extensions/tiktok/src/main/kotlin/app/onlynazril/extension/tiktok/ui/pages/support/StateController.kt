@file:Suppress("PLATFORM_CLASS_MAPPED_TO_KOTLIN")

package app.onlynazril.extension.tiktok.ui.pages.support

import android.content.Context

import app.onlynazril.extension.tiktok.ui.shell.PageSession

internal interface StateSink<S> {
    fun render(state: S)
}

/**
 * Shared lifecycle for page controllers: one immutable state snapshot, rendered by one attached
 * view, and dropped when the page leaves the display.
 */
internal abstract class StateController<S>(protected val context: Context) : PageSession {
    private var sink: StateSink<S>? = null

    @Volatile
    protected var closing = false

    fun attach(listener: StateSink<S>) {
        sink = listener
    }

    fun snapshot(): S = readState()

    fun start() {
        if (closing) return
        publish(readState())
    }

    override fun close() {
        closing = true
        sink = null
    }

    protected fun publish(state: S) {
        val listener = sink
        if (listener != null) listener.render(state)
    }

    protected abstract fun readState(): S
}

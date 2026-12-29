package app.onlynazril.extension.tiktok.ui.shell

/** A page-scoped controller driven by the navigation host. */
internal interface PageSession {
    fun start()
    fun pause()
    fun resume()
    fun close()
}

@file:Suppress("PLATFORM_CLASS_MAPPED_TO_KOTLIN")

package app.onlynazril.extension.tiktok.ui.shell

/** A page-scoped controller the screen closes when that page leaves the display. */
internal interface PageSession {
    fun close()
}

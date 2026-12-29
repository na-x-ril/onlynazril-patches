@file:Suppress("PLATFORM_CLASS_MAPPED_TO_KOTLIN")

package app.onlynazril.extension.tiktok.ui.navigation

import app.onlynazril.extension.tiktok.ui.shell.Page
import app.onlynazril.extension.tiktok.ui.shell.PageSession
import app.onlynazril.extension.tiktok.ui.shell.SavedScroll

/**
 * One live page in the backstack: its own id, built view, controller, scroll snapshot and the
 * one-off hooks that run after the transition settles. Keeping the page alive restores search
 * text and scroll without rebuilding it.
 */
internal class NavEntry(
    val id: Long,
    val route: NavRoute,
    val page: Page,
    val session: PageSession?,
    val onStarted: Runnable?,
    val onResumed: Runnable?,
) {
    var savedScroll: SavedScroll? = null
}

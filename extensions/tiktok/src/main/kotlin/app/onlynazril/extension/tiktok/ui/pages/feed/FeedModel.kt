package app.onlynazril.extension.tiktok.ui.pages.feed

import app.onlynazril.extension.tiktok.Surfaces
import app.onlynazril.extension.tiktok.settings.ZoomOutSettings

/** {surface id, title, summary} for the handle stamp surface rows. */
internal val FEED_SURFACE_ROWS: Array<Array<String>> = arrayOf(
    arrayOf(Surfaces.FEED, "Feed videos", "The author line, the region and the post time in the feed."),
    arrayOf(Surfaces.COMMENTS, "Comments", "Comment authors and their region."),
    arrayOf(Surfaces.REPOSTS, "Reposts sheet", "Reposters in the reposts sheet, with their region."),
    arrayOf(Surfaces.SEARCH, "Search users", "The @handle on user rows in search results."),
)

internal val FEED_REGION_MODES: Array<String> = arrayOf("Off", "Code", "Name")

internal val FEED_ZOOM_POSITION_LABELS: Array<String> =
    arrayOf("TikTok default", "Top", "Center", "Bottom")

/**
 * Dialog indexes follow [FEED_ZOOM_POSITION_LABELS], while the stored values keep the original
 * Top/Center/Bottom/TikTok-order numbers so existing preferences stay valid.
 */
internal val FEED_ZOOM_POSITION_VALUES: IntArray = intArrayOf(
    ZoomOutSettings.POSITION_TIKTOK_DEFAULT,
    ZoomOutSettings.POSITION_TOP,
    ZoomOutSettings.POSITION_CENTER,
    ZoomOutSettings.POSITION_BOTTOM,
)

internal fun feedZoomPositionIndex(value: Int): Int {
    var index = 0
    while (index < FEED_ZOOM_POSITION_VALUES.size) {
        if (FEED_ZOOM_POSITION_VALUES[index] == value) return index
        index++
    }
    return 0
}

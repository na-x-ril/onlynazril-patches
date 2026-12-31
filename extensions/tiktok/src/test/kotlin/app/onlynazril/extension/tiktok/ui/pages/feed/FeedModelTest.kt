package app.onlynazril.extension.tiktok.ui.pages.feed

import junit.framework.TestCase.assertEquals
import org.junit.Test

import app.onlynazril.extension.tiktok.settings.ZoomOutSettings

class FeedModelTest {
    @Test
    fun zoomPositionValuesKeepStoredOrder() {
        assertEquals(ZoomOutSettings.POSITION_TIKTOK_DEFAULT, FEED_ZOOM_POSITION_VALUES[0])
        assertEquals(ZoomOutSettings.POSITION_TOP, FEED_ZOOM_POSITION_VALUES[1])
        assertEquals(ZoomOutSettings.POSITION_CENTER, FEED_ZOOM_POSITION_VALUES[2])
        assertEquals(ZoomOutSettings.POSITION_BOTTOM, FEED_ZOOM_POSITION_VALUES[3])
    }

    @Test
    fun zoomPositionIndexMapsStoredValueToDialogIndex() {
        assertEquals(1, feedZoomPositionIndex(ZoomOutSettings.POSITION_TOP))
        assertEquals(0, feedZoomPositionIndex(-1))
    }
}

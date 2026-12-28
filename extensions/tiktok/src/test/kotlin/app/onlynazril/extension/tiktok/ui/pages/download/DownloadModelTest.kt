package app.onlynazril.extension.tiktok.ui.pages.download

import junit.framework.TestCase.assertFalse
import junit.framework.TestCase.assertTrue
import org.junit.Test

class DownloadModelTest {
    @Test
    fun downloadUiStateKeepsChildrenIndependentFromMaster() {
        val state = downloadUiState(
            downloadEnabled = false,
            noWatermark = true,
            everySheet = false,
            bestQuality = true,
        )

        assertFalse(state.downloadEnabled)
        assertTrue(state.noWatermark)
        assertFalse(state.everySheet)
        assertTrue(state.bestQuality)
    }
}

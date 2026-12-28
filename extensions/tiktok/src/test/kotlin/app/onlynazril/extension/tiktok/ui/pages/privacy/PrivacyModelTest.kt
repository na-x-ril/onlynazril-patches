package app.onlynazril.extension.tiktok.ui.pages.privacy

import junit.framework.TestCase.assertFalse
import junit.framework.TestCase.assertTrue
import org.junit.Test

class PrivacyModelTest {
    @Test
    fun privacyUiStateCarriesSnapshotValues() {
        val state = privacyUiState(captchaHidden = true, contactsPopupRemoved = false)

        assertTrue(state.captchaHidden)
        assertFalse(state.contactsPopupRemoved)
    }

    @Test
    fun privacyUiStateKeepsFalseValues() {
        val state = privacyUiState(captchaHidden = false, contactsPopupRemoved = true)

        assertFalse(state.captchaHidden)
        assertTrue(state.contactsPopupRemoved)
    }
}

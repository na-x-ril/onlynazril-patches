package app.onlynazril.extension.tiktok.ui.pages.content

import junit.framework.TestCase.assertEquals
import junit.framework.TestCase.assertNull
import org.junit.Test

class ContentModelTest {
    @Test
    fun selectedFontIsMarkedInUse() {
        assertEquals("In use", fontRowSummary("Inter.ttf", "Inter.ttf"))
    }

    @Test
    fun otherFontHasNoSummary() {
        assertNull(fontRowSummary("Inter.ttf", "Roboto.ttf"))
        assertNull(fontRowSummary("Inter.ttf", null))
    }
}

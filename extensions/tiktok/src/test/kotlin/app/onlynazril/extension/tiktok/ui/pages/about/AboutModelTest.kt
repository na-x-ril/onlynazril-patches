package app.onlynazril.extension.tiktok.ui.pages.about

import junit.framework.TestCase.assertEquals
import junit.framework.TestCase.assertFalse
import junit.framework.TestCase.assertTrue
import org.junit.Test

class AboutModelTest {
    @Test
    fun versionSummaryIncludesSuffixAndBuild() {
        val text = aboutVersionSummary(" 48.3.3", "b136")

        assertTrue(
            "Tweaks for TikTok 48.3.3. The display name is read, never rewritten. Build b136."
                .equals(text),
        )
    }

    @Test
    fun diagnosticsReportUsesFallbackWhenLogIsNotWrittenYet() {
        val text = aboutDiagnosticsReport("b136", "12 videos", "5 resumes", null)

        assertEquals(
            "Build b136\nFeed filter: 12 videos\nResume playback: 5 resumes\nLog: not written yet",
            text,
        )
        assertFalse("Log: not written yet".equals(aboutDiagnosticsReport("b136", "x", "y", "/tmp/log")))
    }

    @Test
    fun aboutUiStateCarriesSnapshotValues() {
        val state = aboutUiState(
            verbose = true,
            versionSuffix = " 1.0",
            build = "b136",
            feedFilter = "f",
            resumePlayback = "r",
            logPath = "/tmp/tiktokhandle.log",
        )

        assertTrue(state.verbose)
        assertTrue(
            "Tweaks for TikTok 1.0. The display name is read, never rewritten. Build b136."
                .equals(state.versionSummary),
        )
        assertTrue(
            "Build b136\nFeed filter: f\nResume playback: r\nLog: /tmp/tiktokhandle.log"
                .equals(state.diagnostics),
        )
    }
}

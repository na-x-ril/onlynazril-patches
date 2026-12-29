@file:Suppress("PLATFORM_CLASS_MAPPED_TO_KOTLIN")

package app.onlynazril.extension.tiktok.ui.pages.root

import android.content.Context

import app.onlynazril.extension.tiktok.settings.CaptchaSettings
import app.onlynazril.extension.tiktok.settings.DownloadSettings
import app.onlynazril.extension.tiktok.settings.RefreshRateSettings
import app.onlynazril.extension.tiktok.ui.pages.misc.MISC_RATE_LABELS
import app.onlynazril.extension.tiktok.ui.pages.misc.miscRateIndex
import app.onlynazril.extension.tiktok.ui.pages.support.StateController
import app.onlynazril.extension.tiktok.ui.support.Category

/** Owns the root list's dynamic summaries; the view only binds the snapshot. */
internal class RootController(context: Context) : StateController<RootUiState>(context) {
    override fun readState(): RootUiState {
        val privacyTitle = if (CaptchaSettings.isEnabled(context)) {
            "CAPTCHA hidden."
        } else {
            "CAPTCHA shown."
        }
        val downloadSummary = if (DownloadSettings.isEnabled(context)) {
            "On. Watermark, share sheets and quality."
        } else {
            "Off. Nothing is downloaded unless the share sheet asks for it."
        }
        val fps = RefreshRateSettings.fps(context)
        return RootUiState(
            Category.FEED.summary,
            Category.CONTENT.summary,
            privacyTitle,
            downloadSummary,
            "Refresh rate: " + MISC_RATE_LABELS[miscRateIndex(fps)],
            Category.ABOUT.summary,
        )
    }
}

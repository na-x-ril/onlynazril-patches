@file:Suppress("PLATFORM_CLASS_MAPPED_TO_KOTLIN")

package app.onlynazril.extension.tiktok.ui.pages.download

import android.content.Context

import app.onlynazril.extension.tiktok.settings.DownloadSettings
import app.onlynazril.extension.tiktok.ui.pages.support.StateController

internal interface DownloadEvents {
    fun onDownloadChanged(checked: Boolean)
    fun onNoWatermarkChanged(checked: Boolean)
    fun onEverySheetChanged(checked: Boolean)
    fun onBestQualityChanged(checked: Boolean)
}

/** Owns the Download page's settings reads and writes. */
internal class DownloadController(context: Context) :
    StateController<DownloadUiState>(context),
    DownloadEvents {

    override fun onDownloadChanged(checked: Boolean) {
        if (closing) return
        DownloadSettings.setEnabled(context, checked)
        publish(readState())
    }

    override fun onNoWatermarkChanged(checked: Boolean) {
        if (closing) return
        DownloadSettings.setNoWatermarkEnabled(context, checked)
        publish(readState())
    }

    override fun onEverySheetChanged(checked: Boolean) {
        if (closing) return
        DownloadSettings.setEverySheetEnabled(context, checked)
        publish(readState())
    }

    override fun onBestQualityChanged(checked: Boolean) {
        if (closing) return
        DownloadSettings.setBestQualityEnabled(context, checked)
        publish(readState())
    }

    override fun readState(): DownloadUiState {
        return downloadUiState(
            DownloadSettings.isEnabled(context),
            DownloadSettings.isNoWatermarkEnabled(context),
            DownloadSettings.isEverySheetEnabled(context),
            DownloadSettings.isBestQualityEnabled(context),
        )
    }
}

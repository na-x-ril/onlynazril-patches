package app.onlynazril.extension.tiktok.ui.pages.download

import android.content.Context
import android.widget.LinearLayout

import app.onlynazril.extension.tiktok.ui.components.RowView
import app.onlynazril.extension.tiktok.ui.components.SectionHeader
import app.onlynazril.extension.tiktok.ui.components.SettingRow
import app.onlynazril.extension.tiktok.ui.pages.support.RowEnabledSlot
import app.onlynazril.extension.tiktok.ui.pages.support.StateSink
import app.onlynazril.extension.tiktok.ui.pages.support.ToggleSlot

/** Renders [DownloadUiState] into the Download page rows; it never reads settings or runs actions. */
internal class DownloadPageView(
    private val context: Context,
    private val content: LinearLayout,
) : StateSink<DownloadUiState> {
    private var events: DownloadEvents? = null
    private var masterSlot: ToggleSlot? = null
    private var noWatermarkSlot: ToggleSlot? = null
    private var noWatermarkRowSlot: RowEnabledSlot? = null
    private var everySheetSlot: ToggleSlot? = null
    private var everySheetRowSlot: RowEnabledSlot? = null
    private var bestQualitySlot: ToggleSlot? = null
    private var bestQualityRowSlot: RowEnabledSlot? = null

    fun build(listener: DownloadEvents) {
        if (events != null) return
        events = listener

        content.addView(SectionHeader.create(context, "Download"))
        val master = SettingRow.toggle(context, false) { checked ->
            events?.onDownloadChanged(checked)
        }
        masterSlot = ToggleSlot(master)
        content.addView(
            RowView(
                context,
                "Download",
                "Fetch the media from the share sheet. Each part below has its own switch.",
                master,
            ),
        )

        content.addView(SettingRow.divider(context))
        val noWatermark = SettingRow.toggle(context, false) { checked ->
            events?.onNoWatermarkChanged(checked)
        }
        noWatermarkSlot = ToggleSlot(noWatermark)
        val noWatermarkRow = RowView(
            context,
            "No watermark",
            "Take the address that carries no watermark.",
            noWatermark,
        )
        noWatermarkRowSlot = RowEnabledSlot(noWatermarkRow)
        content.addView(noWatermarkRow)

        content.addView(SettingRow.divider(context))
        val everySheet = SettingRow.toggle(context, false) { checked ->
            events?.onEverySheetChanged(checked)
        }
        everySheetSlot = ToggleSlot(everySheet)
        val everySheetRow = RowView(
            context,
            "Every share sheet",
            "Offer the row for a video as well, not only for a photo post.",
            everySheet,
        )
        everySheetRowSlot = RowEnabledSlot(everySheetRow)
        content.addView(everySheetRow)

        content.addView(SettingRow.divider(context))
        val bestQuality = SettingRow.toggle(context, false) { checked ->
            events?.onBestQualityChanged(checked)
        }
        bestQualitySlot = ToggleSlot(bestQuality)
        val bestQualityRow = RowView(
            context,
            "Best quality",
            "Take the highest quality among the variants this feed carries, not the highest "
                + "the server has: a lower one is possible when the feed omits the top.",
            bestQuality,
        )
        bestQualityRowSlot = RowEnabledSlot(bestQualityRow)
        content.addView(bestQualityRow)
    }

    override fun render(state: DownloadUiState) {
        masterSlot?.bind(state.downloadEnabled)
        noWatermarkSlot?.bind(state.noWatermark)
        noWatermarkRowSlot?.bind(state.downloadEnabled)
        everySheetSlot?.bind(state.everySheet)
        everySheetRowSlot?.bind(state.downloadEnabled)
        bestQualitySlot?.bind(state.bestQuality)
        bestQualityRowSlot?.bind(state.downloadEnabled)
    }
}

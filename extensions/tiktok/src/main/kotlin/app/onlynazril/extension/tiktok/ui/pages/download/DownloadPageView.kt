@file:Suppress("PLATFORM_CLASS_MAPPED_TO_KOTLIN")

package app.onlynazril.extension.tiktok.ui.pages.download

import android.content.Context
import android.widget.LinearLayout

import app.onlynazril.extension.tiktok.ui.components.RowView
import app.onlynazril.extension.tiktok.ui.components.SectionHeader
import app.onlynazril.extension.tiktok.ui.components.SettingRow
import app.onlynazril.extension.tiktok.ui.components.ToggleView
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
        val master = ToggleView(context)
        master.setOnCheckedChangeListener(object : ToggleView.OnCheckedChangeListener {
            override fun onCheckedChanged(checked: Boolean) {
                val current = events
                if (current != null) current.onDownloadChanged(checked)
            }
        })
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
        val noWatermark = toggle(
            object : ToggleView.OnCheckedChangeListener {
                override fun onCheckedChanged(checked: Boolean) {
                    val current = events
                    if (current != null) current.onNoWatermarkChanged(checked)
                }
            },
        )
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
        val everySheet = toggle(
            object : ToggleView.OnCheckedChangeListener {
                override fun onCheckedChanged(checked: Boolean) {
                    val current = events
                    if (current != null) current.onEverySheetChanged(checked)
                }
            },
        )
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
        val bestQuality = toggle(
            object : ToggleView.OnCheckedChangeListener {
                override fun onCheckedChanged(checked: Boolean) {
                    val current = events
                    if (current != null) current.onBestQualityChanged(checked)
                }
            },
        )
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

    private fun toggle(listener: ToggleView.OnCheckedChangeListener): ToggleView {
        val view = ToggleView(context)
        view.setOnCheckedChangeListener(listener)
        return view
    }

    override fun render(state: DownloadUiState) {
        val master = masterSlot
        if (master != null) master.bind(state.downloadEnabled)
        val noWatermark = noWatermarkSlot
        if (noWatermark != null) noWatermark.bind(state.noWatermark)
        val noWatermarkRow = noWatermarkRowSlot
        if (noWatermarkRow != null) noWatermarkRow.bind(state.downloadEnabled)
        val everySheet = everySheetSlot
        if (everySheet != null) everySheet.bind(state.everySheet)
        val everySheetRow = everySheetRowSlot
        if (everySheetRow != null) everySheetRow.bind(state.downloadEnabled)
        val bestQuality = bestQualitySlot
        if (bestQuality != null) bestQuality.bind(state.bestQuality)
        val bestQualityRow = bestQualityRowSlot
        if (bestQualityRow != null) bestQualityRow.bind(state.downloadEnabled)
    }
}

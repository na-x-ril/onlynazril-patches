@file:Suppress("PLATFORM_CLASS_MAPPED_TO_KOTLIN")

package app.onlynazril.extension.tiktok.ui.pages.feed

import android.content.Context

import java.util.Locale

import app.onlynazril.extension.tiktok.AppLocale
import app.onlynazril.extension.tiktok.CountryName
import app.onlynazril.extension.tiktok.settings.AlwaysShowSeekBarSettings
import app.onlynazril.extension.tiktok.settings.FeedFilterSettings
import app.onlynazril.extension.tiktok.settings.FeedSearchSettings
import app.onlynazril.extension.tiktok.settings.HandleSettings
import app.onlynazril.extension.tiktok.settings.PauseImageSearchSettings
import app.onlynazril.extension.tiktok.settings.PostDateFormat
import app.onlynazril.extension.tiktok.settings.ResumePlaybackSettings
import app.onlynazril.extension.tiktok.settings.SpeedOnlySettings
import app.onlynazril.extension.tiktok.settings.ZoomOutSettings
import app.onlynazril.extension.tiktok.ui.dialogs.PatternDialog
import app.onlynazril.extension.tiktok.ui.pages.support.StateController
import app.onlynazril.extension.tiktok.ui.support.trimText

internal interface FeedEvents {
    fun onHandleEnabledChanged(checked: Boolean)
    fun onCopyOnHoldChanged(checked: Boolean)
    fun onSurfaceChanged(surface: String, checked: Boolean)
    fun onRegionModeChanged(index: Int)
    fun onPostTimeChanged(checked: Boolean)
    fun onCompactTimeChanged(checked: Boolean)
    fun onDateFormatChanged(index: Int)
    fun onEditPattern()
    fun onClockChanged(checked: Boolean)
    fun onAdsFilteredChanged(checked: Boolean)
    fun onSurveyFilteredChanged(checked: Boolean)
    fun onLiveFilteredChanged(checked: Boolean)
    fun onDramaFilteredChanged(checked: Boolean)
    fun onShopFilteredChanged(checked: Boolean)
    fun onViewsRangeChanged(min: Long, max: Long)
    fun onLikesRangeChanged(min: Long, max: Long)
    fun onSeekBarChanged(checked: Boolean)
    fun onZoomOutChanged(checked: Boolean)
    fun onZoomScaleChanged(percent: Long)
    fun onZoomPositionChanged(index: Int)
    fun onResumeChanged(checked: Boolean)
    fun onResumeStartChanged(seconds: Long)
    fun onResumeEndChanged(seconds: Long)
    fun onSpeedUpOnlyChanged(checked: Boolean)
    fun onPauseImageSearchChanged(checked: Boolean)
    fun onFeedSearchChanged(checked: Boolean)
    fun onFeedFilterInfo()
    fun regionDetails(): Array<String>
    fun dateDetails(): Array<String>
}

internal interface FeedHost {
    fun showFeedFilterInfo()
}

/**
 * Owns the Feed page's settings reads, writes and side effects. The view only binds a snapshot
 * and forwards user events here.
 */
internal class FeedController(
    context: Context,
    private val host: FeedHost,
) : StateController<FeedUiState>(context), FeedEvents {

    override fun onHandleEnabledChanged(checked: Boolean) {
        if (closing) return
        HandleSettings.setEnabled(context, checked)
        publish(readState())
    }

    override fun onCopyOnHoldChanged(checked: Boolean) {
        if (closing) return
        HandleSettings.setCopyOnHoldEnabled(context, checked)
        publish(readState())
    }

    override fun onSurfaceChanged(surface: String, checked: Boolean) {
        if (closing) return
        HandleSettings.setSurfaceEnabled(context, surface, checked)
        publish(readState())
    }

    override fun onRegionModeChanged(index: Int) {
        if (closing) return
        HandleSettings.setRegionMode(context, index)
        publish(readState())
    }

    override fun onPostTimeChanged(checked: Boolean) {
        if (closing) return
        HandleSettings.setPostTimeEnabled(context, checked)
        publish(readState())
    }

    override fun onCompactTimeChanged(checked: Boolean) {
        if (closing) return
        HandleSettings.setCompactEnabled(context, checked)
        publish(readState())
    }

    override fun onDateFormatChanged(index: Int) {
        if (closing) return
        HandleSettings.setDateFormat(context, PostDateFormat.at(index))
        publish(readState())
    }

    override fun onEditPattern() {
        if (closing) return
        PatternDialog.show(
            context,
            "Custom pattern",
            "Letters: d day, M month, y year, H hour, m minute. Quote text with '...'.",
            HandleSettings.customDatePattern(context),
            object : PatternDialog.OnPatternListener {
                override fun onPatternChanged(pattern: String) {
                    if (closing) return
                    HandleSettings.setCustomDatePattern(context, pattern)
                    HandleSettings.setDateFormat(context, PostDateFormat.CUSTOM)
                    publish(readState())
                }
            },
        )
    }

    override fun onClockChanged(checked: Boolean) {
        if (closing) return
        HandleSettings.setClockEnabled(context, checked)
        publish(readState())
    }

    override fun onAdsFilteredChanged(checked: Boolean) {
        if (closing) return
        FeedFilterSettings.setAdsEnabled(context, checked)
        publish(readState())
    }

    override fun onSurveyFilteredChanged(checked: Boolean) {
        if (closing) return
        FeedFilterSettings.setSurveyEnabled(context, checked)
        publish(readState())
    }

    override fun onLiveFilteredChanged(checked: Boolean) {
        if (closing) return
        FeedFilterSettings.setLiveEnabled(context, checked)
        publish(readState())
    }

    override fun onDramaFilteredChanged(checked: Boolean) {
        if (closing) return
        FeedFilterSettings.setDramaEnabled(context, checked)
        publish(readState())
    }

    override fun onShopFilteredChanged(checked: Boolean) {
        if (closing) return
        FeedFilterSettings.setShopEnabled(context, checked)
        publish(readState())
    }

    override fun onViewsRangeChanged(min: Long, max: Long) {
        if (closing) return
        FeedFilterSettings.setViewsRange(context, min, max)
        publish(readState())
    }

    override fun onLikesRangeChanged(min: Long, max: Long) {
        if (closing) return
        FeedFilterSettings.setLikesRange(context, min, max)
        publish(readState())
    }

    override fun onSeekBarChanged(checked: Boolean) {
        if (closing) return
        AlwaysShowSeekBarSettings.setEnabled(context, checked)
        publish(readState())
    }

    override fun onZoomOutChanged(checked: Boolean) {
        if (closing) return
        ZoomOutSettings.setEnabled(context, checked)
        publish(readState())
    }

    override fun onZoomScaleChanged(percent: Long) {
        if (closing) return
        ZoomOutSettings.setScalePercent(context, percent.toInt())
        publish(readState())
    }

    override fun onZoomPositionChanged(index: Int) {
        if (closing) return
        if (index < 0 || index >= FEED_ZOOM_POSITION_VALUES.size) return
        ZoomOutSettings.setVerticalPosition(context, FEED_ZOOM_POSITION_VALUES[index])
        publish(readState())
    }

    override fun onResumeChanged(checked: Boolean) {
        if (closing) return
        ResumePlaybackSettings.setEnabled(context, checked)
        publish(readState())
    }

    override fun onResumeStartChanged(seconds: Long) {
        if (closing) return
        ResumePlaybackSettings.setStartSeconds(context, seconds)
        publish(readState())
    }

    override fun onResumeEndChanged(seconds: Long) {
        if (closing) return
        ResumePlaybackSettings.setEndSeconds(context, seconds)
        publish(readState())
    }

    override fun onSpeedUpOnlyChanged(checked: Boolean) {
        if (closing) return
        SpeedOnlySettings.setEnabled(context, checked)
        publish(readState())
    }

    override fun onPauseImageSearchChanged(checked: Boolean) {
        if (closing) return
        PauseImageSearchSettings.setDisabled(context, checked)
        publish(readState())
    }

    override fun onFeedSearchChanged(checked: Boolean) {
        if (closing) return
        FeedSearchSettings.setHidden(context, checked)
        publish(readState())
    }

    override fun onFeedFilterInfo() {
        if (closing) return
        host.showFeedFilterInfo()
    }

    override fun regionDetails(): Array<String> {
        val country = CountryName.of(context, "ID")
        return arrayOf(
            "28m ago",
            "28m ago \u00b7 ID",
            "28m ago \u00b7 " + country,
        )
    }

    override fun dateDetails(): Array<String> {
        val locale: Locale = AppLocale.of(context)
        val custom = HandleSettings.customDatePattern(context)
        val usable = if (PostDateFormat.isValidPattern(custom, locale)) trimText(custom) else null
        val examples = PostDateFormat.examples(
            locale,
            System.currentTimeMillis() - 400L * 24L * 60L * 60L * 1000L,
            HandleSettings.isClockEnabled(context),
            usable,
        )
        val customIndex = PostDateFormat.CUSTOM.ordinal()
        if (usable == null && customIndex < examples.size) {
            examples[customIndex] = "no pattern set"
        }
        return examples
    }

    override fun readState(): FeedUiState {
        val views = FeedFilterSettings.minMaxViews()
        val likes = FeedFilterSettings.minMaxLikes()
        return FeedUiState(
            HandleSettings.isEnabled(context),
            HandleSettings.isCopyOnHoldEnabled(context),
            HandleSettings.isSurfaceEnabled(context, FEED_SURFACE_ROWS[0][0]),
            HandleSettings.isSurfaceEnabled(context, FEED_SURFACE_ROWS[1][0]),
            HandleSettings.regionMode(context),
            HandleSettings.isPostTimeEnabled(context),
            HandleSettings.isCompactEnabled(context),
            HandleSettings.dateFormat(context).ordinal(),
            HandleSettings.dateFormat(context) === PostDateFormat.CUSTOM,
            HandleSettings.isClockEnabled(context),
            FeedFilterSettings.isAdsEnabled(context),
            FeedFilterSettings.isSurveyEnabled(context),
            FeedFilterSettings.isLiveEnabled(context),
            FeedFilterSettings.isDramaEnabled(context),
            FeedFilterSettings.isShopEnabled(context),
            views[0],
            views[1],
            likes[0],
            likes[1],
            AlwaysShowSeekBarSettings.isEnabled(context),
            ZoomOutSettings.isEnabled(context),
            ZoomOutSettings.scalePercent(context),
            ZoomOutSettings.MIN_SCALE_PERCENT.toLong(),
            ZoomOutSettings.MAX_SCALE_PERCENT.toLong(),
            feedZoomPositionIndex(ZoomOutSettings.verticalPosition(context)),
            ResumePlaybackSettings.isEnabled(context),
            ResumePlaybackSettings.startSeconds(context),
            ResumePlaybackSettings.endSeconds(context),
            SpeedOnlySettings.isEnabled(context),
            PauseImageSearchSettings.isDisabled(context),
            FeedSearchSettings.isHidden(context),
        )
    }
}

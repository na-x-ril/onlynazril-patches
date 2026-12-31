package app.onlynazril.extension.tiktok.ui.pages.misc

import android.content.Context
import android.widget.LinearLayout

import app.onlynazril.extension.tiktok.ui.components.ActionView
import app.onlynazril.extension.tiktok.ui.components.ChevronView
import app.onlynazril.extension.tiktok.ui.components.ChoiceAction
import app.onlynazril.extension.tiktok.ui.components.RowView
import app.onlynazril.extension.tiktok.ui.components.SectionHeader
import app.onlynazril.extension.tiktok.ui.components.SettingRow
import app.onlynazril.extension.tiktok.ui.pages.support.RowEnabledSlot
import app.onlynazril.extension.tiktok.ui.pages.support.StateSink
import app.onlynazril.extension.tiktok.ui.pages.support.ToggleSlot
import app.onlynazril.extension.tiktok.ui.support.onClick

/** Renders [MiscUiState] into the Misc page rows; it never reads settings or runs actions. */
internal class MiscPageView(
    private val context: Context,
    private val content: LinearLayout,
) : StateSink<MiscUiState> {
    private var events: MiscEvents? = null
    private var flagsRow: RowView? = null
    private var boundFlagsSummary: String? = null
    private var avatarLeft: ToggleSlot? = null
    private var appStartup: ToggleSlot? = null
    private var liteMode: ToggleSlot? = null
    private var commentMedia: ToggleSlot? = null
    private var speed3x: ToggleSlot? = null
    private var creatorHd: ToggleSlot? = null
    private var searchAnimation: ToggleSlot? = null
    private var keepScreen: ToggleSlot? = null
    private var keepRefreshRate: ToggleSlot? = null
    private var streakRenew: ToggleSlot? = null
    private var streakRenewTimeRow: RowView? = null
    private var streakRenewTextRow: RowView? = null
    private var streakTargetsRow: RowView? = null
    private var streakStickerRow: RowView? = null
    private var streakResetRow: RowView? = null
    private val streakSettingRows = ArrayList<RowEnabledSlot>()

    fun build(listener: MiscEvents, initialState: MiscUiState) {
        if (events != null) return
        events = listener
        boundFlagsSummary = initialState.flagsSummary
        buildMoreTweaks(initialState)
        buildDisplay()
        buildRefreshRate(initialState)
        buildStreakRenew(initialState)
        buildFlags(initialState)
        buildBackup()
    }

    private fun buildMoreTweaks(initial: MiscUiState) {
        content.addView(SectionHeader.create(context, "More tweaks"))
        content.addView(
            RowView(
                context,
                "Hold to open Tweaks",
                "Long-press this bottom-bar tab to open Tweaks. Applies immediately.",
                ChoiceAction.create(
                    context,
                    "Hold to open Tweaks",
                    "Choose which bottom-bar tab opens Tweaks on a long press.",
                    MISC_HOLD_TARGET_LABELS,
                    initial.holdTargetIndex,
                    { index ->
                        events?.onHoldTargetChanged(index)
                    },
                ),
            ),
        )
        content.addView(SettingRow.divider(context))
        val avatar = SettingRow.toggle(context) { checked ->
            events?.onAvatarLeftChanged(checked)
        }
        avatarLeft = ToggleSlot(avatar)
        content.addView(
            RowView(
                context,
                "Avatar on the left",
                "Forces the full profile left-alignment flag set so the picture and info block "
                    + "stay on the left.",
                avatar,
            ),
        )
        content.addView(SettingRow.divider(context))
        val startup = SettingRow.toggle(context) { checked ->
            events?.onAppStartupChanged(checked)
        }
        appStartup = ToggleSlot(startup)
        content.addView(
            RowView(
                context,
                "Improve app startup",
                "Forces the startup and splash flags: skips the live splash and splash ads, "
                    + "and enables the feed queue buffer optimization. Takes effect after a restart.",
                startup,
            ),
        )
        content.addView(SettingRow.divider(context))
        val lite = SettingRow.toggle(context) { checked ->
            events?.onLiteModeChanged(checked)
        }
        liteMode = ToggleSlot(lite)
        content.addView(
            RowView(
                context,
                "Lite mode startup boost",
                "Forces exp_lite_mode_config=511, enabling every TikTok lite mode downgrade. "
                    + "May speed cold start and background tasks, but can hide or simplify app "
                    + "features. Off by default; takes effect after a restart.",
                lite,
            ),
        )
        content.addView(SettingRow.divider(context))
        val media = SettingRow.toggle(context) { checked ->
            events?.onCommentMediaChanged(checked)
        }
        commentMedia = ToggleSlot(media)
        content.addView(
            RowView(
                context,
                "Unlock comment media",
                "Forces TikTok's comment photo, live photo, multi-photo and sticker flags. "
                    + "Photo uploads use higher quality. Off by default; takes effect after a restart.",
                media,
            ),
        )
        content.addView(SettingRow.divider(context))
        val speed = SettingRow.toggle(context) { checked ->
            events?.onSpeed3xChanged(checked)
        }
        speed3x = ToggleSlot(speed)
        content.addView(
            RowView(
                context,
                "3x playback speed",
                "Forces TikTok's 3x speed and long-press speed-up flags. Off by default; "
                    + "takes effect after a restart.",
                speed,
            ),
        )
        content.addView(SettingRow.divider(context))
        val hd = SettingRow.toggle(context) { checked ->
            events?.onCreatorHdChanged(checked)
        }
        creatorHd = ToggleSlot(hd)
        content.addView(
            RowView(
                context,
                "HD and 4K creator upload",
                "Forces HD/4K import and recording, high-quality video, long video, auto captions "
                    + "and direct source upload flags. Larger files and uploads may be heavier. "
                    + "Off by default; takes effect after a restart.",
                hd,
            ),
        )
        content.addView(SettingRow.divider(context))
        val animation = SettingRow.toggle(context) { checked ->
            events?.onSearchAnimationChanged(checked)
        }
        searchAnimation = ToggleSlot(animation)
        content.addView(
            RowView(
                context,
                "Improve search animation",
                "Open videos from search results with a smoother, or quicker transition.",
                animation,
            ),
        )
    }

    private fun buildDisplay() {
        content.addView(SectionHeader.create(context, "Display"))
        val keepAwake = SettingRow.toggle(context) { checked ->
            events?.onKeepScreenChanged(checked)
        }
        keepScreen = ToggleSlot(keepAwake)
        content.addView(
            RowView(
                context,
                "Keep screen on",
                "Keep the display awake while TikTok is open. Off returns the system screen timeout.",
                keepAwake,
            ),
        )
    }

    private fun buildRefreshRate(initial: MiscUiState) {
        content.addView(SectionHeader.create(context, "Refresh rate"))
        content.addView(
            RowView(
                context,
                "App refresh rate",
                "Ask the app for a fixed rate. Default leaves the choice to Android and TikTok.",
                ChoiceAction.create(
                    context,
                    "App refresh rate",
                    "The panel may pick the closest rate it supports.",
                    MISC_RATE_LABELS,
                    initial.refreshRateIndex,
                    { index ->
                        events?.onRefreshRateChanged(index)
                    },
                ),
            ),
        )
        content.addView(SettingRow.divider(context))
        val keepRate = SettingRow.toggle(context) { checked ->
            events?.onKeepRefreshRateChanged(checked)
        }
        keepRefreshRate = ToggleSlot(keepRate)
        content.addView(
            RowView(
                context,
                "Keep the refresh rate",
                "Stops TikTok from lowering the screen's refresh rate. The fixed app rate above wins while set.",
                keepRate,
            ),
        )
    }

    private fun buildStreakRenew(initial: MiscUiState) {
        content.addView(SectionHeader.create(context, "Daily streak"))
        val toggle = SettingRow.toggle(context) { checked ->
            events?.onStreakRenewChanged(checked)
        }
        streakRenew = ToggleSlot(toggle)
        content.addView(
            RowView(
                context,
                "Daily streak auto-send",
                "At the picked HH:MM:SS time, sends the message below to your streak chats, " +
                    "with the app closed too. The count also shows one extra day locally after " +
                    "that time. Requires ignoring battery optimization. Off by default.",
                toggle,
            ),
        )
        content.addView(SettingRow.divider(context))
        val timeRow = RowView(
            context,
            "Send time (HH:MM:SS)",
            streakRenewTimeSummary(initial.streakRenewSecondsOfDay),
            ChevronView(context),
        )
        timeRow.onClick { events?.onStreakRenewTimeClicked() }
        streakRenewTimeRow = timeRow
        streakSettingRows.add(RowEnabledSlot(timeRow))
        content.addView(timeRow)
        content.addView(SettingRow.divider(context))
        val textRow = RowView(
            context,
            "Daily message",
            streakRenewTextSummary(initial.streakRenewMessageText),
            ChevronView(context),
        )
        textRow.onClick { events?.onStreakRenewTextClicked() }
        streakRenewTextRow = textRow
        streakSettingRows.add(RowEnabledSlot(textRow))
        content.addView(textRow)
        content.addView(SettingRow.divider(context))
        val targetsRow = RowView(
            context,
            "Streak chats",
            streakTargetsSummary(initial.streakRenewTargetCount),
            ChevronView(context),
        )
        targetsRow.onClick { events?.onStreakTargetsClicked() }
        streakTargetsRow = targetsRow
        streakSettingRows.add(RowEnabledSlot(targetsRow))
        content.addView(targetsRow)
        content.addView(SettingRow.divider(context))
        val stickerRow = RowView(
            context,
            "Favorite sticker",
            streakStickerSummary(initial.streakRenewStickerLabel),
            ChevronView(context),
        )
        stickerRow.onClick { events?.onStreakStickerClicked() }
        streakStickerRow = stickerRow
        streakSettingRows.add(RowEnabledSlot(stickerRow))
        content.addView(stickerRow)
        content.addView(
            RowView(
                context,
                "What to send",
                "Text, the picked favorite sticker, or both.",
                ChoiceAction.create(
                    context,
                    "What to send",
                    "Favorite sticker means the sticker picked above.",
                    STREAK_MODE_LABELS,
                    initial.streakRenewModeIndex,
                    { index ->
                        events?.onStreakRenewModeChanged(index)
                    },
                ),
            ).also { row ->
                streakSettingRows.add(RowEnabledSlot(row))
            },
        )
        content.addView(SettingRow.divider(context))
        content.addView(
            RowView(
                context,
                "Retry attempts",
                streakRetrySummary(initial.streakRenewRetryAttempts),
                ChoiceAction.create(
                    context,
                    "Retry attempts",
                    "How many times the daily alarm tries when a send is not confirmed. " +
                        "The first try is included.",
                    STREAK_RETRY_LABELS,
                    STREAK_RETRY_DETAILS,
                    streakRetryIndex(initial.streakRenewRetryAttempts),
                    { index ->
                        events?.onStreakRenewRetryChanged(index)
                    },
                ),
            ).also { row ->
                streakSettingRows.add(RowEnabledSlot(row))
            },
        )
        content.addView(SettingRow.divider(context))
        val resetRow = RowView(
            context,
            "Reset sent mark",
            streakFiredSummary(
                initial.streakRenewLastFiredDay,
                initial.streakRenewTodayEpochDay,
            ),
            ActionView(
                context,
                "Reset",
                {
                    events?.onStreakResetFiredClicked()
                },
            ),
        )
        streakResetRow = resetRow
        streakSettingRows.add(RowEnabledSlot(resetRow))
        content.addView(resetRow)
    }

    private fun buildFlags(initial: MiscUiState) {
        content.addView(SectionHeader.create(context, "Feature flags"))
        val row = RowView(
            context,
            "Feature flags",
            initial.flagsSummary,
            ChevronView(context),
        )
        row.onClick { events?.onOpenFlags() }
        flagsRow = row
        content.addView(row)
    }

    private fun buildBackup() {
        content.addView(SectionHeader.create(context, "Settings backup"))
        content.addView(
            RowView(
                context,
                "Export settings",
                "Save every setting and the imported fonts to a JSON file.",
                ActionView(
                    context,
                    "Export",
                    {
                            events?.onExportSettings()
                        },
                ),
            ),
        )
        content.addView(SettingRow.divider(context))
        content.addView(
            RowView(
                context,
                "Import settings",
                "Load settings and the imported fonts from a JSON file.",
                ActionView(
                    context,
                    "Import",
                    {
                            events?.onImportSettings()
                        },
                ),
            ),
        )
        content.addView(SettingRow.divider(context))
        content.addView(
            RowView(
                context,
                "Reset to defaults",
                "Every switch in this bundle goes back to its default. This cannot be undone.",
                ActionView(
                    context,
                    "Reset",
                    {
                            events?.onResetClicked()
                        },
                ),
            ),
        )
    }

    override fun render(state: MiscUiState) {
        val avatar = avatarLeft
        if (avatar != null) avatar.bind(state.avatarLeft)
        val startup = appStartup
        if (startup != null) startup.bind(state.appStartup)
        val lite = liteMode
        if (lite != null) lite.bind(state.liteMode)
        val media = commentMedia
        if (media != null) media.bind(state.commentMedia)
        val speed = speed3x
        if (speed != null) speed.bind(state.speed3x)
        val hd = creatorHd
        if (hd != null) hd.bind(state.creatorHd)
        val animation = searchAnimation
        if (animation != null) animation.bind(state.searchAnimation)
        val keepAwake = keepScreen
        if (keepAwake != null) keepAwake.bind(state.keepScreenOn)
        val keepRate = keepRefreshRate
        if (keepRate != null) keepRate.bind(state.keepRefreshRate)
        val streak = streakRenew
        if (streak != null) streak.bind(state.streakRenewEnabled)
        var streakRowIndex = 0
        while (streakRowIndex < streakSettingRows.size) {
            streakSettingRows.get(streakRowIndex).bind(state.streakRenewEnabled)
            streakRowIndex++
        }
        val timeRow = streakRenewTimeRow
        if (timeRow != null) {
            timeRow.bind(
                "Send time (HH:MM:SS)",
                streakRenewTimeSummary(state.streakRenewSecondsOfDay),
            )
        }
        val textRow = streakRenewTextRow
        if (textRow != null) {
            textRow.bind("Daily message", streakRenewTextSummary(state.streakRenewMessageText))
        }
        val targets = streakTargetsRow
        if (targets != null) {
            targets.bind("Streak chats", streakTargetsSummary(state.streakRenewTargetCount))
        }
        val sticker = streakStickerRow
        if (sticker != null) {
            sticker.bind(
                "Favorite sticker",
                streakStickerSummary(state.streakRenewStickerLabel),
            )
        }
        val reset = streakResetRow
        if (reset != null) {
            reset.bind(
                "Reset sent mark",
                streakFiredSummary(
                    state.streakRenewLastFiredDay,
                    state.streakRenewTodayEpochDay,
                ),
            )
        }
        val previous = boundFlagsSummary
        val row = flagsRow
        if (row != null && (previous == null || previous != state.flagsSummary)) {
            row.bind("Feature flags", state.flagsSummary)
            boundFlagsSummary = state.flagsSummary
        }
    }
}

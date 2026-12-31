package app.onlynazril.extension.tiktok.ui.pages.misc

import android.content.Context
import android.content.Intent

import java.time.ZoneId

import app.onlynazril.extension.tiktok.KeepScreenBridge
import app.onlynazril.extension.tiktok.internal.Activities
import app.onlynazril.extension.tiktok.internal.RestartPrompt
import app.onlynazril.extension.tiktok.refreshrate.RefreshRate
import app.onlynazril.extension.tiktok.settings.FeedSearchSettings
import app.onlynazril.extension.tiktok.settings.HoldTweaksSettings
import app.onlynazril.extension.tiktok.settings.KeepScreenSettings
import app.onlynazril.extension.tiktok.settings.RefreshRateSettings
import app.onlynazril.extension.tiktok.settings.SettingsBackup
import app.onlynazril.extension.tiktok.settings.SettingsReset
import app.onlynazril.extension.tiktok.settings.StreakRenewSettings
import app.onlynazril.extension.tiktok.settings.overrideCount as flagOverrideCount
import app.onlynazril.extension.tiktok.settings.seenCount as seenFlagCount
import app.onlynazril.extension.tiktok.streakrenew.BackgroundPowerPrompt
import app.onlynazril.extension.tiktok.streakrenew.StreakRenewBridge
import app.onlynazril.extension.tiktok.ui.dialogs.Prompt
import app.onlynazril.extension.tiktok.ui.dialogs.TextInputDialog
import app.onlynazril.extension.tiktok.ui.dialogs.TimeDialog
import app.onlynazril.extension.tiktok.ui.pages.misc.streakpicker.StreakPickerController
import app.onlynazril.extension.tiktok.ui.pages.misc.streakpicker.StreakPickerDialog
import app.onlynazril.extension.tiktok.ui.pages.support.StateController

internal interface MiscEvents {
    fun onHoldTargetChanged(index: Int)
    fun onAvatarLeftChanged(checked: Boolean)
    fun onAppStartupChanged(checked: Boolean)
    fun onLiteModeChanged(checked: Boolean)
    fun onCommentMediaChanged(checked: Boolean)
    fun onSpeed3xChanged(checked: Boolean)
    fun onCreatorHdChanged(checked: Boolean)
    fun onSearchAnimationChanged(checked: Boolean)
    fun onKeepScreenChanged(checked: Boolean)
    fun onRefreshRateChanged(index: Int)
    fun onKeepRefreshRateChanged(checked: Boolean)
    fun onStreakRenewChanged(checked: Boolean)
    fun onStreakRenewTimeClicked()
    fun onStreakRenewTextClicked()
    fun onStreakRenewModeChanged(index: Int)
    fun onStreakRenewRetryChanged(index: Int)
    fun onStreakTargetsClicked()
    fun onStreakStickerClicked()
    fun onStreakResetFiredClicked()
    fun onOpenFlags()
    fun onExportSettings()
    fun onImportSettings()
    fun onResetClicked()
}

internal interface MiscHost {
    fun openFlags()
    fun settingsReset()
}

/**
 * Owns the Misc page's settings reads, writes and side effects. The view only binds a snapshot
 * and forwards user events here.
 */
internal class MiscController(
    context: Context,
    private val host: MiscHost,
) : StateController<MiscUiState>(context), MiscEvents {

    override fun onHoldTargetChanged(index: Int) {
        if (closing) return
        if (index < 0 || index >= HoldTweaksSettings.TARGETS.size) return
        HoldTweaksSettings.setTarget(context, HoldTweaksSettings.TARGETS[index])
        publish(readState())
    }

    override fun onAvatarLeftChanged(checked: Boolean) {
        if (closing) return
        FeedSearchSettings.setProfileAvatarLeftEnabled(context, checked)
        publish(readState())
    }

    override fun onAppStartupChanged(checked: Boolean) {
        if (closing) return
        FeedSearchSettings.setAppStartupEnabled(context, checked)
        publish(readState())
    }

    override fun onLiteModeChanged(checked: Boolean) {
        if (closing) return
        FeedSearchSettings.setLiteModeEnabled(context, checked)
        publish(readState())
    }

    override fun onCommentMediaChanged(checked: Boolean) {
        if (closing) return
        FeedSearchSettings.setCommentMediaEnabled(context, checked)
        publish(readState())
    }

    override fun onSpeed3xChanged(checked: Boolean) {
        if (closing) return
        FeedSearchSettings.setSpeed3xEnabled(context, checked)
        publish(readState())
    }

    override fun onCreatorHdChanged(checked: Boolean) {
        if (closing) return
        FeedSearchSettings.setCreatorHdEnabled(context, checked)
        publish(readState())
    }

    override fun onSearchAnimationChanged(checked: Boolean) {
        if (closing) return
        FeedSearchSettings.setSearchAnimationEnabled(context, checked)
        publish(readState())
    }

    override fun onKeepScreenChanged(checked: Boolean) {
        if (closing) return
        KeepScreenSettings.setEnabled(context, checked)
        KeepScreenBridge.apply(Activities.of(context))
        publish(readState())
    }

    override fun onRefreshRateChanged(index: Int) {
        if (closing) return
        if (index < 0 || index >= RefreshRateSettings.CHOICES.size) return
        RefreshRateSettings.setFps(context, RefreshRateSettings.CHOICES[index])
        if (RefreshRate.isInstalled()) RefreshRate.applyNow(context)
        publish(readState())
    }

    override fun onKeepRefreshRateChanged(checked: Boolean) {
        if (closing) return
        RefreshRateSettings.setKeepRefreshRateEnabled(context, checked)
        publish(readState())
    }

    override fun onStreakRenewChanged(checked: Boolean) {
        if (closing) return
        val allowed = checked && BackgroundPowerPrompt.isIgnoringRestrictions(context)
        StreakRenewSettings.setEnabled(context, allowed)
        StreakRenewSettings.setEnablePending(context, checked && !allowed)
        StreakRenewBridge.scheduleCheck(context)
        if (checked && !allowed) {
            BackgroundPowerPrompt.maybePrompt(context, true)
        }
        publish(readState())
    }

    override fun onStreakRenewTimeClicked() {
        if (closing) return
        TimeDialog.show(
            context,
            "Daily streak time",
            "Swipe the hour, minute and second wheels. The send fires once a day at this local time.",
            StreakRenewSettings.secondsOfDay(context),
        ) { picked ->
            if (closing) return@show
            StreakRenewSettings.setSecondsOfDay(context, picked)
            StreakRenewBridge.scheduleCheck(context)
            publish(readState())
        }
    }

    override fun onStreakRenewTextClicked() {
        if (closing) return
        TextInputDialog.show(
            context,
            "Daily streak message",
            "Free text sent to your streak conversations at the picked time.",
            "Message text",
            StreakRenewSettings.messageText(context),
        ) { text ->
            if (closing) return@show false
            StreakRenewSettings.setMessageText(context, text)
            StreakRenewBridge.scheduleCheck(context)
            publish(readState())
            true
        }
    }

    override fun onStreakRenewModeChanged(index: Int) {
        if (closing) return
        if (index < 0 || index >= STREAK_MODE_VALUES.size) return
        StreakRenewSettings.setSendMode(context, STREAK_MODE_VALUES[index])
        StreakRenewBridge.scheduleCheck(context)
        publish(readState())
    }

    override fun onStreakRenewRetryChanged(index: Int) {
        if (closing) return
        if (index < 0 || index >= STREAK_RETRY_VALUES.size) return
        StreakRenewSettings.setRetryAttempts(context, STREAK_RETRY_VALUES[index])
        StreakRenewBridge.scheduleCheck(context)
        publish(readState())
    }

    override fun onStreakTargetsClicked() {
        if (closing) return
        showStreakUsersPicker()
    }

    override fun onStreakStickerClicked() {
        if (closing) return
        showStreakStickerPicker()
    }

    override fun onStreakResetFiredClicked() {
        if (closing) return
        // Clears today's fired mark and re-arms. A settings change never fires today's send;
        // when the picked time already passed, the next armed alarm is tomorrow's.
        StreakRenewSettings.setLastFiredDay(context, -1L)
        StreakRenewBridge.scheduleCheck(context)
        publish(readState())
    }

    private fun showStreakUsersPicker() {
        val checked = StreakRenewSettings.conversations(context).toSet()
        val controller = StreakPickerController(context) { pickedIds, _, _ ->
            if (closing) return@StreakPickerController
            StreakRenewSettings.setConversations(context, pickedIds)
            StreakRenewBridge.scheduleCheck(context)
            publish(readState())
        }
        val dialog = StreakPickerDialog(context, controller)
        dialog.showUsers(checked)
    }

    private fun showStreakStickerPicker() {
        val controller = StreakPickerController(context) { _, pickedId, pickedLabel ->
            if (closing || pickedId == null) return@StreakPickerController
            StreakRenewSettings.setSticker(context, pickedId, pickedLabel ?: pickedId)
            StreakRenewBridge.scheduleCheck(context)
            publish(readState())
        }
        val dialog = StreakPickerDialog(context, controller)
        dialog.showStickers(StreakRenewSettings.stickerId(context).ifBlank { null })
    }

    override fun onOpenFlags() {
        if (closing) return
        host.openFlags()
    }

    override fun onExportSettings() {
        if (closing) return
        val activity = Activities.of(context)
        if (activity == null || activity.isFinishing) return
        val create = Intent(Intent.ACTION_CREATE_DOCUMENT)
        create.addCategory(Intent.CATEGORY_OPENABLE)
        create.setType("application/json")
        create.putExtra(Intent.EXTRA_TITLE, "tiktok-tweaks-settings.json")
        activity.startActivityForResult(create, SettingsBackup.REQUEST_EXPORT)
    }

    override fun onImportSettings() {
        if (closing) return
        val activity = Activities.of(context)
        if (activity == null || activity.isFinishing) return
        val open = Intent(Intent.ACTION_OPEN_DOCUMENT)
        open.addCategory(Intent.CATEGORY_OPENABLE)
        open.setType("*/*")
        open.putExtra(
            Intent.EXTRA_MIME_TYPES,
            arrayOf("application/json", "text/json", "text/plain", "application/octet-stream"),
        )
        activity.startActivityForResult(open, SettingsBackup.REQUEST_IMPORT)
    }

    override fun onResetClicked() {
        if (closing) return
        Prompt.show(
            context,
            "Reset settings?",
            "Every switch goes back to its default. Imported filters, the chosen font "
                + "and the saved surfaces are cleared too.",
            "Reset",
            {
                    if (closing) return@show
                    SettingsReset.reset(context)
                    host.settingsReset()
                    RestartPrompt.askNow(context)
                },
        )
    }

    override fun readState(): MiscUiState {
        val fps = RefreshRateSettings.fps(context)
        return MiscUiState(
            miscHoldTargetIndex(HoldTweaksSettings.target(context)),
            FeedSearchSettings.isProfileAvatarLeftEnabled(context),
            FeedSearchSettings.isAppStartupEnabled(context),
            FeedSearchSettings.isLiteModeEnabled(context),
            FeedSearchSettings.isCommentMediaEnabled(context),
            FeedSearchSettings.isSpeed3xEnabled(context),
            FeedSearchSettings.isCreatorHdEnabled(context),
            FeedSearchSettings.isSearchAnimationEnabled(context),
            KeepScreenSettings.isEnabled(context),
            miscRateIndex(fps),
            RefreshRateSettings.isKeepRefreshRateEnabled(context),
            StreakRenewSettings.isEnabled(context),
            StreakRenewSettings.secondsOfDay(context),
            StreakRenewSettings.messageText(context),
            streakModeIndex(StreakRenewSettings.sendMode(context)),
            StreakRenewSettings.retryAttempts(context),
            StreakRenewSettings.conversations(context).size,
            StreakRenewSettings.stickerLabel(context),
            StreakRenewSettings.lastFiredDay(context),
            StreakRenewSettings.epochDay(System.currentTimeMillis(), ZoneId.systemDefault()),
            miscFlagsSummary(seenFlagCount(), flagOverrideCount()),
        )
    }
}

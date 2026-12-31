package app.onlynazril.extension.tiktok.ui.pages.misc.streakpicker

import android.app.Activity
import android.content.Context
import android.graphics.Color
import android.view.Gravity
import android.view.View
import android.widget.AbsListView
import android.widget.GridView
import android.widget.ListView

import app.onlynazril.extension.tiktok.internal.Activities
import app.onlynazril.extension.tiktok.ui.components.ActionView
import app.onlynazril.extension.tiktok.ui.dialogs.DialogKit
import app.onlynazril.extension.tiktok.ui.pages.misc.STREAK_PICKER_CONTENT
import app.onlynazril.extension.tiktok.ui.support.horizontalLayout
import app.onlynazril.extension.tiktok.ui.support.linearParams
import app.onlynazril.extension.tiktok.ui.support.setPaddingDp
import app.onlynazril.extension.tiktok.ui.support.textView
import app.onlynazril.extension.tiktok.ui.theme.Tokens
import app.onlynazril.extension.tiktok.ui.theme.dp

/**
 * The streak picker dialogs: view only.
 *
 * The controller owns the fetch, the snapshot and the checked set; this file builds the panel,
 * attaches the recycled adapters, and forwards taps. Saving never happens here: the host screen
 * receives the pick through the controller's listener after the dialog closes.
 */
internal class StreakPickerDialog(
    context: Context,
    private val controller: StreakPickerController,
) : StreakTargetListener, StreakStickerListener {

    private val activity: Activity? = Activities.of(context)
    private val targetAdapter: StreakTargetAdapter =
        StreakTargetAdapter(context, this)
    private val stickerAdapter: StreakStickerGridAdapter =
        StreakStickerGridAdapter(context, this)
    private var dialog: android.app.Dialog? = null
    private var shownKind = -1

    fun showUsers(currentlyChecked: Set<String>) {
        val host = activity ?: return
        if (host.isFinishing) return
        val panel = buildPanel(host, StreakPickerUiState.KIND_USERS)
        val created = DialogKit.create(host)
        dialog = created
        shownKind = StreakPickerUiState.KIND_USERS
        created.setContentView(panel)
        created.setOnDismissListener {
            dialog = null
            controller.close()
        }
        DialogKit.show(created, host)
        controller.attachDialog(renderer)
        controller.openUsers(currentlyChecked)
    }

    fun showStickers(currentStickerId: String? = null) {
        val host = activity ?: return
        if (host.isFinishing) return
        val panel = buildPanel(host, StreakPickerUiState.KIND_STICKERS)
        val created = DialogKit.create(host)
        dialog = created
        shownKind = StreakPickerUiState.KIND_STICKERS
        created.setContentView(panel)
        created.setOnDismissListener {
            dialog = null
            controller.close()
        }
        DialogKit.show(created, host)
        controller.attachDialog(renderer)
        controller.openStickers(currentStickerId)
    }

    override fun onTargetClicked(conversationId: String) {
        controller.onTargetToggled(conversationId)
    }

    override fun onStickerClicked(stickerId: String) {
        // Selection only: the dialog stays open so the pick can be changed. Save closes it.
        controller.onStickerSelected(stickerId)
    }

    private val renderer = object : app.onlynazril.extension.tiktok.ui.pages.support.StateSink<StreakPickerUiState> {
        override fun render(state: StreakPickerUiState) {
            renderState(state)
        }
    }

    private fun renderState(state: StreakPickerUiState) {
        if (state.kind == StreakPickerUiState.KIND_USERS) {
            if (state.phase == STREAK_PICKER_CONTENT) {
                targetAdapter.showContent(state.targets, state.checkedIds)
            } else {
                targetAdapter.showNote(state.phase, state.message)
            }
        } else {
            if (state.phase == STREAK_PICKER_CONTENT) {
                stickerAdapter.showContent(state.stickers, state.selectedStickerId)
            } else {
                stickerAdapter.showNote(state.phase, state.message)
            }
        }
    }

    private fun buildPanel(host: Activity, kind: Int): View {
        val column = DialogKit.column(host)
        val title = if (kind == StreakPickerUiState.KIND_USERS) {
            "Streak chats"
        } else {
            "Favorite sticker"
        }
        val hint = if (kind == StreakPickerUiState.KIND_USERS) {
            "Chats with an active streak. The daily message goes to the checked ones."
        } else {
            "Sent daily in sticker modes. Tap one to pick it."
        }
        // Same rhythm as the feed-filter notice (`Prompt.inform`): title, one SPACE_4 gap,
        // body, and the list/actions keep the panel's uniform inset from `DialogKit.column`.
        val heading = host.textView(
            text = title,
            sizeSp = Tokens.PANEL_TITLE_SP,
            bold = true,
            gravity = Gravity.CENTER,
        )
        heading.setLineSpacing(host.dp(Tokens.SPACE_1).toFloat(), 1f)
        column.addView(heading, host.linearParams())
        val body = host.textView(
            text = hint,
            sizeSp = Tokens.SUBTITLE_SP,
            color = Tokens.TEXT_SECONDARY,
            gravity = Gravity.CENTER,
        )
        body.setLineSpacing(host.dp(Tokens.SPACE_2).toFloat(), 1f)
        column.addView(
            body,
            host.linearParams(topDp = Tokens.SPACE_4),
        )

        val windowHeight = host.resources.displayMetrics.heightPixels
        val listHeight = (windowHeight * 0.45f).toInt()
        if (kind == StreakPickerUiState.KIND_USERS) {
            val list = ListView(host)
            list.adapter = targetAdapter
            list.isVerticalFadingEdgeEnabled = false
            list.dividerHeight = host.dp(Tokens.SPACE_2)
            list.overScrollMode = AbsListView.OVER_SCROLL_IF_CONTENT_SCROLLS
            val params = host.linearParams(topDp = Tokens.SPACE_4)
            params.height = listHeight
            list.layoutParams = params
            column.addView(list)
        } else {
            val grid = GridView(host)
            grid.numColumns = GRID_COLUMNS
            grid.verticalSpacing = host.dp(Tokens.SPACE_2)
            grid.horizontalSpacing = host.dp(Tokens.SPACE_2)
            grid.adapter = stickerAdapter
            grid.isVerticalFadingEdgeEnabled = false
            grid.overScrollMode = AbsListView.OVER_SCROLL_IF_CONTENT_SCROLLS
            val params = host.linearParams(topDp = Tokens.SPACE_4)
            params.height = listHeight
            grid.layoutParams = params
            column.addView(grid)
        }

        val actions = host.horizontalLayout()
        actions.setPaddingDp(0, Tokens.SPACE_4, 0, 0)
        val cancel = ActionView(
            host,
            "Cancel",
            Color.TRANSPARENT,
            Tokens.TEXT_DANGER,
            { dialog?.dismiss() },
            true,
        ).apply { useDangerOutline() }
        actions.addView(cancel, host.linearParams(width = 0, weight = 1f))
        // Both pickers confirm with Save. The sticker grid used to dismiss on tap, which made a
        // mistap final; now a tap only moves the brighter border, Save commits and closes.
        run {
            val save = ActionView(
                host,
                "Save",
                Tokens.BG_WHITE,
                Tokens.TEXT_ON_LIGHT,
                {
                    if (kind == StreakPickerUiState.KIND_USERS) {
                        controller.onSaveUsers()
                    } else {
                        controller.onSaveSticker()
                    }
                    dialog?.dismiss()
                },
                true,
            ).apply { usePrimaryFill() }
            actions.addView(
                save,
                host.linearParams(width = 0, weight = 1f, leftDp = Tokens.SPACE_2),
            )
        }
        column.addView(actions)
        return column
    }

    private companion object {
        const val GRID_COLUMNS = 3
    }
}

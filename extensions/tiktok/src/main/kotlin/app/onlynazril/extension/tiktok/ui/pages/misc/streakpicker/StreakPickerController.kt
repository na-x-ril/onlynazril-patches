package app.onlynazril.extension.tiktok.ui.pages.misc.streakpicker

import android.content.Context
import android.os.Handler
import android.os.Looper

import app.onlynazril.extension.tiktok.internal.Debug
import app.onlynazril.extension.tiktok.streakrenew.StreakPickerData
import app.onlynazril.extension.tiktok.ui.pages.misc.StreakStickerEntry
import app.onlynazril.extension.tiktok.ui.pages.misc.StreakTargetEntry
import app.onlynazril.extension.tiktok.ui.pages.support.StateController
import app.onlynazril.extension.tiktok.ui.pages.support.StateSink

import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.Future
import java.util.concurrent.atomic.AtomicInteger

private val STREAK_PICKER_WORKER: ExecutorService =
    Executors.newSingleThreadExecutor { runnable ->
        val thread = Thread(runnable, "tiktokhandle-streak-picker")
        thread.isDaemon = true
        thread
    }

/**
 * Owns one streak picker dialog: the host fetch on a background worker, the immutable snapshot,
 * and the checked set. The dialog view only binds snapshots and forwards taps back here.
 *
 * Every open bumps the generation, so a late result from a previous open is dropped. `close()`
 * cancels pending work the same way, per the Misc page's lifecycle rules.
 */
internal class StreakPickerController(
    context: Context,
    private val listener: Listener,
) : StateController<StreakPickerUiState>(context) {

    fun interface Listener {
        /** Called once, on save: the picked conversation ids, or the one sticker id + label. */
        fun onSaved(checkedIds: List<String>, stickerId: String?, stickerLabel: String?)
    }

    private val handler = Handler(Looper.getMainLooper())
    private val generation = AtomicInteger(0)
    private var loadTask: Future<*>? = null
    private var state: StreakPickerUiState = StreakPickerUiState.loadingUsers(emptySet())

    /** Opens the conversation picker with the currently saved targets checked. */
    fun openUsers(currentlyChecked: Set<String>) {
        val token = generation.incrementAndGet()
        render(StreakPickerUiState.loadingUsers(currentlyChecked))
        val task = STREAK_PICKER_WORKER.submit(Runnable {
            var targets: List<StreakTargetEntry>? = null
            var failed = false
            try {
                targets = StreakPickerData.streakTargets().map { target ->
                    StreakTargetEntry(
                        target.conversationId,
                        target.displayName,
                        target.streakDays,
                        target.avatarUrl,
                        target.isGroup,
                    )
                }
            } catch (failure: Throwable) {
                failed = true
                Debug.warn("streak picker: loading targets failed", failure)
            }
            val readyTargets = targets
            val readyFailed = failed
            handler.post {
                if (closing || !generation.matches(token)) return@post
                loadTask = null
                val checked = state.checkedIds
                render(
                    when {
                        readyFailed -> StreakPickerUiState.errorUsers(checked)
                        readyTargets.isNullOrEmpty() -> StreakPickerUiState.emptyUsers(checked)
                        else -> StreakPickerUiState.users(readyTargets, checked)
                    },
                )
            }
        })
        loadTask = task
    }

    /** Opens the favorite-sticker picker, highlighting the currently picked sticker. */
    fun openStickers(currentStickerId: String? = null) {
        val token = generation.incrementAndGet()
        render(StreakPickerUiState.loadingStickers())
        val task = STREAK_PICKER_WORKER.submit(Runnable {
            var stickers: List<StreakStickerEntry>? = null
            var failed = false
            try {
                stickers = StreakPickerData.favoriteStickers().map { sticker ->
                    StreakStickerEntry(sticker.stickerId, sticker.label, sticker.imageUrl)
                }
            } catch (failure: Throwable) {
                failed = true
                Debug.warn("streak picker: loading stickers failed", failure)
            }
            val readyStickers = stickers
            val readyFailed = failed
            handler.post {
                if (closing || !generation.matches(token)) return@post
                loadTask = null
                render(
                    when {
                        readyFailed -> StreakPickerUiState.errorStickers()
                        readyStickers.isNullOrEmpty() -> StreakPickerUiState.emptyStickers()
                        else -> StreakPickerUiState.stickers(readyStickers, currentStickerId)
                    },
                )
            }
        })
        loadTask = task
    }

    /** Toggles one conversation in the checked set and republishes a copied snapshot. */
    fun onTargetToggled(conversationId: String) {
        if (closing) return
        val current = state
        val nextChecked = HashSet(current.checkedIds)
        if (nextChecked.contains(conversationId)) {
            nextChecked.remove(conversationId)
        } else {
            nextChecked.add(conversationId)
        }
        state = current.copy(checkedIds = nextChecked.toSet())
        publish(state)
    }

    /** Saves the checked conversations to the host listener, exactly once per tap. */
    fun onSaveUsers() {
        if (closing) return
        listener.onSaved(state.checkedIds.toList(), null, null)
    }

    /** Moves the sticker selection without saving; the dialog stays open. */
    fun onStickerSelected(stickerId: String) {
        if (closing) return
        state = state.copy(selectedStickerId = stickerId)
        publish(state)
    }

    /** Saves the currently selected sticker to the host listener. */
    fun onSaveSticker() {
        if (closing) return
        val stickerId = state.selectedStickerId ?: return
        val label = state.stickers.firstOrNull { it.stickerId == stickerId }?.label
            ?: stickerId
        listener.onSaved(emptyList(), stickerId, label)
    }

    override fun close() {
        super.close()
        generation.incrementAndGet()
        val task = loadTask
        loadTask = null
        if (task != null) task.cancel(false)
        handler.removeCallbacksAndMessages(null)
    }

    override fun readState(): StreakPickerUiState = state

    private fun render(next: StreakPickerUiState) {
        if (closing) return
        state = next
        publish(next)
    }

    private fun AtomicInteger.matches(token: Int): Boolean = get() == token

    /** The dialog view attaches through here so the controller never touches views directly. */
    fun attachDialog(sink: StateSink<StreakPickerUiState>) {
        attach(sink)
        sink.render(state)
    }
}

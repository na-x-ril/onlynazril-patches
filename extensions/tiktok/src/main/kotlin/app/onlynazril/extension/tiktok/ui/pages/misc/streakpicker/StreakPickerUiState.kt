package app.onlynazril.extension.tiktok.ui.pages.misc.streakpicker

import app.onlynazril.extension.tiktok.ui.pages.misc.STREAK_PICKER_CONTENT
import app.onlynazril.extension.tiktok.ui.pages.misc.STREAK_PICKER_EMPTY
import app.onlynazril.extension.tiktok.ui.pages.misc.STREAK_PICKER_ERROR
import app.onlynazril.extension.tiktok.ui.pages.misc.STREAK_PICKER_LOADING
import app.onlynazril.extension.tiktok.ui.pages.misc.StreakStickerEntry
import app.onlynazril.extension.tiktok.ui.pages.misc.StreakTargetEntry
import app.onlynazril.extension.tiktok.ui.pages.misc.stickerEmptyText
import app.onlynazril.extension.tiktok.ui.pages.misc.stickerErrorText
import app.onlynazril.extension.tiktok.ui.pages.misc.stickerLoadingText
import app.onlynazril.extension.tiktok.ui.pages.misc.streakEmptyText
import app.onlynazril.extension.tiktok.ui.pages.misc.streakErrorText
import app.onlynazril.extension.tiktok.ui.pages.misc.streakLoadingText

/**
 * Immutable snapshot for one streak picker dialog.
 *
 * `kind` says which picker this is (`users` or `stickers`); `phase` is one of the
 * `STREAK_PICKER_*` constants from the misc model. `checkedIds` is copied on every toggle, so a
 * published snapshot never changes underneath the dialog or a worker.
 */
internal data class StreakPickerUiState(
    val kind: Int,
    val phase: Int,
    val targets: List<StreakTargetEntry>,
    val stickers: List<StreakStickerEntry>,
    val checkedIds: Set<String>,
    val selectedStickerId: String?,
    val message: String,
) {
    companion object {
        const val KIND_USERS = 0
        const val KIND_STICKERS = 1

        fun loadingUsers(checked: Set<String>): StreakPickerUiState = StreakPickerUiState(
            KIND_USERS,
            STREAK_PICKER_LOADING,
            emptyList(),
            emptyList(),
            HashSet(checked),
            null,
            streakLoadingText(),
        )

        fun users(targets: List<StreakTargetEntry>, checked: Set<String>): StreakPickerUiState =
            StreakPickerUiState(
                KIND_USERS,
                STREAK_PICKER_CONTENT,
                ArrayList(targets),
                emptyList(),
                HashSet(checked),
                null,
                "",
            )

        fun emptyUsers(checked: Set<String>): StreakPickerUiState = StreakPickerUiState(
            KIND_USERS,
            STREAK_PICKER_EMPTY,
            emptyList(),
            emptyList(),
            HashSet(checked),
            null,
            streakEmptyText(),
        )

        fun errorUsers(checked: Set<String>): StreakPickerUiState = StreakPickerUiState(
            KIND_USERS,
            STREAK_PICKER_ERROR,
            emptyList(),
            emptyList(),
            HashSet(checked),
            null,
            streakErrorText(),
        )

        fun loadingStickers(): StreakPickerUiState = StreakPickerUiState(
            KIND_STICKERS,
            STREAK_PICKER_LOADING,
            emptyList(),
            emptyList(),
            emptySet(),
            null,
            stickerLoadingText(),
        )

        fun stickers(
            entries: List<StreakStickerEntry>,
            selectedStickerId: String?,
        ): StreakPickerUiState =
            StreakPickerUiState(
                KIND_STICKERS,
                STREAK_PICKER_CONTENT,
                emptyList(),
                ArrayList(entries),
                emptySet(),
                selectedStickerId,
                "",
            )

        fun emptyStickers(): StreakPickerUiState = StreakPickerUiState(
            KIND_STICKERS,
            STREAK_PICKER_EMPTY,
            emptyList(),
            emptyList(),
            emptySet(),
            null,
            stickerEmptyText(),
        )

        fun errorStickers(): StreakPickerUiState = StreakPickerUiState(
            KIND_STICKERS,
            STREAK_PICKER_ERROR,
            emptyList(),
            emptyList(),
            emptySet(),
            null,
            stickerErrorText(),
        )
    }
}

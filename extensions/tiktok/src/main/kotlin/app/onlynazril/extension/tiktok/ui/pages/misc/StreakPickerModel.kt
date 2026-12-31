package app.onlynazril.extension.tiktok.ui.pages.misc

/**
 * Pure picker models for the streak target and sticker dialogs.
 *
 * No Android views here. The controller turns host rows into these entries, keeps them in the
 * immutable picker state, and the adapters only bind.
 */

/** One streak conversation the user can target. */
internal data class StreakTargetEntry(
    val conversationId: String,
    val displayName: String,
    val streakDays: Int,
    val avatarUrl: String?,
)

/** One favorite sticker the user can pick. */
internal data class StreakStickerEntry(
    val stickerId: String,
    val label: String,
    val imageUrl: String?,
)

internal const val STREAK_PICKER_LOADING = 0
internal const val STREAK_PICKER_CONTENT = 1
internal const val STREAK_PICKER_EMPTY = 2
internal const val STREAK_PICKER_ERROR = 3

/** At most one host fetch in flight per picker; documented bound, not a cache. */
internal const val STREAK_PICKER_MAX_IN_FLIGHT = 1

internal fun streakTargetDetail(entry: StreakTargetEntry): String {
    return if (entry.streakDays > 0) {
        "${entry.streakDays} day streak"
    } else {
        "Streak chat"
    }
}

internal fun streakLoadingText(): String = "Loading your streak chats…"

internal fun streakEmptyText(): String =
    "No streak chats found. Open TikTok chats once so the list loads, then try again."

internal fun streakErrorText(): String =
    "Could not load streak chats. Close and tap again to retry."

internal fun stickerLoadingText(): String = "Loading your favorite stickers…"

internal fun stickerEmptyText(): String =
    "No favorite stickers found. Favorite a sticker in TikTok first, then try again."

internal fun stickerErrorText(): String =
    "Could not load favorite stickers. Close and tap again to retry."

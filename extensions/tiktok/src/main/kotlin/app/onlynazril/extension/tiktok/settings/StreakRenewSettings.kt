package app.onlynazril.extension.tiktok.settings

import android.content.Context

import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId

/**
 * The daily streak auto-send: a switch, the picked `HH:MM:SS` clock time, the message text, the
 * target conversations, and the last day it fired.
 *
 * The time is stored as seconds inside the day, not as an epoch instant, so it keeps meaning the
 * same wall-clock time when the zone or the clock changes underneath it. Off by default.
 */
object StreakRenewSettings {
    const val KEY_ENABLED = "streak_renew_enabled"
    const val KEY_SECONDS_OF_DAY = "streak_renew_seconds_of_day"
    const val KEY_MESSAGE_TEXT = "streak_renew_message_text"
    const val KEY_CONVERSATIONS = "streak_renew_conversations"
    const val KEY_LAST_FIRED_DAY = "streak_renew_last_fired_day"
    const val KEY_USE_STICKER = "streak_renew_use_sticker"
    const val KEY_STICKER_ID = "streak_renew_sticker_id"
    const val KEY_STICKER_LABEL = "streak_renew_sticker_label"
    const val KEY_RETRY_ATTEMPTS = "streak_renew_retry_attempts"
    const val KEY_CATCHUP_BLOCKED_DAY = "streak_renew_catchup_blocked_day"
    const val KEY_ENABLE_PENDING = "streak_renew_enable_pending"

    /** 20:00:00, late enough that the day's real streak message has usually landed already. */
    const val DEFAULT_SECONDS_OF_DAY = 20 * 60 * 60

    /** Total alarm tries per day, including the first try. */
    const val DEFAULT_RETRY_ATTEMPTS = 6
    const val MIN_RETRY_ATTEMPTS = 1
    const val MAX_RETRY_ATTEMPTS = 10

    const val SECONDS_PER_DAY = 24 * 60 * 60

    /** Sticker mode: send the account's first favorite sticker instead of free text. */
    const val MODE_TEXT = 0
    const val MODE_STICKER = 1
    const val MODE_BOTH = 2

    @JvmStatic
    fun isEnabled(ctx: Context?): Boolean = SettingsStore.boolean(ctx, KEY_ENABLED, false)

    @JvmStatic
    fun isEnabled(): Boolean = isEnabled(HandleSettings.appContext())

    @JvmStatic
    fun setEnabled(ctx: Context?, value: Boolean) {
        SettingsStore.putBoolean(ctx, KEY_ENABLED, value)
    }

    /** The picked send time as seconds after local midnight, clamped to the day. */
    @JvmStatic
    fun secondsOfDay(ctx: Context?): Int {
        val stored = SettingsStore.int(ctx, KEY_SECONDS_OF_DAY, DEFAULT_SECONDS_OF_DAY)
        return clampSeconds(stored)
    }

    @JvmStatic
    fun secondsOfDay(): Int = secondsOfDay(HandleSettings.appContext())

    @JvmStatic
    fun setSecondsOfDay(ctx: Context?, value: Int) {
        SettingsStore.putInt(ctx, KEY_SECONDS_OF_DAY, clampSeconds(value))
    }

    /** Free message text sent each day, empty by default. Capped so a paste cannot bloat prefs. */
    @JvmStatic
    fun messageText(ctx: Context?): String {
        val stored = SettingsStore.string(ctx, KEY_MESSAGE_TEXT, "") ?: ""
        return stored.take(MAX_MESSAGE_TEXT_LENGTH)
    }

    @JvmStatic
    fun setMessageText(ctx: Context?, value: String?) {
        val text = (value ?: "").take(MAX_MESSAGE_TEXT_LENGTH)
        SettingsStore.putString(ctx, KEY_MESSAGE_TEXT, text)
    }

    /** Conversation ids the daily message goes to, newline separated. Empty means none. */
    @JvmStatic
    fun conversations(ctx: Context?): List<String> {
        val stored = SettingsStore.string(ctx, KEY_CONVERSATIONS, "") ?: ""
        if (stored.isBlank()) return emptyList()
        return stored.split("\n").map { it.trim() }.filter { it.isNotEmpty() }
    }

    @JvmStatic
    fun setConversations(ctx: Context?, ids: List<String>) {
        SettingsStore.putString(ctx, KEY_CONVERSATIONS, ids.joinToString("\n"))
    }

    /** 0 = text only, 1 = favorite sticker only, 2 = both. */
    @JvmStatic
    fun sendMode(ctx: Context?): Int {
        val stored = SettingsStore.int(ctx, KEY_USE_STICKER, MODE_TEXT)
        return stored.coerceIn(MODE_TEXT, MODE_BOTH)
    }

    @JvmStatic
    fun setSendMode(ctx: Context?, value: Int) {
        SettingsStore.putInt(ctx, KEY_USE_STICKER, value.coerceIn(MODE_TEXT, MODE_BOTH))
    }

    /** The picked favorite sticker id, empty when none was picked. */
    @JvmStatic
    fun stickerId(ctx: Context?): String =
        SettingsStore.string(ctx, KEY_STICKER_ID, "") ?: ""

    @JvmStatic
    fun setSticker(ctx: Context?, stickerId: String, label: String) {
        SettingsStore.putString(ctx, KEY_STICKER_ID, stickerId)
        SettingsStore.putString(ctx, KEY_STICKER_LABEL, label)
    }

    /** Human label of the picked sticker, for the Tweaks summary. */
    @JvmStatic
    fun stickerLabel(ctx: Context?): String {
        val label = SettingsStore.string(ctx, KEY_STICKER_LABEL, "") ?: ""
        if (label.isNotBlank()) return label
        return stickerId(ctx)
    }

    /** Total alarm tries per day, including the first try. */
    @JvmStatic
    fun retryAttempts(ctx: Context?): Int {
        val stored = SettingsStore.int(ctx, KEY_RETRY_ATTEMPTS, DEFAULT_RETRY_ATTEMPTS)
        return stored.coerceIn(MIN_RETRY_ATTEMPTS, MAX_RETRY_ATTEMPTS)
    }

    @JvmStatic
    fun setRetryAttempts(ctx: Context?, value: Int) {
        SettingsStore.putInt(
            ctx,
            KEY_RETRY_ATTEMPTS,
            value.coerceIn(MIN_RETRY_ATTEMPTS, MAX_RETRY_ATTEMPTS),
        )
    }

    /** True while a toggle-on request waits for the battery-optimization grant. */
    @JvmStatic
    fun isEnablePending(ctx: Context?): Boolean =
        SettingsStore.boolean(ctx, KEY_ENABLE_PENDING, false)

    @JvmStatic
    fun setEnablePending(ctx: Context?, value: Boolean) {
        SettingsStore.putBoolean(ctx, KEY_ENABLE_PENDING, value)
    }

    /** Epoch day whose resume catch-up is suppressed after a settings change, or -1. */
    @JvmStatic
    fun catchUpBlockedDay(ctx: Context?): Long =
        SettingsStore.long(ctx, KEY_CATCHUP_BLOCKED_DAY, NO_FIRED_DAY)

    @JvmStatic
    fun setCatchUpBlockedDay(ctx: Context?, epochDay: Long) {
        SettingsStore.putLong(ctx, KEY_CATCHUP_BLOCKED_DAY, epochDay)
    }

    /** Epoch day of the last fired send, or -1 when it has never fired. */
    @JvmStatic
    fun lastFiredDay(ctx: Context?): Long =
        SettingsStore.long(ctx, KEY_LAST_FIRED_DAY, NO_FIRED_DAY)

    @JvmStatic
    fun setLastFiredDay(ctx: Context?, epochDay: Long) {
        SettingsStore.putLong(ctx, KEY_LAST_FIRED_DAY, epochDay)
    }

    private const val NO_FIRED_DAY = -1L
    private const val MAX_MESSAGE_TEXT_LENGTH = 500

    private fun clampSeconds(value: Int): Int = value.coerceIn(0, SECONDS_PER_DAY - 1)

    /**
     * The next instant at which the send is due.
     *
     * Today's picked time wins while it is still ahead; once it has passed, the send moves to the
     * same time tomorrow instead of firing outside its day.
     */
    @JvmStatic
    fun nextTriggerMillis(nowMillis: Long, secondsOfDay: Int, zone: ZoneId): Long {
        val picked = clampSeconds(secondsOfDay)
        val nowZoned = Instant.ofEpochMilli(nowMillis).atZone(zone)
        val todayAtPicked = nowZoned.toLocalDate()
            .atTime(LocalTime.of(picked / 3600, (picked % 3600) / 60, picked % 60))
        val candidate = if (todayAtPicked.isAfter(nowZoned.toLocalDateTime())) {
            todayAtPicked
        } else {
            todayAtPicked.plusDays(1)
        }
        return candidate.atZone(zone).toInstant().toEpochMilli()
    }

    /** True once today's picked time has been reached. */
    @JvmStatic
    fun isDueToday(nowMillis: Long, secondsOfDay: Int, zone: ZoneId): Boolean {
        val picked = clampSeconds(secondsOfDay)
        val now = Instant.ofEpochMilli(nowMillis).atZone(zone)
        val todayAtPicked = now.toLocalDate()
            .atTime(LocalTime.of(picked / 3600, (picked % 3600) / 60, picked % 60))
        return !todayAtPicked.isAfter(now.toLocalDateTime())
    }

    /** The local epoch day containing [nowMillis], the unit the fired mark is stored in. */
    @JvmStatic
    fun epochDay(nowMillis: Long, zone: ZoneId): Long =
        Instant.ofEpochMilli(nowMillis).atZone(zone).toLocalDate().toEpochDay()

    /** Formats seconds-inside-day as `HH:MM:SS`. */
    @JvmStatic
    fun formatTime(secondsOfDay: Int): String {
        val clamped = clampSeconds(secondsOfDay)
        val hour = clamped / 3600
        val minute = (clamped % 3600) / 60
        val second = clamped % 60
        return "${pad(hour)}:${pad(minute)}:${pad(second)}"
    }

    private fun pad(value: Int): String = value.toString().padStart(2, '0')
}

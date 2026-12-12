package app.onlynazril.extension.tiktok

import android.icu.text.DisplayContext
import android.icu.text.RelativeDateTimeFormatter
import android.icu.text.RelativeDateTimeFormatter.AbsoluteUnit
import android.icu.text.RelativeDateTimeFormatter.Direction
import android.icu.text.RelativeDateTimeFormatter.RelativeUnit
import android.icu.text.RelativeDateTimeFormatter.Style
import android.icu.util.ULocale

import java.util.Locale
import java.util.regex.Pattern

/**
 * CLDR age text for locales without a hand-tuned formatter.
 */
object IcuAgeText {
    private const val MINUTE = 60_000L
    private const val HOUR = 60L * MINUTE
    private const val DAY = 24L * HOUR
    private val UNIT_SPACE = Pattern.compile("(?<=\\d)[\\s\\u00A0\\u202F]+(?=\\S{1,2}(?:\\s|$))")

    @JvmStatic
    fun relative(
        delta: Long,
        millis: Long,
        locale: Locale,
        compact: Boolean,
        pattern: String?,
        withClock: Boolean,
    ): String {
        val formatter = RelativeDateTimeFormatter.getInstance(
            ULocale.forLocale(locale),
            null,
            Style.NARROW,
            DisplayContext.CAPITALIZATION_NONE,
        )
        if (delta < MINUTE) {
            return removeSpace(formatter.format(Direction.PLAIN, AbsoluteUnit.NOW), compact)
        }
        if (delta < HOUR) {
            return removeSpace(
                formatter.format((delta / MINUTE).toDouble(), Direction.LAST, RelativeUnit.MINUTES),
                compact,
            )
        }
        if (delta < DAY) {
            return removeSpace(
                formatter.format((delta / HOUR).toDouble(), Direction.LAST, RelativeUnit.HOURS),
                compact,
            )
        }
        val days = delta / DAY
        if (days <= 7) {
            return removeSpace(
                formatter.format(days.toDouble(), Direction.LAST, RelativeUnit.DAYS),
                compact,
            )
        }
        if (days < 28) {
            return removeSpace(
                formatter.format((days / 7).toDouble(), Direction.LAST, RelativeUnit.WEEKS),
                compact,
            )
        }
        return StampText.date(millis, locale, pattern, withClock)
    }

    private fun removeSpace(text: String, compact: Boolean): String {
        if (!compact) return text
        return UNIT_SPACE.matcher(text).replaceAll("")
    }
}

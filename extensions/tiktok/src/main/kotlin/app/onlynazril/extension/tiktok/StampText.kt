@file:Suppress("PLATFORM_CLASS_MAPPED_TO_KOTLIN")

package app.onlynazril.extension.tiktok

import android.os.Build
import android.text.format.DateFormat as AndroidDateFormat
import android.text.format.DateUtils
import android.widget.TextView

import java.text.DateFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.HashMap
import java.util.Locale
import java.util.regex.Pattern

/**
 * The text the elements write, and the one place that decides its shape.
 */
object StampText {
    const val SEPARATOR = " \u00b7 "
    const val LEADING_DOT = "\u00b7 "

    const val TARGET_TAG = 0x7f0f9999
    const val BASE_TAG = 0x7f0f9998

    private val UNIT_SPACE =
        Pattern.compile("(?<=\\d)[\\s\\u00A0\\u202F]+(?=\\S{1,2}(?:\\s|$))")

    private const val MINUTE = 60_000L
    private const val HOUR = 60L * MINUTE
    private const val DAY = 24L * HOUR
    private const val SECONDS_LIMIT = 100_000_000_000L

    private val DATE_FORMATS = ThreadLocal<MutableMap<String, SimpleDateFormat>>()
    private val TIME_FORMATS = ThreadLocal<MutableMap<String, DateFormat>>()

    @JvmStatic
    fun handle(unique: String?): String? {
        if (unique == null) return null
        var start = 0
        while (start < unique.length && unique[start] == '@') start++
        if (start == 0) return "@" + unique
        return "@" + substringText(unique, start, unique.length)
    }

    @JvmStatic
    fun headerTime(base: String, region: String?): String {
        if (base.length == 0) return if (region == null) "" else LEADING_DOT + region
        val target = LEADING_DOT + base
        if (region == null || hasRegion(base) || endsWithRegion(base, region)) return target
        return target + SEPARATOR + region
    }

    @JvmStatic
    fun withRegion(time: String, region: String?): String {
        if (region == null) return time
        if (time.length == 0) return region
        if (hasRegion(time) || endsWithRegion(time, region)) return time
        return time + SEPARATOR + region
    }

    private fun endsWithRegion(text: String, region: String?): Boolean {
        if (region == null || region.length == 0) return false
        return endsWithText(text, SEPARATOR + region)
            || endsWithText(text, LEADING_DOT + region)
            || text.equals(region)
    }

    @JvmStatic
    fun timeText(
        timeView: TextView,
        current: String,
        createTime: Long,
        allowOurs: Boolean,
        compact: Boolean,
        pattern: String?,
        withClock: Boolean,
    ): String {
        if (!allowOurs) return baseText(timeView, current)
        val locale = AppLocale.of(timeView.context)
        val expected = relative(createTime, locale, compact, pattern, withClock)
        if (expected.length != 0) return expected
        return baseText(timeView, current)
    }

    @JvmStatic
    fun withoutRegion(text: String): String {
        val start = regionStart(text)
        if (start < 0) return text
        return substringText(text, 0, start)
    }

    @JvmStatic
    fun baseText(view: TextView, current: String): String {
        val rendered = view.getTag(TARGET_TAG)
        val base = view.getTag(BASE_TAG)
        if (rendered is String && current.equals(rendered) && base is String) {
            return base
        }
        return withoutRegion(withoutLeadingSeparator(current))
    }

    @JvmStatic
    fun hasRegion(text: String): Boolean = regionStart(text) >= 0

    @JvmStatic
    fun withoutLeadingSeparator(text: String): String {
        var index = 0
        while (index < text.length) {
            val ch = text[index]
            if (ch != '\u00b7' && !isRegexSpace(ch)) break
            index++
        }
        if (index == 0) return text
        return substringText(text, index, text.length)
    }

    /** Start of a trailing `[space]*·[space]*[A-Z]{2,4}`, or -1. */
    private fun regionStart(text: String): Int {
        var index = text.length
        var upper = 0
        while (index > 0 && upper < 5) {
            val ch = text[index - 1]
            if (ch < 'A' || ch > 'Z') break
            upper++
            index--
        }
        if (upper < 2 || upper > 4) return -1
        var afterDot = index
        while (afterDot > 0 && isRegexSpace(text[afterDot - 1])) afterDot--
        if (afterDot == 0 || text[afterDot - 1] != '\u00b7') return -1
        var start = afterDot - 1
        while (start > 0 && isRegexSpace(text[start - 1])) start--
        return start
    }

    private fun isRegexSpace(ch: Char): Boolean =
        ch == ' ' || ch == '\t' || ch == '\n' || ch == '\u000B'
            || ch == '\u000C' || ch == '\r'

    private fun relative(
        createTime: Long,
        locale: Locale,
        compact: Boolean,
        pattern: String?,
        withClock: Boolean,
    ): String {
        if (createTime <= 0) return ""
        val millis = if (createTime < SECONDS_LIMIT) createTime * 1000L else createTime
        val delta = System.currentTimeMillis() - millis
        if (isIndonesian(locale)) {
            if (delta < MINUTE) return "baru saja"
            if (delta < HOUR) return unit(delta / MINUTE, "mnt", "lalu", compact)
            if (delta < DAY) return unit(delta / HOUR, "j", "lalu", compact)
            val days = delta / DAY
            if (days <= 7) return unit(days, "h", "lalu", compact)
            if (days < 28) return unit(days / 7, "mgg", "lalu", compact)
            return date(millis, locale, pattern, withClock)
        }
        if (isEnglish(locale)) {
            if (delta < MINUTE) return "now"
            if (delta < HOUR) return unit(delta / MINUTE, "m", "ago", compact)
            if (delta < DAY) return unit(delta / HOUR, "h", "ago", compact)
            val days = delta / DAY
            if (days <= 7) return unit(days, "d", "ago", compact)
            if (days < 28) return unit(days / 7, "w", "ago", compact)
            return date(millis, locale, pattern, withClock)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            return IcuAgeText.relative(delta, millis, locale, compact, pattern, withClock)
        }
        if (delta >= 28 * DAY) return date(millis, locale, pattern, withClock)
        return platformAge(delta, compact)
    }

    private fun platformAge(delta: Long, compact: Boolean): String {
        val now = System.currentTimeMillis()
        val then = now - delta
        val resolution = if (delta < MINUTE) DateUtils.SECOND_IN_MILLIS else DateUtils.MINUTE_IN_MILLIS
        val text = DateUtils.getRelativeTimeSpanString(
            then, now, resolution, DateUtils.FORMAT_ABBREV_RELATIVE,
        )
        val age = if (text == null) "" else text.toString()
        return if (compact) withoutUnitSpace(age) else age
    }

    private fun withoutUnitSpace(text: String): String =
        UNIT_SPACE.matcher(text).replaceAll("")

    @JvmStatic
    fun date(millis: Long, locale: Locale, pattern: String?, withClock: Boolean): String {
        val value = Date(millis)
        var day: String
        try {
            day = if (pattern != null) {
                dateFormat(pattern, locale).format(value)
            } else {
                automaticDate(millis, locale, value)
            }
        } catch (_: IllegalArgumentException) {
            day = automaticDate(millis, locale, value)
        }
        if (!withClock) return day
        return day + ", " + timeFormat(locale).format(value)
    }

    private fun automaticDate(millis: Long, locale: Locale, value: Date): String {
        val now = Calendar.getInstance()
        val then = Calendar.getInstance()
        then.setTimeInMillis(millis)
        val skeleton = if (now.get(Calendar.YEAR) == then.get(Calendar.YEAR)) "MMMd" else "yMMMd"
        val pattern = AndroidDateFormat.getBestDateTimePattern(locale, skeleton)
        return dateFormat(pattern, locale).format(value)
    }

    private fun dateFormat(pattern: String, locale: Locale): SimpleDateFormat {
        var cache = DATE_FORMATS.get()
        if (cache == null) {
            cache = HashMap<String, SimpleDateFormat>()
            DATE_FORMATS.set(cache)
        }
        val key = pattern + "\u0000" + locale
        var format = cache.get(key)
        if (format == null) {
            format = SimpleDateFormat(pattern, locale)
            cache.put(key, format)
        }
        return format
    }

    private fun timeFormat(locale: Locale): DateFormat {
        var cache = TIME_FORMATS.get()
        if (cache == null) {
            cache = HashMap<String, DateFormat>()
            TIME_FORMATS.set(cache)
        }
        val key = locale.toString()
        var format = cache.get(key)
        if (format == null) {
            format = DateFormat.getTimeInstance(DateFormat.SHORT, locale)
            cache.put(key, format)
        }
        return format
    }

    private fun unit(value: Long, unit: String, suffix: String, compact: Boolean): String =
        if (compact) value.toString() + unit + " " + suffix
        else value.toString() + " " + unit + " " + suffix

    private fun isEnglish(locale: Locale): Boolean = "en".equals(locale.language)

    private fun isIndonesian(locale: Locale): Boolean {
        val language = locale.language
        return "id".equals(language) || "in".equals(language)
    }

    private fun endsWithText(value: String, suffix: String): Boolean {
        if (suffix.length > value.length) return false
        val start = value.length - suffix.length
        var index = 0
        while (index < suffix.length) {
            if (value[start + index] != suffix[index]) return false
            index++
        }
        return true
    }

    private fun substringText(value: String, start: Int, end: Int): String {
        if (start == 0 && end == value.length) return value
        if (start == end) return ""
        val out = StringBuilder(end - start)
        var index = start
        while (index < end) {
            out.append(value[index])
            index++
        }
        val text: String? = out.toString()
        return text ?: ""
    }
}

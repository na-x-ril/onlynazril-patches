package app.onlynazril.extension.tiktok.settings

import app.onlynazril.extension.tiktok.StampText

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * How a post or comment older than a week is dated.
 */
object PostDateFormat {
    private const val MAX_PATTERN_LENGTH = 40

    class Format internal constructor(
        @JvmField val label: String,
        @JvmField val pattern: String?,
        @JvmField val stored: Int,
        private val index: Int,
    ) {
        fun ordinal(): Int = index
    }

    @JvmField
    val AUTO = Format("Auto", null, 0, 0)

    @JvmField
    val YYYY_MM_DD = Format("yyyy-MM-dd", "yyyy-MM-dd", 5, 1)

    @JvmField
    val DD_MM_YYYY = Format("dd/MM/yyyy", "dd/MM/yyyy", 6, 2)

    @JvmField
    val CUSTOM = Format("Custom", null, 7, 3)

    private val VALUES = arrayOf(AUTO, YYYY_MM_DD, DD_MM_YYYY, CUSTOM)

    @JvmStatic
    fun fromStored(value: Int): Format {
        var index = 0
        while (index < VALUES.size) {
            if (VALUES[index].stored == value) return VALUES[index]
            index++
        }
        return AUTO
    }

    @JvmStatic
    fun at(index: Int): Format {
        return if (index >= 0 && index < VALUES.size) VALUES[index] else AUTO
    }

    @JvmStatic
    @Suppress("UNCHECKED_CAST")
    fun labels(): Array<String> {
        val labels = arrayOfNulls<String>(VALUES.size)
        var index = 0
        while (index < VALUES.size) {
            labels[index] = VALUES[index].label
            index++
        }
        return labels as Array<String>
    }

    @JvmStatic
    fun patternFor(format: Format?, custom: String?): String? {
        if (format === CUSTOM) return custom
        return format?.pattern
    }

    @JvmStatic
    fun isValidPattern(pattern: String?, locale: Locale): Boolean {
        if (pattern == null) return false
        val trimmed = trimAscii(pattern)
        if (trimmed.length == 0 || trimmed.length > MAX_PATTERN_LENGTH) return false
        if (!hasDateField(trimmed)) return false
        try {
            val sample = SimpleDateFormat(trimmed, locale).format(Date())
            val clean = trimAscii(sample)
            return clean.length > 0
        } catch (_: IllegalArgumentException) {
            return false
        }
    }

    private fun hasDateField(pattern: String): Boolean {
        var quoted = false
        var index = 0
        while (index < pattern.length) {
            val c = pattern[index]
            if (c == '\'') {
                quoted = !quoted
                index++
                continue
            }
            if (!quoted && isDateField(c)) return true
            index++
        }
        return false
    }

    private fun isDateField(c: Char): Boolean =
        c == 'y' || c == 'M' || c == 'd' || c == 'H' || c == 'h'
            || c == 'm' || c == 's' || c == 'S'

    @JvmStatic
    @Suppress("UNCHECKED_CAST")
    fun examples(
        locale: Locale,
        millis: Long,
        withClock: Boolean,
        custom: String?,
    ): Array<String> {
        val examples = arrayOfNulls<String>(VALUES.size)
        var index = 0
        while (index < VALUES.size) {
            val value = VALUES[index]
            val pattern = patternFor(value, custom)
            if (value === CUSTOM && pattern == null) {
                examples[index] = ""
            } else {
                examples[index] = StampText.date(millis, locale, pattern, withClock)
            }
            index++
        }
        return examples as Array<String>
    }

    private fun trimAscii(value: String): String {
        var start = 0
        var end = value.length
        while (start < end && value[start] <= ' ') start++
        while (end > start && value[end - 1] <= ' ') end--
        return substringText(value, start, end)
    }

    private fun substringText(value: String, start: Int, end: Int): String {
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

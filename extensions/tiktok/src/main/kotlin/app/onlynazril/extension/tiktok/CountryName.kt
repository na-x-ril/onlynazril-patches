package app.onlynazril.extension.tiktok

import android.content.Context

import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/** Turns a country code into its name in the app's language, with the code as fallback. */
object CountryName {
    private val CACHE: MutableMap<String, String> = ConcurrentHashMap()

    @JvmStatic
    fun of(context: Context?, code: String?): String? {
        if (code == null || code.length == 0) return code
        val region = upperAscii(trimAscii(code))
        val locale = AppLocale.of(context)
        val key = locale.toLanguageTag() + "|" + region
        val cached = CACHE.get(key)
        if (cached != null) return cached

        var rawName: String? = null
        try {
            rawName = Locale.Builder().setRegion(region).build().getDisplayCountry(locale)
        } catch (_: RuntimeException) {
            rawName = region
        }
        var name: String = rawName ?: region
        if (name.length == 0) name = region
        CACHE.put(key, name)
        return name
    }

    private fun upperAscii(value: String): String {
        var changed = false
        var index = 0
        while (index < value.length) {
            val ch = value[index]
            if (ch >= 'a' && ch <= 'z') {
                changed = true
                break
            }
            index++
        }
        if (!changed) return value
        val out = StringBuilder(value.length)
        index = 0
        while (index < value.length) {
            val ch = value[index]
            out.append(if (ch >= 'a' && ch <= 'z') (ch.code - 32).toChar() else ch)
            index++
        }
        val text: String? = out.toString()
        return text ?: value
    }

    private fun trimAscii(value: String): String {
        var start = 0
        var end = value.length
        while (start < end && value[start] <= ' ') start++
        while (end > start && value[end - 1] <= ' ') end--
        if (start == 0 && end == value.length) return value
        return substringText(value, start, end)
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

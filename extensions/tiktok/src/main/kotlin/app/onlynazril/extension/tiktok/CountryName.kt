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
        val region = (code.trim { it <= ' ' }).uppercase()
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



}

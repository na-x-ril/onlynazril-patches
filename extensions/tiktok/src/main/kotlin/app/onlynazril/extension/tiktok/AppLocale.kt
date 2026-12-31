package app.onlynazril.extension.tiktok

import android.content.Context
import android.content.res.Configuration
import android.os.Build

import java.util.Locale

/** The locale the app is currently using, including TikTok's in-app language. */
object AppLocale {
    @JvmStatic
    @Suppress("DEPRECATION")
    fun of(context: Context?): Locale {
        if (context == null) return Locale.getDefault()
        val configuration: Configuration = context.resources.configuration
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            if (!configuration.locales.isEmpty) return configuration.locales.get(0)
        }
        val locale = configuration.locale
        return locale ?: Locale.getDefault()
    }
}

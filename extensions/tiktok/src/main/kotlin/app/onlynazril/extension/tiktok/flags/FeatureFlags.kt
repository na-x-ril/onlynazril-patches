@file:JvmName("FeatureFlags")
@file:Suppress("PLATFORM_CLASS_MAPPED_TO_KOTLIN")

package app.onlynazril.extension.tiktok.flags

import java.lang.Double as JavaDouble
import java.lang.Float as JavaFloat
import java.lang.Integer as JavaInteger
import java.lang.Long as JavaLong
import java.lang.String as JavaString
import java.util.concurrent.ConcurrentHashMap

import app.onlynazril.extension.tiktok.internal.AppContext
import app.onlynazril.extension.tiktok.internal.Debug
import app.onlynazril.extension.tiktok.settings.FeedSearchSettings
import app.onlynazril.extension.tiktok.settings.overrideFor as flagOverride
import app.onlynazril.extension.tiktok.settings.recordSeen

private const val SEAMLESS_SEARCH_KEY = "search_detail_seamless_transition_v1"
private const val DETAIL_TRANSITION_KEY = "detail_saf_transition_anim"
private const val AVATAR_LEFT_KEY = "profile_left_align_avatar_at_right_opt"

/**
 * AB feature-flag overrides, set in Tweaks and read by every getter of TikTok's AB class.
 *
 * TikTok reads its flags through one class with a getter per type. Each getter is hooked at its
 * `return`, so the value the app computed arrives here, the override (if any) replaces it,
 * and the key is recorded for the picker. Without an override the app's own value is returned
 * unchanged, which is the default state: no override is set until one is added in Tweaks.
 *
 * Every read is also recorded, so the picker can list the flags TikTok actually asks for. The
 * recording is a map update; the disk write is throttled inside
 * [app.onlynazril.extension.tiktok.settings.FeatureFlagSettings.recordSeen].
 *
 * These methods are hooked on getters that TikTok calls while it draws, so none of them is
 * synchronized any more. The two pieces of shared state are a [ConcurrentHashMap] and
 * the settings class, and the latter synchronises itself: a monitor on this class only made every
 * attribute read on every thread wait behind the slowest one. The value is also only stringified
 * when there is an override to compare it against, and a flag that is not overridden leaves the
 * map alone after its first read.
 */
private val LOGGED = ConcurrentHashMap<String, String>()

/** The last value each key answered, so an unchanged repeat skips the settings write. */
private val LAST_VALUE = ConcurrentHashMap<String, String>()

fun overrideBoolean(key: String?, appValue: Boolean): Boolean {
    val override = record("b", key, appValue)
    val parsed = parseBoolean(override)
    return parsed ?: appValue
}

fun overrideInt(key: String?, appValue: Int): Int {
    val override = record("i", key, appValue) ?: return appValue
    return try {
        JavaInteger.parseInt(trimAscii(override))
    } catch (_: NumberFormatException) {
        appValue
    }
}

fun overrideLong(key: String?, appValue: Long): Long {
    val override = record("j", key, appValue) ?: return appValue
    return try {
        JavaLong.parseLong(trimAscii(override))
    } catch (_: NumberFormatException) {
        appValue
    }
}

fun overrideFloat(key: String?, appValue: Float): Float {
    val override = record("f", key, appValue) ?: return appValue
    return try {
        JavaFloat.parseFloat(trimAscii(override))
    } catch (_: NumberFormatException) {
        appValue
    }
}

fun overrideDouble(key: String?, appValue: Double): Double {
    val override = record("d", key, appValue) ?: return appValue
    return try {
        JavaDouble.parseDouble(trimAscii(override))
    } catch (_: NumberFormatException) {
        appValue
    }
}

fun overrideString(key: String?, appValue: String?): String? {
    val override = record("s", key, appValue)
    return override ?: appValue
}

/**
 * One of the raw getters, which return the parsed value as an `Object`. The runtime class
 * says which typed override applies, so the answer keeps the type the caller expects. A value
 * that is not a supported scalar is listed but never replaced.
 */
fun overrideObject(key: String?, appValue: Any?): Any? {
    val type = objectType(appValue)
    if (type == null) {
        record("o", key, appValue)
        return appValue
    }
    val override = record(type, key, appValue) ?: return appValue
    return try {
        when (type) {
            "b" -> parseBoolean(override) ?: appValue
            "i" -> JavaInteger.parseInt(trimAscii(override))
            "j" -> JavaLong.parseLong(trimAscii(override))
            "f" -> JavaFloat.parseFloat(trimAscii(override))
            "d" -> JavaDouble.parseDouble(trimAscii(override))
            else -> override
        }
    } catch (_: NumberFormatException) {
        appValue
    }
}

/** The stored type of a boxed value, or null for anything that is not a scalar. */
private fun objectType(value: Any?): String? = when (value) {
    is Boolean -> "b"
    is Int -> "i"
    is Long -> "j"
    is Float -> "f"
    is Double -> "d"
    is String -> "s"
    else -> null
}

/** Records the read and returns the override text, or null when the app's value stands. */
private fun record(type: String, key: String?, value: Any?): String? {
    if (key == null || key.length == 0) return null
    val ctx = AppContext.get()
    if (ctx != null) {
        // The picker wants the last value the app asked for, so a changed value is still
        // written. What this skips is the repeat: a getter read every frame with the same answer
        // used to build a string and take the settings monitor on every read.
        val text = JavaString.valueOf(value)
        val previous = LAST_VALUE.put(key, text)
        if (!text.equals(previous)) {
            recordSeen(ctx, type, key, text)
        }
    }
    val forced = when {
        SEAMLESS_SEARCH_KEY.equals(key) && FeedSearchSettings.isSearchAnimationEnabled() -> "1"
        DETAIL_TRANSITION_KEY.equals(key) && FeedSearchSettings.isSearchAnimationEnabled() -> "1"
        AVATAR_LEFT_KEY.equals(key) && FeedSearchSettings.isProfileAvatarLeftEnabled() -> "false"
        else -> null
    }
    val override = forced ?: flagOverride(key) ?: return null
    val stamp = "$value -> $override"
    val previousStamp = LOGGED.put(key, stamp)
    if (!stamp.equals(previousStamp)) {
        Debug.print("flags: $type $key = $stamp")
    }
    return override
}

private fun parseBoolean(value: String?): Boolean? {
    if (value == null) return null
    val text = lowerAscii(trimAscii(value))
    if (text.equals("true") || text.equals("1") || text.equals("on") || text.equals("yes")) {
        return true
    }
    if (text.equals("false") || text.equals("0") || text.equals("off") || text.equals("no")) {
        return false
    }
    return null
}

/** Java String.trim() semantics without a Kotlin stdlib call. */
private fun trimAscii(value: String): String {
    var start = 0
    var end = value.length
    while (start < end && value[start] <= ' ') start++
    while (end > start && value[end - 1] <= ' ') end--
    return substringText(value, start, end)
}

private fun lowerAscii(value: String): String {
    val out = StringBuilder(value.length)
    var index = 0
    while (index < value.length) {
        val ch = value[index]
        if (ch >= 'A' && ch <= 'Z') {
            out.append((ch.code + 32).toChar())
        } else {
            out.append(ch)
        }
        index++
    }
    val text: String? = out.toString()
    return text ?: value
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

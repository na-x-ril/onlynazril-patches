@file:JvmName("FeatureFlags")

package app.onlynazril.extension.tiktok.flags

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

/** The last value each key answered, so an unchanged repeat skips stringifying and storage. */
private val LAST_VALUE = ConcurrentHashMap<String, Any>()

/** Sentinel for a recorded null string, since ConcurrentHashMap rejects null values. */
private val NULL_VALUE = Any()

private fun sameRecordedValue(previous: Any, current: Any): Boolean {
    if (previous === current) return true
    if (previous is Double && current is Double) {
        return previous.toRawBits() == current.toRawBits()
    }
    if (previous is Float && current is Float) {
        return previous.toRawBits() == current.toRawBits()
    }
    return previous == current
}

fun overrideBoolean(key: String?, appValue: Boolean): Boolean {
    val override = record("b", key, appValue)
    val parsed = parseBoolean(override)
    return parsed ?: appValue
}

fun overrideInt(key: String?, appValue: Int): Int {
    val override = record("i", key, appValue) ?: return appValue
    return try {
        (override.trim { it <= ' ' }).toInt()
    } catch (_: NumberFormatException) {
        appValue
    }
}

fun overrideLong(key: String?, appValue: Long): Long {
    val override = record("j", key, appValue) ?: return appValue
    return try {
        (override.trim { it <= ' ' }).toLong()
    } catch (_: NumberFormatException) {
        appValue
    }
}

fun overrideFloat(key: String?, appValue: Float): Float {
    val override = record("f", key, appValue) ?: return appValue
    return try {
        (override.trim { it <= ' ' }).toFloat()
    } catch (_: NumberFormatException) {
        appValue
    }
}

fun overrideDouble(key: String?, appValue: Double): Double {
    val override = record("d", key, appValue) ?: return appValue
    return try {
        (override.trim { it <= ' ' }).toDouble()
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
            "i" -> (override.trim { it <= ' ' }).toInt()
            "j" -> (override.trim { it <= ' ' }).toLong()
            "f" -> (override.trim { it <= ' ' }).toFloat()
            "d" -> (override.trim { it <= ' ' }).toDouble()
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
        // The picker wants the last value the app asked for. Keep the object instead of its
        // string so a getter read every frame with the same answer avoids both allocation and
        // the settings monitor; only a real change pays for the write.
        val current: Any = value ?: NULL_VALUE
        val previous = LAST_VALUE.putIfAbsent(key, current)
        if (previous == null) {
            recordSeen(ctx, type, key, value.toString())
        } else if (!sameRecordedValue(previous, current)) {
            LAST_VALUE.put(key, current)
            recordSeen(ctx, type, key, value.toString())
        }
    }
    val forced = when {
        SEAMLESS_SEARCH_KEY == key && FeedSearchSettings.isSearchAnimationEnabled() -> "1"
        DETAIL_TRANSITION_KEY == key && FeedSearchSettings.isSearchAnimationEnabled() -> "1"
        AVATAR_LEFT_KEY == key && FeedSearchSettings.isProfileAvatarLeftEnabled() -> "false"
        else -> null
    }
    val override = forced ?: flagOverride(key) ?: return null
    val stamp = "$value -> $override"
    val previousStamp = LOGGED.put(key, stamp)
    if (stamp != previousStamp) {
        Debug.print("flags: $type $key = $stamp")
    }
    return override
}

private fun parseBoolean(value: String?): Boolean? {
    if (value == null) return null
    val text = (value.trim { it <= ' ' }).lowercase()
    if (text == "true" || text == "1" || text == "on" || text == "yes") {
        return true
    }
    if (text == "false" || text == "0" || text == "off" || text == "no") {
        return false
    }
    return null
}

/** Matches Java String.trim(), which also strips control characters up to space. */



/** Keeps the live splash off while the startup toggle is on. */
fun forceLiveSplash(appValue: Boolean?): Boolean? =
    if (FeedSearchSettings.isAppStartupEnabled()) false else appValue

/** Keeps the first show splash from delaying startup while the startup toggle is on. */
fun forceSplashFirstShow(appValue: Int?): Int? =
    if (FeedSearchSettings.isAppStartupEnabled()) 0 else appValue

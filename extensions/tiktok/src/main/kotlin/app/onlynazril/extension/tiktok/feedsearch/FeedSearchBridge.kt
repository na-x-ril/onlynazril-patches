@file:Suppress("PLATFORM_CLASS_MAPPED_TO_KOTLIN")

package app.onlynazril.extension.tiktok.feedsearch

import java.lang.Integer as JavaInteger

import app.onlynazril.extension.tiktok.settings.FeedSearchSettings
import app.onlynazril.extension.tiktok.settings.overrideFor as flagOverride

/**
 * The bytecode guards for the search switches.
 */
object FeedSearchBridge {
    private const val SEAMLESS_SEARCH = "search_detail_seamless_transition_v1"
    private const val DETAIL_TRANSITION = "detail_saf_transition_anim"
    private const val AVATAR_LEFT = "profile_left_align_avatar_at_right_opt"
    private const val SEAMLESS_LENGTH = 36
    private const val DETAIL_LENGTH = 26

    @JvmStatic
    fun hidden(): Boolean {
        try {
            return FeedSearchSettings.isHidden()
        } catch (_: Throwable) {
            return true
        }
    }

    /**
     * The More tweaks hook for the search animation and avatar alignment flags.
     */
    @JvmStatic
    fun moreTweaksBoolean(key: String?, appValue: Boolean): Boolean {
        if (key == null) return appValue
        val seamless = key.length == SEAMLESS_LENGTH && SEAMLESS_SEARCH.equals(key)
        val avatarLeft = AVATAR_LEFT.equals(key)
        if (!seamless && !avatarLeft) return appValue
        try {
            if (seamless && FeedSearchSettings.isSearchAnimationEnabled()) return true
            if (avatarLeft && FeedSearchSettings.isProfileAvatarLeftEnabled()) return false
            val override = flagOverride(key) ?: return appValue
            val text = lowerAscii(trimAscii(override))
            if (text.equals("true") || text.equals("1")
                || text.equals("on") || text.equals("yes")
            ) {
                return true
            }
            if (text.equals("false") || text.equals("0")
                || text.equals("off") || text.equals("no")
            ) {
                return false
            }
        } catch (_: Throwable) {
        }
        return appValue
    }

    /**
     * The More tweaks hook for the int-backed transition flags.
     */
    @JvmStatic
    fun moreTweaksInt(key: String?, appValue: Int): Int {
        if (key == null) return appValue
        val length = key.length
        if (length != SEAMLESS_LENGTH && length != DETAIL_LENGTH) return appValue
        val seamless = length == SEAMLESS_LENGTH && SEAMLESS_SEARCH.equals(key)
        val quick = !seamless && length == DETAIL_LENGTH && DETAIL_TRANSITION.equals(key)
        if (!seamless && !quick) return appValue
        try {
            if (seamless && FeedSearchSettings.isSearchAnimationEnabled()) return 1
            if (quick && FeedSearchSettings.isSearchAnimationEnabled()) return 1
            val override = flagOverride(key) ?: return appValue
            return JavaInteger.parseInt(trimAscii(override))
        } catch (_: Throwable) {
        }
        return appValue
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

    private fun lowerAscii(value: String): String {
        var changed = false
        var index = 0
        while (index < value.length) {
            val ch = value[index]
            if (ch >= 'A' && ch <= 'Z') {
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
}

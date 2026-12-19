package app.onlynazril.extension.tiktok

import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

import app.onlynazril.extension.tiktok.internal.Debug
import app.onlynazril.extension.tiktok.internal.Reflect

/**
 * The one place a region is resolved for every element that shows one.
 */
object RegionSource {
    private const val MAX_HANDLES = 256
    private const val MAX_REPORTS = 120

    private val SEEN_AT_BIND: MutableMap<String, String> = ConcurrentHashMap()
    private val REGION_BY_HANDLE: MutableMap<String, String> = ConcurrentHashMap()
    private val AUTHOR_REGION_BY_UID: MutableMap<String, String> = ConcurrentHashMap()

    private var reported = 0

    @JvmStatic
    fun handleOf(user: Any?): String? {
        if (user == null) return null
        var unique = Reflect.string(user, "getUniqueId", "uniqueId")
        if (unique == null) {
            val raw = Reflect.readField(user, "uniqueId")
            if (raw is String) unique = raw
        }
        if (unique == null) return null
        unique = trimAscii(unique)
        if (hasPrefix(unique, "@")) unique = trimAscii(substringText(unique, 1, unique.length))
        return if (unique.length == 0) null else unique
    }

    @JvmStatic
    fun accountRegion(user: Any?): String? =
        upper(Reflect.string(user, "getRegion", "region"))

    @JvmStatic
    fun forUser(user: Any?, handle: String?): String? {
        if (user == null) return null
        if (handle != null) {
            val cached = REGION_BY_HANDLE.get(key(handle))
            if (cached != null) {
                if (reported < MAX_REPORTS) report(handle, user, null, cached, "cached")
                return cached
            }
        }
        val raw = Reflect.property(user, "getRegion", "region")
        var region = upper(if (raw is String) raw else null)
        var source: String? = if (region == null) null else "account"
        if (region == null && handle != null) {
            region = SEEN_AT_BIND.get(key(handle))
            if (region != null) source = "bound"
        }
        if (region != null && handle != null) REGION_BY_HANDLE.put(key(handle), region)
        if (reported < MAX_REPORTS) report(handle, user, raw, region, source)
        return region
    }

    @JvmStatic
    fun forAweme(aweme: Any?): String? {
        if (aweme == null) return null
        val author = Reflect.property(aweme, "getAuthor", "author")
        return forAuthor(aweme, author, handleOf(author))
    }

    /** Same as [forAweme], reusing an author and handle the caller already read. */
    @JvmStatic
    fun forAuthor(aweme: Any?, author: Any?, handle: String?): String? {
        if (aweme == null && author == null) return null
        if (author != null && handle != null) {
            val region = forUser(author, handle)
            if (region != null) return region
        }
        return upper(Reflect.string(aweme, "getRegion", "region"))
    }

    @JvmStatic
    fun forComment(comment: Any?): String? {
        val user = Reflect.property(comment, "getUser", "user")
        if (user == null) return null
        val handle = handleOf(user)
        if (handle == null) return null
        var region = forUser(user, handle)
        if (region != null) return region
        val uid = Reflect.string(user, "getUid", "uid")
        region = forUid(uid)
        if (region != null) report(handle, user, null, region, "author")
        return region
    }

    @JvmStatic
    fun forUid(uid: String?): String? {
        if (uid == null || uid.length == 0) return null
        return AUTHOR_REGION_BY_UID.get(uid)
    }

    @JvmStatic
    fun rememberAuthor(uid: String?, region: String?) {
        if (region == null) return
        if (uid == null || uid.length == 0) return
        if (region.equals(AUTHOR_REGION_BY_UID.get(uid))) return
        if (AUTHOR_REGION_BY_UID.size >= MAX_HANDLES) AUTHOR_REGION_BY_UID.clear()
        AUTHOR_REGION_BY_UID.put(uid, region)
    }

    @JvmStatic
    fun remember(handle: String?, region: String?) {
        if (handle == null || region == null) return
        val key = key(handle)
        if (!region.equals(REGION_BY_HANDLE.get(key))) {
            REGION_BY_HANDLE.put(key, region)
        }
        if (key.length == 0) return
        if (!region.equals(SEEN_AT_BIND.get(key))) {
            if (SEEN_AT_BIND.size >= MAX_HANDLES) SEEN_AT_BIND.clear()
            SEEN_AT_BIND.put(key, region)
        }
    }

    private fun report(
        handle: String?,
        user: Any?,
        raw: Any?,
        region: String?,
        source: String?,
    ) {
        if (reported >= MAX_REPORTS) return
        reported++
        Debug.print(
            "region: @" + (handle ?: "?")
                + " model=" + describeModel(user, raw)
                + " -> " + (region ?: "none")
                + " (from " + (source ?: "nothing") + ")" + Debug.by(4),
        )
    }

    private fun describeModel(user: Any?, raw: Any?): String {
        if (raw != null) return "'" + raw + "'"
        if (user == null) return "no user"
        val declared = Reflect.field(user.javaClass, "region") != null
            || Reflect.method(user.javaClass, "getRegion") != null
        return if (declared) "null (declared, unset)" else "absent (no getter or field)"
    }

    private fun key(handle: String): String = lowerAscii(trimAscii(handle))

    private fun upper(value: String?): String? {
        if (value == null) return null
        val trimmed = trimAscii(value)
        if (trimmed.length == 0) return null
        var changed = false
        var index = 0
        while (index < trimmed.length) {
            val ch = trimmed[index]
            if (ch >= 'a' && ch <= 'z') {
                changed = true
                break
            }
            index++
        }
        if (!changed) return trimmed
        val out = StringBuilder(trimmed.length)
        index = 0
        while (index < trimmed.length) {
            val ch = trimmed[index]
            out.append(if (ch >= 'a' && ch <= 'z') (ch.code - 32).toChar() else ch)
            index++
        }
        val text: String? = out.toString()
        return text ?: trimmed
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
            out.append(if (ch >= 'A' && ch <= 'Z') (ch.code + 32).toChar() else ch)
            index++
        }
        val text: String? = out.toString()
        return text ?: value
    }

    private fun hasPrefix(value: String, prefix: String): Boolean {
        if (prefix.length > value.length) return false
        var index = 0
        while (index < prefix.length) {
            if (value[index] != prefix[index]) return false
            index++
        }
        return true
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

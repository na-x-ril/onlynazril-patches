package app.onlynazril.extension.tiktok

import java.util.Arrays as JavaArrays

import app.onlynazril.extension.tiktok.internal.Debug
import app.onlynazril.extension.tiktok.internal.Reflect
import app.onlynazril.extension.tiktok.settings.HandleSettings

/**
 * Called at entry of User.getNickname(). Returns "@handle", or null to let the original method run.
 */
object HandleDelegate {
    private const val MAX_FRAMES = 16
    private const val MAX_MISS_REPORTS = 60
    private const val MAX_RENDER_REPORTS = 120
    private const val MAX_SKIP_REPORTS = 40
    private const val MAX_RENDER_FRAMES = 16
    private const val MAX_MISS_FRAMES = 8

    private var reportedMisses = 0
    private var reportedRenders = 0
    private var reportedSkips = 0
    private var reportedReplies = 0

    @JvmStatic
    fun getDisplayName(user: Any?): String? {
        try {
            if (user == null) return null
            if (!HandleSettings.isEnabled() && !HandleSettings.isRegionEnabled()) return null

            val surface = surface() ?: return null

            // Learned before the handle switch is asked: the region cache also feeds comment
            // replies and polls while the name stamp itself is off.
            val uid = Reflect.string(user, "getUid", "uid")
            val unique = RegionSource.handleOf(user)
            if (uid != null && uid.length != 0) {
                UserIndex.learnUser(uid, unique)
                if (HandleSettings.isRegionEnabled() && RegionSource.forUid(uid) == null) {
                    val region = RegionSource.accountRegion(user)
                    if (region != null) {
                        if (unique != null) RegionSource.remember(unique, region)
                        RegionSource.rememberAuthor(uid, region)
                    }
                }
            }

            if (!HandleSettings.handleOn(surface)) {
                reportSkip(surface, if (HandleSettings.isEnabled()) "surface off" else "handle off")
                return null
            }

            val raw = rawNickname(user)
            if (uid == null || uid.length == 0) {
                val reply = UserIndex.handleOfReply(raw)
                if (reply == null) {
                    reportSkip(
                        surface,
                        if (UserIndex.replyNameDisagrees(raw)) {
                            "a reply name that disagrees with its uid"
                        } else {
                            "a reply with no handle seen for its uid"
                        },
                    )
                    return null
                }
                val replyTarget = StampText.handle(reply)
                if (replyTarget == null || replyTarget.equals(raw)) return null
                reportRender(surface, replyTarget, user)
                return replyTarget
            }

            if (unique == null) return null
            val target = StampText.handle(unique)
            if (target == null || target.equals(raw)) return null

            reportRender(surface, target, user)
            return target
        } catch (_: Throwable) {
            return null
        }
    }

    @JvmStatic
    fun replyName(comment: Any?, raw: String?): String? {
        try {
            if (comment == null || raw == null) return null
            // Most comment getter calls are on rows with no reply name; return before the
            // fallback stack walk and settings lookups.
            if (trimAscii(raw).length == 0) return null
            if (!HandleSettings.isEnabled()) return null
            val surface = surface() ?: return null
            if (!HandleSettings.handleOn(surface)) return null
            val uid = Reflect.string(comment, "getReplyToUserId", "replyToUserId")
            val parentCid = Reflect.string(comment, "getReplyToReplyCommentId", "replyToReplyId")
            UserIndex.rememberReply(raw, uid, parentCid)
            val reply = UserIndex.handleOfReply(raw) ?: return null
            val target = StampText.handle(reply)
            if (target == null || target.equals(raw)) return null
            if (reportedReplies < MAX_RENDER_REPORTS && Debug.verbose()) {
                reportedReplies++
                Debug.print("reply render on " + surface + ": '" + target + "'")
            }
            return target
        } catch (_: Throwable) {
            return null
        }
    }

    /** Kept for callers compiled against the single-argument bridge. */
    @JvmStatic
    fun replyName(comment: Any?): String? {
        val rawField = Reflect.readField(comment, "replyToNickName")
        return replyName(comment, if (rawField is String) rawField else null)
    }

    private fun surface(): String? {
        val marked = BindBridge.currentSurface()
        if (marked != null) return marked
        val stack = stack()
        if (onStackAny(stack, Surfaces.COMMENT_CLASSES)) return Surfaces.COMMENTS
        if (mentionsFeed(stack)) return Surfaces.FEED
        if (onStackAny(stack, Surfaces.OTHER_CLASSES)) return Surfaces.FEED
        reportMiss()
        return null
    }

    private fun stack(): Array<StackTraceElement> {
        val frames = Thread.currentThread().stackTrace
        return if (frames.size > MAX_FRAMES) JavaArrays.copyOf(frames, MAX_FRAMES) else frames
    }

    private fun onStackAny(frames: Array<StackTraceElement>, classNames: Array<String>): Boolean {
        var frameIndex = 0
        while (frameIndex < frames.size) {
            val name: String? = frames[frameIndex].className
            if (name != null) {
                var classIndex = 0
                while (classIndex < classNames.size) {
                    if (startsWithText(name, classNames[classIndex])) return true
                    classIndex++
                }
            }
            frameIndex++
        }
        return false
    }

    private fun reportMiss() {
        if (reportedMisses >= MAX_MISS_REPORTS || !Debug.verbose()) return
        reportedMisses++
        Debug.print("surface miss: " + frames(MAX_MISS_FRAMES))
    }

    private fun mentionsFeed(frames: Array<StackTraceElement>): Boolean {
        var frameIndex = 0
        while (frameIndex < frames.size) {
            val name: String? = frames[frameIndex].className
            if (name != null) {
                var hintIndex = 0
                while (hintIndex < Surfaces.FEED_HINTS.size) {
                    if (containsText(name, Surfaces.FEED_HINTS[hintIndex])) return true
                    hintIndex++
                }
            }
            frameIndex++
        }
        return false
    }

    private fun rawNickname(user: Any?): String? {
        val raw = if (user == null) null else Reflect.readField(user, "nickname")
        return if (raw is String) raw else null
    }

    private fun reportRender(surface: String, target: String, user: Any?) {
        if (reportedRenders >= MAX_RENDER_REPORTS || !Debug.verbose()) return
        reportedRenders++
        Debug.print(
            "name render on " + surface + ": '" + target + "'" + gates(surface)
                + model(user) + " via " + frames(MAX_RENDER_FRAMES),
        )
    }

    private fun model(user: Any?): String {
        if (user == null) return " model=no user"
        val nickname = Reflect.readField(user, "nickname")
        return " model=uid:" + Reflect.string(user, "getUid", "uid") +
            " uniqueId:" + RegionSource.handleOf(user) +
            " nickname:'" + (if (nickname is String) nickname else "") + "'"
    }

    private fun reportSkip(surface: String, why: String) {
        if (reportedSkips >= MAX_SKIP_REPORTS || !Debug.verbose()) return
        reportedSkips++
        Debug.print("name skip on " + surface + ": " + why + gates(surface))
    }

    private fun gates(surface: String): String {
        return " (surface=" + onOff(HandleSettings.surfaceEnabled(surface)) +
            " handle=" + onOff(HandleSettings.isEnabled()) +
            " region=" + onOff(HandleSettings.isRegionEnabled()) +
            " time=" + onOff(HandleSettings.isPostTimeEnabled()) + ")"
    }

    private fun onOff(value: Boolean): String = if (value) "on" else "off"

    private fun frames(limit: Int): String {
        if (!Debug.verbose()) return ""
        val chain = StringBuilder()
        var taken = 0
        val stack = Thread.currentThread().stackTrace
        var index = 0
        while (index < stack.size) {
            val frame = stack[index]
            val name: String? = frame.className
            if (name != null
                && !startsWithText(name, "app.onlynazril.extension")
                && !startsWithText(name, "dalvik.")
                && !startsWithText(name, "java.lang.Thread")
            ) {
                if (taken++ > 0) chain.append(" <- ")
                chain.append(name).append('#').append(frame.methodName)
                if (taken >= limit) break
            }
            index++
        }
        return chain.toString()
    }

    private fun trimAscii(value: String): String {
        var start = 0
        var end = value.length
        while (start < end && value[start] <= ' ') start++
        while (end > start && value[end - 1] <= ' ') end--
        if (start == 0 && end == value.length) return value
        return substringText(value, start, end)
    }

    private fun startsWithText(value: String, prefix: String): Boolean {
        if (prefix.length > value.length) return false
        var index = 0
        while (index < prefix.length) {
            if (value[index] != prefix[index]) return false
            index++
        }
        return true
    }

    private fun containsText(value: String, needle: String): Boolean {
        if (needle.length == 0) return true
        if (needle.length > value.length) return false
        var start = 0
        while (start <= value.length - needle.length) {
            var index = 0
            while (index < needle.length && value[start + index] == needle[index]) index++
            if (index == needle.length) return true
            start++
        }
        return false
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

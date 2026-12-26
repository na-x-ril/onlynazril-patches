package app.onlynazril.extension.tiktok

import android.content.Context
import android.util.Log
import android.util.TypedValue
import android.widget.TextView

import app.onlynazril.extension.tiktok.internal.Debug
import app.onlynazril.extension.tiktok.internal.Reflect
import app.onlynazril.extension.tiktok.settings.HandleSettings

/**
 * Puts the post time and a commenter's region on the comment's own time view.
 */
object CommentDateBridge {
    private const val TAG = "tiktokHandle"
    private const val MAX_REPORTS = 12
    private const val SIZE_TAG = 0x7f0f9997
    private const val STEP_SP = 1f

    private var reported = 0

    @JvmStatic
    fun attach(comment: Any?, timeView: TextView?) {
        try {
            if (!HandleSettings.surfaceEnabled(Surfaces.COMMENTS)) {
                strip(timeView)
                report("comments surface off")
                return
            }
            val showTime = HandleSettings.timeOn(Surfaces.COMMENTS)
            val showRegion = HandleSettings.regionOn(Surfaces.COMMENTS)
            val copyEnabled = timeView != null && HandleSettings.isCopyOnHoldEnabled(timeView.context)
            if (!showTime && !showRegion && !copyEnabled && !HandleSettings.isEnabled()) {
                strip(timeView)
                report("time, region, handle and copy switches off")
                return
            }
            var nickname: String? = null
            var handle: String? = null
            var author: Any? = null
            var uid: String? = null
            if (comment != null) {
                author = Reflect.property(comment, "getUser", "user")
                val rawNickname = Reflect.readField(author, "nickname")
                nickname = if (rawNickname is String) rawNickname else null
                handle = RegionSource.handleOf(author)
                uid = Reflect.string(author, "getUid", "uid")
                UserIndex.rememberComment(
                    Reflect.string(comment, "getCid", "cid"),
                    uid,
                    nickname,
                    handle,
                )
                val replyRaw = Reflect.readField(comment, "replyToNickName")
                UserIndex.rememberReply(
                    if (replyRaw is String) replyRaw else null,
                    Reflect.string(comment, "getReplyToUserId", "replyToUserId"),
                    Reflect.string(comment, "getReplyToReplyCommentId", "replyToReplyId"),
                )
            }
            if (comment != null && timeView != null && copyEnabled) {
                HandleCopy.watchNear(timeView, nickname, handle)
            }
            if (!showTime && !showRegion) {
                strip(timeView)
                report("time and region switches off")
                return
            }
            if (timeView == null) {
                report("no time view")
                return
            }
            if (comment == null) {
                report("no comment")
                return
            }
            val context: Context = timeView.context
            val current = textOf(timeView)
            val time = if (showTime) {
                StampText.timeText(
                    timeView,
                    current,
                    createTimeOf(comment),
                    true,
                    HandleSettings.isCompactEnabled(context),
                    HandleSettings.datePattern(context),
                    HandleSettings.isClockEnabled(context),
                )
            } else {
                StampText.baseText(timeView, current)
            }
            var region: String? = null
            if (showRegion && author != null && handle != null) {
                region = RegionSource.forUser(author, handle)
                if (region == null) region = RegionSource.forUid(uid)
                if (region != null) RegionSource.rememberAuthor(uid, region)
            }
            if (region != null && HandleSettings.isRegionName(context)) {
                region = CountryName.of(context, region)
            }
            val target = StampText.withRegion(time, region)
            if (target.equals(current)) {
                report("already '" + current + "'")
                return
            }
            timeView.setTag(StampText.TARGET_TAG, target)
            timeView.setTag(StampText.BASE_TAG, time)
            enlarge(timeView)
            timeView.setText(target)
            report((if (time.length == 0) "no time on the view -> '" else "'") + target + "'")
        } catch (t: Throwable) {
            if (Debug.verbose()) Log.w(TAG, "comment time failed", t)
            report("failed: " + t)
        }
    }

    private fun createTimeOf(comment: Any): Long {
        val value = Reflect.property(comment, "getCreateTime", "createTime")
        return if (value is Number) value.toLong() else 0L
    }

    private fun enlarge(view: TextView) {
        val base = baseSize(view)
        val target = base + stepPx(view)
        val delta = view.textSize - target
        if (delta > 0.5f || delta < -0.5f) {
            view.setTextSize(TypedValue.COMPLEX_UNIT_PX, target)
        }
    }

    private fun stepPx(view: TextView): Float {
        try {
            return TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_SP,
                STEP_SP,
                view.resources.displayMetrics,
            )
        } catch (_: Throwable) {
            return 0f
        }
    }

    private fun baseSize(view: TextView): Float {
        val tag = view.getTag(SIZE_TAG)
        if (tag is Float) return tag
        val size = view.textSize
        view.setTag(SIZE_TAG, size)
        return size
    }

    private fun restoreSize(view: TextView) {
        val tag = view.getTag(SIZE_TAG)
        if (tag is Float) {
            val delta = view.textSize - tag
            if (delta > 0.5f || delta < -0.5f) {
                view.setTextSize(TypedValue.COMPLEX_UNIT_PX, tag)
            }
        }
    }

    private fun strip(timeView: TextView?) {
        if (timeView == null) return
        val current = textOf(timeView)
        val baseTag = timeView.getTag(StampText.BASE_TAG)
        val base = if (baseTag is String) baseTag else current
        if (!base.equals(current)) timeView.setText(base)
        restoreSize(timeView)
        timeView.setTag(StampText.TARGET_TAG, null)
        timeView.setTag(StampText.BASE_TAG, null)
    }

    private fun textOf(view: TextView): String {
        val text = view.text
        if (text == null) return ""
        if (text is String) return text
        return text.toString()
    }

    private fun report(what: String) {
        if (reported >= MAX_REPORTS) return
        reported++
        Debug.print("comment time: " + what)
    }
}

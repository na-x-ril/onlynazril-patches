@file:Suppress("PLATFORM_CLASS_MAPPED_TO_KOTLIN")

package app.onlynazril.extension.tiktok

import android.content.Context
import android.util.Log
import android.widget.TextView

import java.lang.Long as JavaLong

import app.onlynazril.extension.tiktok.internal.Debug
import app.onlynazril.extension.tiktok.internal.Reflect
import app.onlynazril.extension.tiktok.settings.HandleSettings

/**
 * Puts the post time and the creator's region on a comment poll's own date view.
 */
object PollDateBridge {
    private const val TAG = "tiktokHandle"
    private const val MAX_REPORTS = 12

    private var reported = 0

    @JvmStatic
    fun attach(poll: Any?, dateView: TextView?) {
        try {
            if (!HandleSettings.surfaceEnabled(Surfaces.COMMENTS)) {
                strip(dateView)
                report("comments surface off")
                return
            }
            val showTime = HandleSettings.timeOn(Surfaces.COMMENTS)
            val showRegion = HandleSettings.regionOn(Surfaces.COMMENTS)
            if (!showTime && !showRegion) {
                strip(dateView)
                report("time and region switches off")
                return
            }
            if (dateView == null) {
                report("no date view")
                return
            }
            if (poll == null) {
                report("no poll")
                return
            }
            val context: Context = dateView.context
            val current = textOf(dateView)
            val time = if (showTime) {
                StampText.timeText(
                    dateView,
                    current,
                    createTimeOf(poll),
                    true,
                    HandleSettings.isCompactEnabled(context),
                    HandleSettings.datePattern(context),
                    HandleSettings.isClockEnabled(context),
                )
            } else {
                StampText.baseText(dateView, current)
            }
            var region = if (showRegion) regionOf(poll) else null
            if (region != null && HandleSettings.isRegionName(context)) {
                region = CountryName.of(context, region)
            }
            val target = StampText.withRegion(time, region)
            if (target.equals(current)) {
                report("already '" + current + "'")
                return
            }
            dateView.setTag(StampText.TARGET_TAG, target)
            dateView.setTag(StampText.BASE_TAG, time)
            dateView.setText(target)
            report((if (time.length == 0) "no time on the view -> '" else "'") + target + "'")
        } catch (t: Throwable) {
            if (Debug.verbose()) Log.w(TAG, "poll date failed", t)
            report("failed: " + t)
        }
    }

    private fun createTimeOf(poll: Any): Long {
        val value = Reflect.property(poll, "getCreateTime", "createTime")
        return if (value is Number) value.toLong() else 0L
    }

    private fun regionOf(poll: Any): String? {
        val creator = Reflect.property(poll, "getCreatorId", "creatorId")
        if (creator !is Number) return null
        return RegionSource.forUid(JavaLong.toString(creator.toLong()))
    }

    private fun strip(dateView: TextView?) {
        if (dateView == null) return
        val current = textOf(dateView)
        val baseTag = dateView.getTag(StampText.BASE_TAG)
        val base = if (baseTag is String) baseTag else current
        if (!base.equals(current)) dateView.setText(base)
        dateView.setTag(StampText.TARGET_TAG, null)
        dateView.setTag(StampText.BASE_TAG, null)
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
        Debug.print("poll date: " + what)
    }
}

package app.onlynazril.extension.tiktok.playback

import android.content.Context

import java.util.LinkedHashSet

import app.onlynazril.extension.tiktok.internal.Debug
import app.onlynazril.extension.tiktok.internal.Reflect
import app.onlynazril.extension.tiktok.settings.ResumePlaybackSettings

/**
 * Lets TikTok's own progress-continue hand a video back at the position it stored.
 *
 * The app keeps one position per item and only hands it back when two of its own gates agree: the
 * experiment's enable flag and a feed event allow list. The patch forces both open while the switch
 * is on, so the position comes from the app's own store and the player applies it itself: no seek,
 * no frame at zero, nothing to time.
 *
 * The app would also hand back the last second of a video that already finished. That is what the
 * completed set prevents. A progress tick marks an item that ended, sat inside the end threshold,
 * or never passed the start threshold; the resume gate refuses those. A later tick outside the
 * thresholds clears the mark, so a video rewatched past the start resumes normally again.
 */
object ResumePlayback {
    /** The app's list is a ring, so the oldest mark may fall out once a newer item is refused. */
    private const val MAX_COMPLETED = 32

    /** Newest last; re-marking an item moves it to the young end. */
    private val COMPLETED = LinkedHashSet<String>()

    /** The item whose play request is being built, read by the continue gate and the resume gate. */
    @Volatile
    private var requestAid: String? = null

    private var allowed = 0
    private var skipped = 0
    private var last = "no resume request yet"

    /** Whether TikTok's own progress-continue may hand a position back. */
    @JvmStatic
    fun shouldEnableContinue(): Boolean = ResumePlaybackSettings.isEnabled()

    /** The item whose play request is being built, remembered so the gate can refuse a finished one. */
    @JvmStatic
    @Synchronized
    fun onResumeRequest(aweme: Any?) {
        requestAid = if (aweme == null) null else Reflect.string(aweme, "getAid", "aid")
    }

    /**
     * The native resume gate. With the switch on, every feed may use the position TikTok stored;
     * a video that reached its end stays out until a tick outside the thresholds clears it.
     */
    @JvmStatic
    @Synchronized
    fun allowResumeInThisFeed(appAllows: Boolean): Boolean {
        if (!ResumePlaybackSettings.isEnabled()) return appAllows

        val aid = requestAid
        val finished = aid != null && COMPLETED.contains(aid)
        val allow = !finished
        if (allow) {
            allowed++
        } else {
            skipped++
        }
        last = (if (aid == null) "current item" else aid) + (if (allow) " resumes" else " starts over")
        Debug.print("resume: " + last + " app=" + appAllows)
        return allow
    }

    /**
     * Marks an item that must not resume: it reached the end, fell inside the end threshold, or
     * has not passed the start threshold yet. A later tick outside those bounds clears the mark.
     */
    @JvmStatic
    @Synchronized
    fun onProgress(
        controller: Any?,
        sourceId: String?,
        positionMs: Long,
        durationMs: Long,
    ) {
        val ctx = ResumePlaybackSettings.appContext()
        if (!ResumePlaybackSettings.isEnabled(ctx)) return
        if (durationMs <= 0L || positionMs < 0L) return

        val aid = aid(controller, sourceId) ?: return
        val start = ResumePlaybackSettings.startSeconds(ctx).toLong() * 1000L
        val end = ResumePlaybackSettings.endSeconds(ctx).toLong() * 1000L
        val skip = positionMs >= durationMs
            || positionMs < start
            || durationMs - positionMs < end
        if (skip) {
            markCompleted(aid)
        } else {
            COMPLETED.remove(aid)
        }
    }

    /** The video finished normally; the app must not hand back its last second. */
    @JvmStatic
    @Synchronized
    fun onCompleted(controller: Any?, sourceId: String?) {
        val ctx = ResumePlaybackSettings.appContext()
        if (!ResumePlaybackSettings.isEnabled(ctx)) return

        val aid = aid(controller, sourceId) ?: return
        markCompleted(aid)
    }

    private fun markCompleted(aid: String) {
        COMPLETED.remove(aid)
        COMPLETED.add(aid)
        while (COMPLETED.size > MAX_COMPLETED) {
            val eldest = COMPLETED.iterator()
            if (!eldest.hasNext()) return
            eldest.next()
            eldest.remove()
        }
    }

    private fun aid(controller: Any?, sourceId: String?): String? {
        // The callback's source id is the item the player prepared; the controller field is only a
        // fallback because it can still name the previous cell on a preloaded one.
        if (sourceId != null && sourceId.length != 0) return sourceId
        val value = Reflect.readField(controller, "mCurrentAid")
        return if (value is String && value.length != 0) value else null
    }

    /** The screen's one line: what the gates have answered this run. */
    @JvmStatic
    @Synchronized
    fun summary(): String {
        val out = StringBuilder()
        out.append(allowed).append(" resumed, ")
        out.append(skipped).append(" from the start, ")
        out.append(COMPLETED.size).append(" finished \u00b7 ")
        out.append(last)
        val text: String? = out.toString()
        return text ?: ""
    }
}

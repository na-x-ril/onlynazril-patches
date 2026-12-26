@file:Suppress("PLATFORM_CLASS_MAPPED_TO_KOTLIN")

package app.onlynazril.extension.tiktok

import java.lang.String as JavaString
import java.util.ArrayList

import app.onlynazril.extension.tiktok.internal.Debug
import app.onlynazril.extension.tiktok.internal.Reflect
import app.onlynazril.extension.tiktok.settings.DownloadSettings

/**
 * The download feature's hooks.
 *
 * The download restriction and the watermark are both decided by the app's own ACL object,
 * com.ss.android.ugc.aweme.feed.model.ACLCommonShare: getCode() carries the restriction,
 * getShowType() how the entry is offered, and getTranscode() whether the file is watermarked on
 * the way out. Answering those three is enough, and the app then downloads the file itself, through
 * its own flow and its own progress, for every kind of content.
 *
 * That is the approach ReVanced's TikTok download patch takes
 * (https://gitlab.com/ReVanced/revanced-patches, GPLv3), and it is the one used here.
 *
 * The address the app calls its download address is redirected as well, so the file is taken from
 * the highest bitrate playback variant instead of the watermarked address.
 */
object DownloadBridge {
    private const val LOG_CAP = 8

    private var logged = 0

    /** ACLCommonShare#getCode(): the restriction on downloading, lifted. */
    @JvmStatic
    fun removeRestriction(): Boolean = DownloadSettings.everySheetOn()

    /** ACLCommonShare#getShowType(): how the entry is offered, opened. */
    @JvmStatic
    fun openEntry(): Boolean = DownloadSettings.everySheetOn()

    /** ACLCommonShare#getTranscode(): whether the file is watermarked on the way out. */
    @JvmStatic
    fun removeWatermark(): Boolean = DownloadSettings.noWatermarkOn()

    /**
     * The address the app hands out for a save, replaced by the best playback address the item
     * carries. Read by the app's own download, so what it fetches is the highest variant there is.
     */
    @JvmStatic
    fun addressFor(video: Any?, original: Any?): Any? {
        try {
            if (video == null || !DownloadSettings.bestQualityOn()) return original
            val best = bestQuality(video)
            return if (best != null) best else original
        } catch (t: Throwable) {
            report("download: address lookup failed (" + t + ")")
            return original
        }
    }

    private fun bestQuality(video: Any): Any? {
        val variants = ArrayList<Any?>()
        collect(variants, Reflect.property(video, "getRawBitRate", "rawBitRate"))
        collect(variants, Reflect.property(video, "getBitRate", "bitRate"))
        val play = Reflect.property(video, "getPlayAddr", "playAddr")
        if (play != null) collect(variants, Reflect.property(play, "getBitRate", "bitRate"))

        if (variants.isEmpty()) {
            report("download: no bitrate variants on the video")
            return null
        }

        var best: Any? = null
        var bestScore = -1L
        var bestGear = ""
        val seen = StringBuilder()
        var index = 0
        while (index < variants.size) {
            val variant = variants[index]
            val address = Reflect.property(variant, "getPlayAddr", "playAddr")
            if (address != null) {
                val gear = JavaString.valueOf(Reflect.property(variant, "getGearName", "gearName"))
                val quality = qualityOf(variant, gear)
                val rate = asNumber(Reflect.property(variant, "getBitRate", "bitRate"))
                val score = scoreOf(gear, quality, rate)
                if (seen.length < 200) {
                    seen.append(gear).append('/').append(quality).append(' ')
                }
                if (score > bestScore) {
                    bestScore = score
                    best = address
                    bestGear = gear + "/" + quality
                }
            }
            index++
        }
        report(
            "download: " + variants.size + " variant(s), best " + bestGear
                + " of [" + trimAscii(seen.toString()) + "]",
        )
        return best
    }

    private fun collect(into: MutableList<Any?>, list: Any?) {
        if (list is List<*>) into.addAll(list)
    }

    /** original_* first, then the higher quality class, then the higher bitrate. */
    private fun scoreOf(gear: String?, quality: Int, rate: Number?): Long {
        val original = if (gear != null && startsWithText(gear, "original")) 1_000_000_000L else 0L
        val bitrate = if (rate == null) 0L else Math.max(0L, rate.toLong()) / 1000L
        return original + quality.toLong() * 1_000_000L + bitrate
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

    /** The variant's quality class: its own height, or the largest number in its gear name. */
    private fun qualityOf(variant: Any?, gear: String?): Int {
        val height = Reflect.property(variant, "getVideoHeight", "videoHeight")
        if (height is Number && height.toInt() > 0) return height.toInt()
        val width = Reflect.property(variant, "getVideoWidth", "videoWidth")
        if (width is Number && width.toInt() > 0) return width.toInt()
        return biggestNumber(gear)
    }

    /** The largest number in a gear name, which is its quality class (original_1080_0). */
    private fun biggestNumber(text: String?): Int {
        if (text == null) return 0
        var best = 0
        var current = 0
        var index = 0
        while (index < text.length) {
            val c = text[index]
            if (c >= '0' && c <= '9') {
                current = current * 10 + (c.code - 48)
                if (current > best) best = current
            } else {
                current = 0
            }
            index++
        }
        return best
    }

    private fun asNumber(value: Any?): Number? = if (value is Number) value else null

    private fun trimAscii(value: String): String {
        var start = 0
        var end = value.length
        while (start < end && value[start] <= ' ') start++
        while (end > start && value[end - 1] <= ' ') end--
        if (start == 0 && end == value.length) return value
        val out = StringBuilder(end - start)
        var index = start
        while (index < end) {
            out.append(value[index])
            index++
        }
        val text: String? = out.toString()
        return text ?: ""
    }

    private fun report(message: String) {
        if (logged++ < LOG_CAP) Debug.print(message + Debug.by(4))
    }
}

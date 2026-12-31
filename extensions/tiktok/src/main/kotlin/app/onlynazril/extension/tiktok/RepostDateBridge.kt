package app.onlynazril.extension.tiktok

import android.content.Context
import android.util.Log
import android.widget.TextView

import app.onlynazril.extension.tiktok.internal.Debug
import app.onlynazril.extension.tiktok.internal.Reflect
import app.onlynazril.extension.tiktok.settings.HandleSettings

import java.lang.reflect.Field
import java.util.concurrent.ConcurrentHashMap

/**
 * Puts the repost time and the reposter's region on the reposts sheet's own time view.
 *
 * The sheet's cell hands over its item wrapper, which carries a state object holding the reposter
 * and the repost's create time in seconds. Both are read by field type rather than by name: the
 * state class is obfuscated and renames per build, while its shape (one `User` field, one `long`
 * field) does not. Holding the row's name copies the reposter's handle, as it does on a comment.
 */
object RepostDateBridge {
    private const val TAG = "tiktokHandle"
    private const val MAX_REPORTS = 12
    private const val USER_CLASS = "com.ss.android.ugc.aweme.profile.model.User"

    private val STATE_CACHE: MutableMap<String, Any> = ConcurrentHashMap()
    private val ABSENT = Any()

    private var reported = 0

    @JvmStatic
    fun attach(wrapper: Any?, timeView: TextView?) {
        try {
            if (!HandleSettings.surfaceEnabled(Surfaces.REPOSTS)) {
                strip(timeView)
                report("reposts surface off")
                return
            }
            val showTime = HandleSettings.timeOn(Surfaces.REPOSTS)
            val showRegion = HandleSettings.regionOn(Surfaces.REPOSTS)
            val copyEnabled = timeView != null && HandleSettings.isCopyOnHoldEnabled(timeView.context)
            if (!showTime && !showRegion && !copyEnabled && !HandleSettings.isEnabled()) {
                strip(timeView)
                report("time and region switches off")
                return
            }
            if (timeView == null) {
                report("no time view")
                return
            }
            if (wrapper == null) {
                report("no repost item")
                return
            }
            val state = stateOf(wrapper)
            if (state == null) {
                report("no repost state on the item")
                return
            }
            val fields = stateFields(state.javaClass)
            if (fields == null) {
                report("repost state shape not recognised")
                return
            }
            val author = read(fields.first, state)
            val createTime = (read(fields.second, state) as? Number)?.toLong() ?: 0L
            if (copyEnabled) {
                val rawNickname = Reflect.readField(author, "nickname")
                val nickname = if (rawNickname is String) rawNickname else null
                val handle = RegionSource.handleOf(author)
                HandleCopy.watchNear(timeView, nickname, handle)
            }
            if (!showTime && !showRegion) {
                report("time and region switches off")
                return
            }
            val context: Context = timeView.context
            val current = textOf(timeView)
            val time = if (showTime) {
                StampText.timeText(
                    timeView,
                    current,
                    createTime,
                    true,
                    HandleSettings.isCompactEnabled(context),
                    HandleSettings.datePattern(context),
                    HandleSettings.isClockEnabled(context),
                )
            } else {
                StampText.baseText(timeView, current)
            }
            var region: String? = null
            if (showRegion && author != null) {
                val handle = RegionSource.handleOf(author)
                val uid = Reflect.string(author, "getUid", "uid")
                region = RegionSource.forUser(author, handle)
                if (region == null) region = RegionSource.forUid(uid)
                if (region != null) RegionSource.rememberAuthor(uid, region)
            }
            if (region != null && HandleSettings.isRegionName(context)) {
                region = CountryName.of(context, region)
            }
            val target = StampText.withRegion(time, region)
            if (target == current) {
                report("already '" + current + "'")
                return
            }
            timeView.setTag(StampText.TARGET_TAG, target)
            timeView.setTag(StampText.BASE_TAG, time)
            timeView.setText(target)
            report((if (time.length == 0) "no time on the view -> '" else "'") + target + "'")
        } catch (t: Throwable) {
            if (Debug.verbose()) Log.w(TAG, "repost time failed", t)
            report("failed: " + t)
        }
    }

    /** The state object inside [wrapper]: the field whose class carries a `User` and a `long`. */
    private fun stateOf(wrapper: Any?): Any? {
        var index = 0
        val fields = Reflect.allFields(wrapper!!.javaClass)
        while (index < fields.size) {
            val field = fields[index]
            val value = read(field, wrapper)
            if (value != null && !isSimple(field.type) && stateFields(value.javaClass) != null) {
                return value
            }
            index++
        }
        return null
    }

    /** The `(user, createTime)` fields of a repost state class, resolved once per class name. */
    private fun stateFields(type: Class<*>?): Pair<Field, Field>? {
        if (type == null) return null
        val cached = STATE_CACHE.get(type.name)
        if (cached != null) {
            return if (cached === ABSENT) null else cached as Pair<Field, Field>
        }
        val found = findStateFields(type)
        STATE_CACHE.put(type.name, found ?: ABSENT)
        return found
    }

    private fun findStateFields(type: Class<*>): Pair<Field, Field>? {
        val userType = Reflect.findClass(USER_CLASS) ?: return null
        var userField: Field? = null
        var timeField: Field? = null
        for (field in Reflect.allFields(type)) {
            if (field.type == userType && userField == null) {
                userField = Reflect.accessible(field)
            } else if ((field.type == Long::class.javaPrimitiveType || field.type == Long::class.javaObjectType) &&
                timeField == null
            ) {
                timeField = Reflect.accessible(field)
            }
        }
        val user = userField
        val time = timeField
        return if (user != null && time != null) Pair(user, time) else null
    }

    private fun isSimple(type: Class<*>): Boolean =
        type.isPrimitive || type == String::class.java || Number::class.java.isAssignableFrom(type) ||
            type == Boolean::class.java

    private fun read(field: Field, target: Any?): Any? {
        try {
            return field.get(target)
        } catch (_: Throwable) {
            return null
        }
    }

    private fun strip(timeView: TextView?) {
        if (timeView == null) return
        val current = textOf(timeView)
        val baseTag = timeView.getTag(StampText.BASE_TAG)
        val base = if (baseTag is String) baseTag else current
        if (base != current) timeView.setText(base)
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
        Debug.print("repost time: " + what)
    }
}

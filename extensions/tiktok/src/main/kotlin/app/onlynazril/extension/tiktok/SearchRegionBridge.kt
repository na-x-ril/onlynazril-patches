package app.onlynazril.extension.tiktok

import android.util.Log
import android.widget.TextView

import java.lang.reflect.Field

import app.onlynazril.extension.tiktok.internal.Debug
import app.onlynazril.extension.tiktok.internal.Reflect
import app.onlynazril.extension.tiktok.settings.HandleSettings

/**
 * Puts the searched user's handle on the unique-id line in a search result row. A region known
 * from the feed cache or the row's own cards is appended too when one is already known; the
 * search payload itself leaves the user's region unset, so search never claims one.
 *
 * The stamp runs at the returns of the posted second-line writer, after it has
 * written that line: the click/analytics bind returns long before the text lands, so stamping
 * there reads an empty line. The writer's holder, the user it bound and the line view are all
 * obfuscated, so they are found by field type instead of by name: the holder is the runnable's
 * one object field, the user is the holder's `User` field, and the line is the holder's
 * `TextView` whose text still shows that user's unique id.
 *
 * Search renders under its own surface gate.
 */
object SearchRegionBridge {
    private const val TAG = "tiktokHandle"
    private const val MAX_REPORTS = 12
    private const val USER_CLASS = "com.ss.android.ugc.aweme.profile.model.User"
    private const val SEARCH_USER_CLASS = "com.ss.android.ugc.aweme.discover.model.SearchUser"

    private var reported = 0

    @JvmStatic
    fun attachRow(writer: Any?) {
        try {
            if (writer == null) return
            if (!HandleSettings.surfaceEnabled(Surfaces.SEARCH)) return
            val wantHandle = HandleSettings.handleOn(Surfaces.SEARCH)
            val wantRegion = HandleSettings.regionOn(Surfaces.SEARCH)
            if (!wantHandle && !wantRegion) return
            val holder = holderOf(writer) ?: return
            val row = rowOf(holder) ?: return
            val user = row.first ?: return
            val unique = RegionSource.handleOf(user) ?: return
            val line = idLine(holder, unique) ?: run {
                report("no line showing '" + unique + "'")
                return
            }
            stamp(line, user, row.second, unique, wantHandle, wantRegion)
        } catch (t: Throwable) {
            if (Debug.verbose()) Log.w(TAG, "search stamp failed", t)
            report("failed: " + t)
        }
    }

    /** The holder the writer was created for: its only field that is not a string or a boolean. */
    private fun holderOf(writer: Any): Any? {
        for (field in Reflect.allFields(writer.javaClass)) {
            val type = field.type
            if (type == String::class.java || type.isPrimitive) continue
            val value = read(field, writer)
            if (value != null) return value
        }
        return null
    }

    /** The holder's `(user, searchUser)` pair, either half null when the holder lacks that field. */
    private fun rowOf(holder: Any): Pair<Any?, Any?>? {
        val userType = Reflect.findClass(USER_CLASS)
        val searchUserType = Reflect.findClass(SEARCH_USER_CLASS)
        var user: Any? = null
        var searchUser: Any? = null
        for (field in Reflect.allFields(holder.javaClass)) {
            val value = read(field, holder) ?: continue
            if (userType != null && field.type == userType && user == null) user = value
            if (searchUserType != null && field.type == searchUserType && searchUser == null) {
                searchUser = value
            }
            if (user != null && searchUser != null) break
        }
        if (user == null && searchUser != null) {
            user = Reflect.property(searchUser, "getUser", "user")
        }
        return if (user == null && searchUser == null) null else Pair(user, searchUser)
    }

    /**
     * Region from the row's own video cards: the search payload leaves the user's region unset,
     * but a card by that user carries the aweme region the feed stamps from.
     */
    private fun cardRegion(searchUser: Any?, unique: String): String? {
        if (searchUser == null) return null
        val cards = Reflect.property(searchUser, "getAwemeCards", "awemeCards")
        if (cards !is List<*>) return null
        for (card in cards) {
            if (card == null) continue
            val author = Reflect.property(card, "getAuthor", "author")
            if (RegionSource.handleOf(author) != unique) continue
            val region = RegionSource.forAweme(card)
            if (region != null) return region
        }
        return null
    }

    /** The holder's line view: the `TextView` field still showing [unique]. */
    private fun idLine(holder: Any, unique: String): TextView? {
        for (field in Reflect.allFields(holder.javaClass)) {
            if (!TextView::class.java.isAssignableFrom(field.type)) continue
            val value = read(field, holder)
            if (value !is TextView) continue
            val shown = StampText.baseText(value, textOf(value).trim { it <= ' ' })
            if (shown == unique || shown == "@" + unique) return value
        }
        return null
    }

    private fun stamp(
        line: TextView,
        user: Any,
        searchUser: Any?,
        unique: String,
        wantHandle: Boolean,
        wantRegion: Boolean,
    ) {
        val current = textOf(line)
        val shown = StampText.baseText(line, current.trim { it <= ' ' })
        var region: String? = null
        if (wantRegion) {
            region = RegionSource.forUser(user, unique)
            if (region == null) region = RegionSource.accountRegion(user)
            val uid = Reflect.string(user, "getUid", "uid")
            if (region == null) region = RegionSource.forUid(uid)
            if (region == null) region = cardRegion(searchUser, unique)
            if (region == null) {
                report("no region known for '" + unique + "'")
            } else {
                RegionSource.rememberAuthor(uid, region)
                if (HandleSettings.isRegionName(line.context)) {
                    region = CountryName.of(line.context, region)
                }
            }
        }
        var target = shown
        if (wantHandle) target = StampText.handle(target) ?: target
        if (region != null) target = StampText.withRegion(target, region)
        if (target == current) {
            report("already '" + current + "'")
            return
        }
        line.setTag(StampText.TARGET_TAG, target)
        line.setTag(StampText.BASE_TAG, shown)
        line.setText(target)
        report("'" + target + "'")
    }

    private fun read(field: Field, target: Any): Any? {
        return try {
            Reflect.accessible(field).get(target)
        } catch (_: Throwable) {
            null
        }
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
        Debug.print("search region: " + what)
    }
}

package app.onlynazril.extension.tiktok.streakrenew

import android.content.Context
import android.database.sqlite.SQLiteDatabase

import app.onlynazril.extension.tiktok.internal.Debug
import app.onlynazril.extension.tiktok.settings.HandleSettings

import org.json.JSONObject

import java.io.File

/**
 * Reads the pickers' source lists from TikTok's own Room databases, read-only.
 *
 * Verified on device (48.3.3, debuggable build, `run-as`):
 *
 * - Favorites: `databases/db_im_sticker`, table `favourite_sticker`: `id`, `sticker_type`,
 *   `fav_time`, `low/mid/high_resolution_url`, `display_order`. 98 rows on the test device.
 * - Streak chats: `databases/db_im_contact` (base file, no uid suffix), table `USER_INTERACTION`.
 *   `BUSINESS_TYPE=1` rows carry the streak JSON. Single chats use `conv_type=1` and
 *   `conv_id=0:1:<selfUid>:<peerUid>`; groups use `conv_type=2` and a plain numeric `conv_id`.
 *   The row's `streak` field is the day count; `streak_level` is a level tier. Group rows carry
 *   member uids in `users` and an empty `day_begin_array`.
 * - Names/avatars: `databases/db_im_contact-<uid>`, table `IM_USER_BASE_INFO` (`UID`, `NICK_NAME`,
 *   `UNIQUE_ID`, `AVATAR_THUMB`). `AVATAR_THUMB` is a url-model JSON; its first `url_list` entry
 *   is used. Single-chat peers resolve here by peer uid; group names join the contacts for the
 *   row's `users` uids.
 * - Group names: `databases/biz_2_<bizUid>_im.db`, `conversation_core.name`, when the group is
 *   present in that plaintext database. The main encrypted IM database is not readable here, so
 *   the streak row's member uids are the reliable fallback.
 *
 * Every open is `OPEN_READONLY` on a path inside the app's own data dir. A missing file, a
 * missing table, or a locked page yields an empty list. Nothing here writes to the host DBs.
 * Safe weekday note: none of this depends on obfuscated class or method names, only on table
 * and column names that Room persists.
 */
object StreakPickerData {

    /** One conversation the user can target: id, display name, avatar url. */
    data class StreakTarget(
        val conversationId: String,
        val displayName: String,
        val streakDays: Int,
        val avatarUrl: String?,
    )

    /** One favorite sticker: id, label, preview url, plus fields the host template needs. */
    data class FavoriteSticker(
        val stickerId: String,
        val label: String,
        val imageUrl: String?,
        val stickerType: Int = 0,
        val setId: Long = 0L,
        val creatorUid: Long = 0L,
        val creatorNickname: String = "",
        val uri: String? = null,
        val width: Int = 0,
        val height: Int = 0,
        val originVideoId: Long = 0L,
        val originVideoUserId: Long = 0L,
    )

    private const val STICKER_DB = "db_im_sticker"
    private const val CONTACT_DB = "db_im_contact"
    private const val CONTACT_DB_PREFIX = "db_im_contact-"
    private const val CONVERSATION_DB_INFIX = "_im.db"

    /**
     * In-memory result caches, keyed by the source files' (path, mtime, size) stamps.
     *
     * Opening a picker twice must not re-query three Room databases. A stamp mismatch (TikTok
     * wrote since) drops the cache and re-reads; the stamp is checked on every call, on the
     * caller's worker thread, so a stale list is never served after the source changed.
     */
    private val cacheLock = Any()

    @Volatile
    private var cachedTargets: List<StreakTarget>? = null

    @Volatile
    private var cachedTargetsStamp: String? = null

    @Volatile
    private var cachedStickers: List<FavoriteSticker>? = null

    @Volatile
    private var cachedStickersStamp: String? = null

    /**
     * Active streak chats from `USER_INTERACTION`, highest streak first.
     *
     * Single chats resolve name and avatar from the per-user contact DB by peer uid (the last
     * `conv_id` segment). Group chats resolve their stored name from the conversation DB.
     */
    @JvmStatic
    fun streakTargets(): List<StreakTarget> {
        val context = HandleSettings.appContext() ?: return emptyList()
        val stamp = targetsStamp(context)
        synchronized(cacheLock) {
            if (stamp != null && stamp == cachedTargetsStamp) {
                cachedTargets?.let { return it }
            }
        }
        val loaded = loadStreakTargets(context)
        if (stamp != null && loaded.isNotEmpty()) {
            synchronized(cacheLock) {
                cachedTargets = loaded
                cachedTargetsStamp = stamp
            }
        }
        return loaded
    }

    private fun loadStreakTargets(context: Context): List<StreakTarget> {
        val targets = ArrayList<StreakTarget>()
        val seen = HashSet<String>()
        var db: SQLiteDatabase? = null
        return try {
            val baseFile = File(context.getDatabasePath(CONTACT_DB).absolutePath)
            if (!baseFile.isFile) return emptyList()
            db = SQLiteDatabase.openDatabase(
                baseFile.absolutePath,
                null,
                SQLiteDatabase.OPEN_READONLY,
            )
            val contacts = contactIndex(context)
            val groupNames = conversationNames(context)
            // The group streak conv_id is absent from the plaintext biz DB on this build, so its
            // participants cannot be read there. Fall back to member names when they are present.
            val groupMembers = groupMemberNames(context, contacts)
            val cursor = db.rawQuery(
                "SELECT DATA FROM USER_INTERACTION WHERE BUSINESS_TYPE = 1 AND DATA IS NOT NULL",
                null,
            )
            cursor.use {
                while (it.moveToNext()) {
                    val jsonText = it.getString(0) ?: continue
                    val parsed = parseStreakRecord(jsonText) ?: continue
                    if (!seen.add(parsed.convId)) continue
                    val peerUid = peerUidOf(parsed.convId)
                    val contact = peerUid?.let { uid -> contacts[uid] }
                    val display = contact?.name
                        ?: groupNames[parsed.convId]
                        ?: memberNames(parsed.memberUids, contacts)
                        ?: groupMembers[parsed.convId]
                        ?: parsed.convId
                    targets.add(
                        StreakTarget(
                            parsed.convId,
                            display,
                            parsed.streakDays,
                            contact?.avatarUrl,
                        ),
                    )
                }
            }
            targets.sortByDescending { target -> target.streakDays }
            targets
        } catch (failure: Throwable) {
            Debug.warn("streak renew: reading USER_INTERACTION failed", failure)
            emptyList()
        } finally {
            db?.close()
        }
    }

    /** Favorite stickers from `db_im_sticker.favourite_sticker`, `fav_time` descending. */
    @JvmStatic
    fun favoriteStickers(): List<FavoriteSticker> {
        val context = HandleSettings.appContext() ?: return emptyList()
        val file = File(context.getDatabasePath(STICKER_DB).absolutePath)
        val stamp = stampOf(file)
        synchronized(cacheLock) {
            if (stamp == cachedStickersStamp) {
                cachedStickers?.let { return it }
            }
        }
        val loaded = loadFavoriteStickers(context, file)
        if (stamp != null && loaded.isNotEmpty()) {
            synchronized(cacheLock) {
                cachedStickers = loaded
                cachedStickersStamp = stamp
            }
        }
        return loaded
    }

    private fun loadFavoriteStickers(
        context: Context,
        file: File,
    ): List<FavoriteSticker> {
        if (!file.isFile) return emptyList()
        var db: SQLiteDatabase? = null
        return try {
            db = SQLiteDatabase.openDatabase(file.absolutePath, null, SQLiteDatabase.OPEN_READONLY)
            val stickers = ArrayList<FavoriteSticker>()
            val cursor = db.rawQuery(
                "SELECT id, sticker_type, " +
                    "coalesce(nullif(mid_resolution_url,''), low_resolution_url) AS url, " +
                    "set_id, creator_uid, ext " +
                    "FROM favourite_sticker ORDER BY fav_time DESC",
                null,
            )
            cursor.use {
                while (it.moveToNext()) {
                    val id = it.getString(0) ?: continue
                    if (id.isBlank()) continue
                    val type = it.getInt(1)
                    val url = it.getString(2)?.takeIf { value -> value.isNotBlank() }
                    val ext = it.getString(5)
                    val meta = parseStickerExt(ext)
                    stickers.add(
                        FavoriteSticker(
                            id,
                            stickerLabel(id),
                            url,
                            type,
                            it.getLong(3),
                            it.getLong(4),
                            meta.creatorNickname,
                            meta.uri,
                            meta.width,
                            meta.height,
                            meta.originVideoId,
                            meta.originVideoUserId,
                        ),
                    )
                }
            }
            stickers
        } catch (failure: Throwable) {
            Debug.warn("streak renew: reading favourite_sticker failed", failure)
            emptyList()
        } finally {
            db?.close()
        }
    }

    /**
     * Group display names built from participant names (`"Alice, Bob"`), for groups whose stored
     * name is empty. Joined member names beat a raw conversation id on screen.
     */
    private fun groupMemberNames(
        context: Context,
        contacts: Map<Long, ContactInfo>,
    ): Map<String, String> {
        val names = HashMap<String, String>()
        val file = conversationDbFile(context) ?: return names
        if (!file.isFile) return names
        var db: SQLiteDatabase? = null
        try {
            db = SQLiteDatabase.openDatabase(file.absolutePath, null, SQLiteDatabase.OPEN_READONLY)
            val membersByConversation = HashMap<String, ArrayList<String>>()
            val cursor = db.rawQuery(
                "SELECT conversation_id, user_id FROM participant ORDER BY sort_order ASC",
                null,
            )
            cursor.use {
                while (it.moveToNext()) {
                    val convId = it.getString(0) ?: continue
                    val uid = it.getString(1)?.toLongOrNull() ?: continue
                    val display = contacts[uid]?.name ?: continue
                    val members = membersByConversation[convId]
                        ?: ArrayList<String>().also { created -> membersByConversation[convId] = created }
                    if (!members.contains(display)) members.add(display)
                }
            }
            for ((convId, members) in membersByConversation) {
                if (members.isNotEmpty()) {
                    names[convId] = members.joinToString(", ")
                }
            }
        } catch (_: Throwable) {
        } finally {
            db?.close()
        }
        return names
    }

    private fun conversationDbFile(context: Context): File? {
        val dir = context.getDatabasePath("placeholder").parentFile ?: return null
        val files = dir.listFiles() ?: return null
        var best: File? = null
        for (file in files) {
            val name = file.name
            if (!name.startsWith("biz_") || !name.endsWith(CONVERSATION_DB_INFIX)) continue
            if (name.startsWith("biz_2_") && (best == null || file.length() > best.length())) {
                best = file
            }
        }
        return best
    }

    private data class StreakRecord(
        val convId: String,
        val streakDays: Int,
        val memberUids: List<Long>,
    )

    private fun parseStreakRecord(jsonText: String): StreakRecord? {
        return try {
            val obj = JSONObject(jsonText)
            val convId = obj.optString("conv_id").takeIf { it.isNotBlank() } ?: return null
            val days = obj.optInt("streak", obj.optInt("streak_level", 0))
            val users = obj.optJSONArray("users")
            val memberUids = ArrayList<Long>()
            if (users != null) {
                var index = 0
                while (index < users.length()) {
                    val uid = users.optJSONObject(index)?.optLong("uid", 0L) ?: 0L
                    if (uid > 0L) memberUids.add(uid)
                    index++
                }
            }
            StreakRecord(convId, days, memberUids.toList())
        } catch (_: Throwable) {
            null
        }
    }

    /** Display names for group members recorded on the streak row, in stored order. */
    private fun memberNames(
        memberUids: List<Long>,
        contacts: Map<Long, ContactInfo>,
    ): String? {
        val names = ArrayList<String>()
        for (uid in memberUids) {
            val name = contacts[uid]?.name ?: continue
            if (!names.contains(name)) names.add(name)
        }
        if (names.isEmpty()) return null
        return names.joinToString(", ")
    }

    /**
     * Peer uid of a single chat from its `conv_id` (`0:1:<self>:<peer>`).
     *
     * Group conv ids are plain numerics and return null, as do malformed ids.
     */
    private fun peerUidOf(convId: String): Long? {
        val segments = convId.split(":")
        if (segments.size != 4) return null
        return segments[3].toLongOrNull()
    }

    /** One contact row: display name and first avatar url. */
    private data class ContactInfo(val name: String, val avatarUrl: String?)

    /** Per-user contact index by uid, from `db_im_contact-<uid>.IM_USER_BASE_INFO`. */
    private fun contactIndex(context: Context): Map<Long, ContactInfo> {
        val index = HashMap<Long, ContactInfo>()
        val db = contactDatabase(context) ?: return index
        try {
            val cursor = db.rawQuery(
                "SELECT UID, NICK_NAME, UNIQUE_ID, AVATAR_THUMB, AVATAR_MEDIUM " +
                    "FROM IM_USER_BASE_INFO",
                null,
            )
            cursor.use {
                while (it.moveToNext()) {
                    val uid = it.getLong(0)
                    val nick = it.getString(1)?.trim { ch -> ch <= ' ' }
                    val unique = it.getString(2)?.trim { ch -> ch <= ' ' }
                    val name = when {
                        !nick.isNullOrBlank() && !unique.isNullOrBlank() -> "@$unique"
                        !nick.isNullOrBlank() -> nick
                        !unique.isNullOrBlank() -> "@$unique"
                        else -> uid.toString()
                    }
                    val thumb = it.getString(3) ?: ""
                    val medium = it.getString(4) ?: ""
                    val avatar = firstUrlFromJson(thumb) ?: firstUrlFromJson(medium)
                    index[uid] = ContactInfo(name, avatar)
                }
            }
        } catch (_: Throwable) {
        } finally {
            db.close()
        }
        return index
    }

    /** Group names from `biz_*_im.db.conversation_core`, keyed by conversation id. */
    private fun conversationNames(context: Context): Map<String, String> {
        val names = HashMap<String, String>()
        val file = conversationDbFile(context) ?: return names
        if (!file.isFile) return names
        var db: SQLiteDatabase? = null
        try {
            db = SQLiteDatabase.openDatabase(file.absolutePath, null, SQLiteDatabase.OPEN_READONLY)
            val cursor = db.rawQuery(
                "SELECT conversation_id, name FROM conversation_core",
                null,
            )
            cursor.use {
                while (it.moveToNext()) {
                    val id = it.getString(0) ?: continue
                    val name = it.getString(1) ?: continue
                    if (name.isNotBlank()) names[id] = name
                }
            }
        } catch (_: Throwable) {
        } finally {
            db?.close()
        }
        return names
    }

    private fun contactDatabase(context: Context): SQLiteDatabase? {
        val file = contactDatabaseFile(context) ?: return null
        return try {
            SQLiteDatabase.openDatabase(file.absolutePath, null, SQLiteDatabase.OPEN_READONLY)
        } catch (_: Throwable) {
            null
        }
    }

    /**
     * First `url_list` entry of a host url-model JSON, properly unescaped.
     *
     * The stored JSON escapes `=` and `&` as `\u003d`/`\u0026`; a manual scan would hand the
     * loader a url that 404s. `JSONObject` decodes those. Falls back to a manual scan when the
     * column is a bare url instead of JSON.
     */
    private fun firstUrlFromJson(raw: String): String? {
        val trimmed = raw.trim { it <= ' ' }
        if (trimmed.startsWith("http")) return trimmed
        try {
            val obj = JSONObject(trimmed)
            val list = obj.optJSONArray("url_list") ?: obj.optJSONArray("UrlList")
            if (list != null && list.length() > 0) {
                val first = list.optString(0)
                if (first.isNotBlank()) return first
            }
        } catch (_: Throwable) {
        }
        var index = trimmed.indexOf("http://")
        if (index < 0) index = trimmed.indexOf("https://")
        if (index < 0) return null
        var end = index
        while (end < trimmed.length) {
            val ch = trimmed[end]
            if (ch == '"' || ch == ',' || ch == '}' || ch == ']' || ch <= ' ') break
            end++
        }
        if (end <= index) return null
        return trimmed.substring(index, end)
    }

    /** Stamp of every file the targets read from; any change invalidates the cached list. */
    private fun targetsStamp(context: Context): String? {
        val parts = ArrayList<String>()
        val base = File(context.getDatabasePath(CONTACT_DB).absolutePath)
        stampOf(base)?.let { parts.add(it) }
        val perUser = contactDatabaseFile(context)
        stampOf(perUser)?.let { parts.add(it) }
        val conversation = conversationDbFile(context)
        stampOf(conversation)?.let { parts.add(it) }
        if (parts.isEmpty()) return null
        return parts.joinToString("|")
    }

    private fun contactDatabaseFile(context: Context): File? {
        val dir = context.getDatabasePath("placeholder").parentFile ?: return null
        val files = dir.listFiles() ?: return null
        for (file in files) {
            if (!file.name.startsWith(CONTACT_DB_PREFIX)) continue
            if (file.name.substringAfter(CONTACT_DB_PREFIX).toLongOrNull() == null) continue
            return file
        }
        return null
    }

    /** `path:mtime:size`, or null when the file is missing. WAL sidecars count too. */
    private fun stampOf(file: File?): String? {
        if (file == null || !file.isFile) return null
        val builder = StringBuilder()
        builder.append(file.absolutePath)
        builder.append(':').append(file.lastModified())
        builder.append(':').append(file.length())
        val wal = File(file.absolutePath + "-wal")
        if (wal.isFile) {
            builder.append("|wal:").append(wal.lastModified()).append(':').append(wal.length())
        }
        return builder.toString()
    }

    private data class StickerExt(
        val uri: String?,
        val width: Int,
        val height: Int,
        val creatorNickname: String,
        val originVideoId: Long,
        val originVideoUserId: Long,
    )

    private fun parseStickerExt(raw: String?): StickerExt {
        if (raw.isNullOrBlank()) return StickerExt(null, 0, 0, "", 0L, 0L)
        return try {
            val obj = JSONObject(raw)
            StickerExt(
                obj.optString("uri").takeIf { it.isNotBlank() },
                obj.optString("normal_img_width").toIntOrNull()
                    ?: obj.optInt("normal_img_width", 0),
                obj.optString("normal_img_height").toIntOrNull()
                    ?: obj.optInt("normal_img_height", 0),
                obj.optString("creator_nickname"),
                obj.optString("origin_video_id").toLongOrNull()
                    ?: obj.optLong("origin_video_id", 0L),
                obj.optString("origin_video_user_id").toLongOrNull()
                    ?: obj.optLong("origin_video_user_id", 0L),
            )
        } catch (_: Throwable) {
            StickerExt(null, 0, 0, "", 0L, 0L)
        }
    }

    private fun stickerLabel(id: String): String {
        // favourite_sticker carries no display name; the url's last segment stays unique on screen.
        return "Sticker $id"
    }
}

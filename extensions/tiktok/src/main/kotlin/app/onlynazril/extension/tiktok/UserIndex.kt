package app.onlynazril.extension.tiktok

import java.util.concurrent.ConcurrentHashMap

/**
 * The handle behind a reply line, resolved by account id rather than by name.
 */
object UserIndex {
    private const val MAX_ENTRIES = 512

    private val HANDLE_BY_UID: MutableMap<String, String> = ConcurrentHashMap()
    private val NICKNAME_BY_UID: MutableMap<String, String> = ConcurrentHashMap()
    private val UID_BY_CID: MutableMap<String, String> = ConcurrentHashMap()
    private val NICKNAME_BY_CID: MutableMap<String, String> = ConcurrentHashMap()
    private val HANDLE_BY_CID: MutableMap<String, String> = ConcurrentHashMap()

    private val REPLY = ThreadLocal<Array<String?>>()

    @JvmStatic
    fun rememberComment(cid: String?, uid: String?, nickname: String?, handle: String?) {
        if (cid == null || cid.length == 0) return
        if (uid != null && uid.length != 0) putBounded(UID_BY_CID, cid, uid)
        if (nickname != null) {
            val clean = nickname.trim { it <= ' ' }
            if (clean.length != 0) putBounded(NICKNAME_BY_CID, cid, clean)
        }
        if (handle != null) putBounded(HANDLE_BY_CID, cid, handle)
    }

    @JvmStatic
    fun rememberReply(nickname: String?, uid: String?, parentCid: String?) {
        if (uid == null || uid.length == 0) {
            REPLY.remove()
            return
        }
        REPLY.set(arrayOf<String?>(uid, nickname, parentCid))
        if (nickname != null) {
            val clean = nickname.trim { it <= ' ' }
            if (clean.length != 0) putBounded(NICKNAME_BY_UID, uid, clean)
        }
    }

    @JvmStatic
    fun learnUser(uid: String?, handle: String?) {
        if (uid == null || uid.length == 0 || handle == null) return
        if (handle == HANDLE_BY_UID.get(uid)) return
        putBounded(HANDLE_BY_UID, uid, handle)
    }

    @JvmStatic
    fun handleOfReply(nickname: String?): String? {
        val reply = REPLY.get() ?: return null
        val uid = reply[0] ?: return null
        val parentCid = reply[2]

        val uidHandle = HANDLE_BY_UID.get(uid)
        if (parentCid != null && parentCid.length != 0) {
            val parentUid = UID_BY_CID.get(parentCid)
            if (parentUid != null && parentUid != uid) return null
            val parentName = NICKNAME_BY_CID.get(parentCid)
            if (parentName != null && nickname != null
                && normalize(parentName) != normalize(nickname)
            ) {
                return null
            }
            val parentHandle = HANDLE_BY_CID.get(parentCid)
            if (parentHandle != null && uidHandle != null && parentHandle != uidHandle) {
                return null
            }
            if (uidHandle == null && parentHandle != null) return checked(parentHandle, nickname, uid)
        }
        return checked(uidHandle, nickname, uid)
    }

    @JvmStatic
    fun replyNameDisagrees(nickname: String?): Boolean {
        val reply = REPLY.get() ?: return false
        if (nickname == null) return false
        val uid = reply[0] ?: return false
        val learned = NICKNAME_BY_UID.get(uid) ?: return false
        return normalize(learned) != normalize(nickname)
    }

    private fun checked(handle: String?, nickname: String?, uid: String): String? {
        if (handle == null) return null
        val learned = NICKNAME_BY_UID.get(uid)
        if (learned != null && nickname != null && normalize(learned) != normalize(nickname)) {
            return null
        }
        return handle
    }

    private fun putBounded(map: MutableMap<String, String>, key: String, value: String) {
        if (map.size >= MAX_ENTRIES) map.clear()
        map.put(key, value)
    }

    private fun normalize(text: String): String = (text.trim { it <= ' ' }).lowercase()



}

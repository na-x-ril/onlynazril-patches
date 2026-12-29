package app.onlynazril.extension.tiktok

/**
 * The name a mention is inserted with, before the comment composer puts its own "@" in front.
 */
object MentionText {
    @JvmStatic
    fun withoutLeadingAt(name: String?): String? {
        if (name == null) return null
        var start = 0
        while (start < name.length && name[start] == '@') start++
        if (start == 0) return name
        return name.substring(start, name.length)
    }

}

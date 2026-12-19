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
        return substringText(name, start, name.length)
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

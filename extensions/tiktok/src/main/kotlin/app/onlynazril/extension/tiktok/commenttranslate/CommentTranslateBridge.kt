package app.onlynazril.extension.tiktok.commenttranslate

import java.lang.Boolean as JavaBoolean
import java.util.List as JavaList

import app.onlynazril.extension.tiktok.internal.Debug
import app.onlynazril.extension.tiktok.internal.Reflect
import app.onlynazril.extension.tiktok.settings.CommentTranslateSettings

/** Hooks for the always-auto-translate-comments patch. */
object CommentTranslateBridge {
    @Volatile
    private var batchOwner: String? = null

    @Volatile
    private var batchName: String? = null

    @JvmStatic
    fun configure(owner: String?, name: String?) {
        if (owner != null && owner.length > 0) batchOwner = owner
        if (name != null && name.length > 0) batchName = name
        Debug.print("comment translate: configured " + owner + "->" + name)
    }

    @JvmStatic
    fun isEnabled(): Boolean = CommentTranslateSettings.isEnabled()

    @JvmStatic
    fun translateLoadedComments(response: Any?) {
        if (!isEnabled() || response == null) return
        val owner = batchOwner ?: return
        val name = batchName ?: return
        try {
            val items = Reflect.property(response, "getItems", "items")
            if (items !is JavaList<*> || items.size == 0) return
            Debug.print("comment translate: loaded items=" + items.size)
            val binaryName = descriptorToBinary(owner)
            val batchClass = Class.forName(binaryName)
            val methods = batchClass.declaredMethods
            var index = 0
            while (index < methods.size) {
                val method = methods[index]
                index++
                if (!name.equals(method.name)) continue
                val params = method.parameterTypes
                if (params.size != 3) continue
                if (!JavaList::class.java.isAssignableFrom(params[0])) continue
                method.isAccessible = true
                method.invoke(null, items, null, JavaBoolean.FALSE)
                Debug.print("comment translate: batch sent items=" + items.size)
                return
            }
        } catch (t: Throwable) {
            // A renamed member leaves TikTok's own comment list untouched.
            Debug.warn("comment translate failed", t)
        }
    }

    private fun descriptorToBinary(descriptor: String): String {
        var start = 0
        var end = descriptor.length
        if (end > 0 && descriptor[0] == 'L') start = 1
        if (end > start && descriptor[end - 1] == ';') end--
        val out = StringBuilder(end - start)
        var index = start
        while (index < end) {
            val ch = descriptor[index]
            out.append(if (ch == '/') '.' else ch)
            index++
        }
        val text: String = out.toString()
        return text
    }
}

package app.onlynazril.extension.tiktok.ttm

import java.lang.reflect.Method

import app.onlynazril.extension.tiktok.internal.Reflect

/** Guards TTM feature writes from null strings that abort the native container. */
object TtmGuard {
    @Volatile
    private var putStringMethod: Method? = null

    @JvmStatic
    fun putString(address: Long, key: String?, type: Int, value: String?): Boolean {
        if (key == null || value == null) return false
        try {
            var method = putStringMethod
            if (method == null) {
                val container = Reflect.findClass(
                    "com.tiktok.ttm.ttmparam.container.TTMContainer",
                )
                method = Reflect.declaredMethod(
                    container,
                    "ttmNativePutString",
                    Long::class.javaPrimitiveType!!,
                    String::class.java,
                    Int::class.javaPrimitiveType!!,
                    String::class.java,
                ) ?: return false
                putStringMethod = method
            }
            val result = method.invoke(
                null,
                address,
                key,
                type,
                value,
            )
            return result is Boolean && result
        } catch (_: Throwable) {
            return false
        }
    }
}

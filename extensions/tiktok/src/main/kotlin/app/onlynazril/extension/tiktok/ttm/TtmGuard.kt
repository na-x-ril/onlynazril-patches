package app.onlynazril.extension.tiktok.ttm

import java.lang.Integer as JavaInteger
import java.lang.Long as JavaLong
import java.lang.reflect.Method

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
                val container = Class.forName(
                    "com.tiktok.ttm.ttmparam.container.TTMContainer",
                )
                method = container.getDeclaredMethod(
                    "ttmNativePutString",
                    JavaLong.TYPE,
                    String::class.java,
                    JavaInteger.TYPE,
                    String::class.java,
                )
                method.isAccessible = true
                putStringMethod = method
            }
            val result = method.invoke(
                null,
                JavaLong.valueOf(address),
                key,
                JavaInteger.valueOf(type),
                value,
            )
            return result is Boolean && result
        } catch (_: Throwable) {
            return false
        }
    }
}

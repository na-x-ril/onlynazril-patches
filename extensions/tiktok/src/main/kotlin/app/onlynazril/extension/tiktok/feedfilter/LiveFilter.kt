@file:Suppress("PLATFORM_CLASS_MAPPED_TO_KOTLIN")

package app.onlynazril.extension.tiktok.feedfilter

import java.lang.Boolean as JavaBoolean
import java.lang.reflect.Method
import java.util.concurrent.locks.ReentrantLock

/**
 * LIVE videos, rooms and their entry item.
 *
 * The signal is the app's own AwemeSaaSExtKt.isLive(Aweme), a real-named helper. It is resolved
 * once and then invoked reflectively, because the extension is compiled without the app classes.
 * A build that loses the helper simply stops matching instead of removing anything else.
 *
 * Stateless, so the process shares one instance. The resolution is guarded so a miss is remembered
 * as well as a hit: a build without the helper must not pay a Class.forName per item.
 */
object LiveFilter : IFilter {
    private val LOCK = ReentrantLock()

    @Volatile
    private var isLive: Method? = null

    @Volatile
    private var resolved = false

    override fun shouldRemove(item: Any?): Boolean {
        if (item == null) return false
        val method = method() ?: return false
        try {
            return JavaBoolean.TRUE.equals(method.invoke(null, item))
        } catch (_: Throwable) {
            return false
        }
    }

    private fun method(): Method? {
        if (resolved) return isLive
        LOCK.lock()
        try {
            if (resolved) return isLive
            resolved = true
            try {
                val type = Class.forName("com.ss.android.ugc.aweme.feed.model.AwemeSaaSExtKt")
                val methods = type.getDeclaredMethods()
                var index = 0
                while (index < methods.size) {
                    val candidate = methods[index]
                    if (candidate.getName().equals("isLive")
                        && candidate.getParameterCount() == 1
                    ) {
                        candidate.setAccessible(true)
                        isLive = candidate
                        break
                    }
                    index++
                }
            } catch (_: Throwable) {
                // No helper on this build: the filter stays inert.
            }
            return isLive
        } finally {
            LOCK.unlock()
        }
    }

    override fun reason(item: Any?): String = "live"
}

@file:Suppress("PLATFORM_CLASS_MAPPED_TO_KOTLIN")

package app.onlynazril.extension.tiktok.internal

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper

/** The Activity behind a view's context, when the chain leads to one. */
object Activities {
    @JvmStatic
    fun of(context: Context?): Activity? {
        var current: Context? = context
        var index = 0
        while (index < 10) {
            val candidate = current
            if (candidate !is ContextWrapper) break
            if (candidate is Activity) return candidate
            val base = candidate.baseContext
            if (base == null || base === candidate) break
            current = base
            index++
        }
        val last = current
        return if (last is Activity) last else null
    }
}

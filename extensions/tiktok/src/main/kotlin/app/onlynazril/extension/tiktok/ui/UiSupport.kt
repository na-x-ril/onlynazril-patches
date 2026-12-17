@file:Suppress("PLATFORM_CLASS_MAPPED_TO_KOTLIN")

package app.onlynazril.extension.tiktok.ui

import android.app.Dialog

import java.lang.Long as JavaLong

internal fun trimText(value: String): String {
    var start = 0
    var end = value.length
    while (start < end && value[start] <= ' ') start++
    while (end > start && value[end - 1] <= ' ') end--
    if (start == 0 && end == value.length) return value
    val out = StringBuilder(end - start)
    var index = start
    while (index < end) {
        out.append(value[index])
        index++
    }
    return out.toString()
}

internal fun lowerAsciiText(value: String): String {
    val out = StringBuilder(value.length)
    var index = 0
    while (index < value.length) {
        var ch = value[index]
        if (ch >= 'A' && ch <= 'Z') ch = (ch.toInt() + 32).toChar()
        out.append(ch)
        index++
    }
    return out.toString()
}

internal fun dismissAction(dialog: Dialog): Runnable {
    return object : Runnable {
        override fun run() {
            dialog.dismiss()
        }
    }
}

internal fun longText(value: Long): String = JavaLong.toString(value)

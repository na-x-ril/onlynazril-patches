@file:Suppress("PLATFORM_CLASS_MAPPED_TO_KOTLIN")

package app.onlynazril.extension.tiktok.ui.support

import android.app.Dialog
import android.widget.ListView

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
        if (ch >= 'A' && ch <= 'Z') ch = (ch.code + 32).toChar()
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

/** Saved list row handed from the shell; the page consumes it once real rows exist. */
internal class PendingListScroll(val position: Int, val offset: Int)

internal fun rememberPendingListScroll(list: ListView, position: Int, offset: Int) {
    if (position > 0 || offset != 0) list.setTag(PendingListScroll(position, offset))
}

internal fun restorePendingListScroll(list: ListView): Boolean {
    val tag = list.getTag()
    if (tag !is PendingListScroll) return false
    list.setTag(null)
    val position = tag.position
    val offset = tag.offset
    // Apply after the current attach/layout pass so a freshly bound adapter cannot lose it.
    list.post(object : Runnable {
        override fun run() {
            list.setSelectionFromTop(position, offset)
        }
    })
    return true
}

internal fun longText(value: Long): String = JavaLong.toString(value)

internal fun upperAsciiText(value: String): String {
    val out = StringBuilder(value.length)
    var index = 0
    while (index < value.length) {
        var ch = value[index]
        if (ch >= 'a' && ch <= 'z') ch = (ch.code - 32).toChar()
        out.append(ch)
        index++
    }
    return out.toString()
}

internal fun replaceChar(value: String, from: Char, to: Char): String {
    val out = StringBuilder(value.length)
    var index = 0
    while (index < value.length) {
        val ch = value[index]
        out.append(if (ch == from) to else ch)
        index++
    }
    return out.toString()
}

internal fun containsText(value: String, needle: String): Boolean {
    if (needle.length == 0) return true
    if (needle.length > value.length) return false
    var index = 0
    while (index + needle.length <= value.length) {
        var offset = 0
        while (offset < needle.length && value[index + offset] == needle[offset]) offset++
        if (offset == needle.length) return true
        index++
    }
    return false
}

internal fun compareIgnoreCaseText(left: String, right: String): Int {
    var leftIndex = 0
    var rightIndex = 0
    while (leftIndex < left.length && rightIndex < right.length) {
        var leftChar = left[leftIndex]
        var rightChar = right[rightIndex]
        if (leftChar >= 'A' && leftChar <= 'Z') leftChar = (leftChar.code + 32).toChar()
        if (rightChar >= 'A' && rightChar <= 'Z') rightChar = (rightChar.code + 32).toChar()
        if (leftChar != rightChar) return if (leftChar < rightChar) -1 else 1
        leftIndex++
        rightIndex++
    }
    if (leftIndex < left.length) return 1
    if (rightIndex < right.length) return -1
    return 0
}

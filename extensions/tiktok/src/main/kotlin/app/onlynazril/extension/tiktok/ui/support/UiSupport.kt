package app.onlynazril.extension.tiktok.ui.support

import android.app.Dialog
import android.widget.ListView

internal fun dismissAction(dialog: Dialog): () -> Unit = { dialog.dismiss() }

/** Saved list row handed from the shell; the page consumes it once real rows exist. */
internal data class PendingListScroll(val position: Int, val offset: Int)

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
    list.post { list.setSelectionFromTop(position, offset) }
    return true
}

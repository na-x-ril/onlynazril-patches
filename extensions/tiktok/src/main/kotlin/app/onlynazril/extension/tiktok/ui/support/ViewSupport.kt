package app.onlynazril.extension.tiktok.ui.support

import android.view.View

import app.onlynazril.extension.tiktok.ui.theme.dp

internal fun View.onClick(action: () -> Unit) {
    setOnClickListener { action() }
}

internal fun View.onLongClick(action: () -> Boolean) {
    setOnLongClickListener { action() }
}

internal fun View.setPaddingDp(left: Int, top: Int, right: Int, bottom: Int) {
    setPadding(context.dp(left), context.dp(top), context.dp(right), context.dp(bottom))
}

internal fun View.setPaddingDp(horizontal: Int, vertical: Int) {
    setPaddingDp(horizontal, vertical, horizontal, vertical)
}

internal fun View.setPaddingDp(all: Int) {
    setPaddingDp(all, all, all, all)
}

internal fun View.setPaddingDp(left: Float, top: Float, right: Float, bottom: Float) {
    setPadding(context.dp(left), context.dp(top), context.dp(right), context.dp(bottom))
}

internal fun View.setPaddingDp(horizontal: Float, vertical: Float) {
    setPaddingDp(horizontal, vertical, horizontal, vertical)
}

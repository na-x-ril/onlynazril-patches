@file:Suppress("PLATFORM_CLASS_MAPPED_TO_KOTLIN")

package app.onlynazril.extension.tiktok.ui.pages.support

import android.view.View

import app.onlynazril.extension.tiktok.ui.components.RowView
import app.onlynazril.extension.tiktok.ui.components.ToggleView

/** Binds a toggle only when its value actually changed. */
internal class ToggleSlot(private val toggle: ToggleView) {
    private var bound = false
    private var current = false

    fun bind(next: Boolean) {
        if (bound && current == next) return
        toggle.setChecked(next)
        current = next
        bound = true
    }
}

/** Binds a row's enabled state only when it actually changed. */
internal class RowEnabledSlot(private val row: RowView) {
    private var bound = false
    private var current = false

    fun bind(enabled: Boolean) {
        if (bound && current == enabled) return
        row.setRowEnabled(enabled)
        current = enabled
        bound = true
    }
}

/** Binds a view's visibility only when it actually changed. */
internal class VisibilitySlot(private val view: View) {
    private var bound = false
    private var visible = false

    fun bind(show: Boolean) {
        if (bound && visible == show) return
        view.setVisibility(if (show) View.VISIBLE else View.GONE)
        visible = show
        bound = true
    }
}

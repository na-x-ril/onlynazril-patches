@file:Suppress("PLATFORM_CLASS_MAPPED_TO_KOTLIN")

package app.onlynazril.extension.tiktok.ui.pages.content

internal fun fontRowSummary(name: String, selected: String?): String? {
    if (selected != null && selected.equals(name)) return "In use"
    return null
}

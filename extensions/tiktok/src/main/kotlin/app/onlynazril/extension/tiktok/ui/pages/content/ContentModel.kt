package app.onlynazril.extension.tiktok.ui.pages.content

internal fun fontRowSummary(name: String, selected: String?): String? {
    if (selected != null && selected == name) return "In use"
    return null
}

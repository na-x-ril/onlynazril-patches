package app.onlynazril.extension.tiktok.ui.pages.content

/** Immutable snapshot the Content & appearance page renders; the controller owns all transitions. */
internal data class ContentUiState(
    val commentCopy: Boolean,
    val commentTranslate: Boolean,
    val profileBackground: Boolean,
    val fontEnabled: Boolean,
    val fontNames: List<String>,
    val selectedFont: String?,
)

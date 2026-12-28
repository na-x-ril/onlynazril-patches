@file:Suppress("PLATFORM_CLASS_MAPPED_TO_KOTLIN")

package app.onlynazril.extension.tiktok.ui.pages.content

/** Immutable snapshot the Content & appearance page renders; the controller owns all transitions. */
internal class ContentUiState(
    val commentCopy: Boolean,
    val commentTranslate: Boolean,
    val profileBackground: Boolean,
    val fontEnabled: Boolean,
    val fontNames: List<String>,
    val selectedFont: String?,
)

@file:Suppress("PLATFORM_CLASS_MAPPED_TO_KOTLIN")

package app.onlynazril.extension.tiktok.ui.pages.privacy

/** Immutable snapshot the Privacy page renders; the controller owns all transitions. */
internal class PrivacyUiState(
    val captchaHidden: Boolean,
    val contactsPopupRemoved: Boolean,
)

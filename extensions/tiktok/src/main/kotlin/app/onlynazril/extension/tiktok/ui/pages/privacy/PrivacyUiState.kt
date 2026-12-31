package app.onlynazril.extension.tiktok.ui.pages.privacy

/** Immutable snapshot the Privacy page renders; the controller owns all transitions. */
internal data class PrivacyUiState(
    val captchaHidden: Boolean,
    val contactsPopupRemoved: Boolean,
)

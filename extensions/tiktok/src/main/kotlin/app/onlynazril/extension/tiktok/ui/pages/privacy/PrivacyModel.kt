package app.onlynazril.extension.tiktok.ui.pages.privacy

internal fun privacyUiState(
    captchaHidden: Boolean,
    contactsPopupRemoved: Boolean,
): PrivacyUiState {
    return PrivacyUiState(captchaHidden, contactsPopupRemoved)
}

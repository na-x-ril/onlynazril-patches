@file:Suppress("PLATFORM_CLASS_MAPPED_TO_KOTLIN")

package app.onlynazril.extension.tiktok.ui.pages.privacy

internal fun privacyUiState(
    captchaHidden: Boolean,
    contactsPopupRemoved: Boolean,
): PrivacyUiState {
    return PrivacyUiState(captchaHidden, contactsPopupRemoved)
}

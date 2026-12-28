@file:Suppress("PLATFORM_CLASS_MAPPED_TO_KOTLIN")

package app.onlynazril.extension.tiktok.ui.pages.privacy

import android.content.Context

import app.onlynazril.extension.tiktok.settings.CaptchaSettings
import app.onlynazril.extension.tiktok.settings.ContactsSettings
import app.onlynazril.extension.tiktok.ui.pages.support.StateController

internal interface PrivacyEvents {
    fun onCaptchaChanged(checked: Boolean)
    fun onContactsChanged(checked: Boolean)
}

/** Owns the Privacy page's settings reads and writes. */
internal class PrivacyController(context: Context) :
    StateController<PrivacyUiState>(context),
    PrivacyEvents {

    override fun onCaptchaChanged(checked: Boolean) {
        if (closing) return
        CaptchaSettings.setEnabled(context, checked)
        publish(readState())
    }

    override fun onContactsChanged(checked: Boolean) {
        if (closing) return
        ContactsSettings.setEnabled(context, checked)
        publish(readState())
    }

    override fun readState(): PrivacyUiState {
        return privacyUiState(
            CaptchaSettings.isEnabled(context),
            ContactsSettings.isEnabled(context),
        )
    }
}

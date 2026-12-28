@file:Suppress("PLATFORM_CLASS_MAPPED_TO_KOTLIN")

package app.onlynazril.extension.tiktok.ui.pages.privacy

import android.content.Context
import android.widget.LinearLayout

import app.onlynazril.extension.tiktok.ui.components.RowView
import app.onlynazril.extension.tiktok.ui.components.SectionHeader
import app.onlynazril.extension.tiktok.ui.components.SettingRow
import app.onlynazril.extension.tiktok.ui.components.ToggleView
import app.onlynazril.extension.tiktok.ui.pages.support.StateSink
import app.onlynazril.extension.tiktok.ui.pages.support.ToggleSlot

/** Renders [PrivacyUiState] into the Privacy page rows; it never reads settings or runs actions. */
internal class PrivacyPageView(
    private val context: Context,
    private val content: LinearLayout,
) : StateSink<PrivacyUiState> {
    private var events: PrivacyEvents? = null
    private var captchaSlot: ToggleSlot? = null
    private var contactsSlot: ToggleSlot? = null

    fun build(listener: PrivacyEvents) {
        if (events != null) return
        events = listener
        content.addView(SectionHeader.create(context, "Captcha"))
        val captcha = SettingRow.toggle(
            context,
            false,
            object : ToggleView.OnCheckedChangeListener {
                override fun onCheckedChanged(checked: Boolean) {
                    val current = events
                    if (current != null) current.onCaptchaChanged(checked)
                }
            },
        )
        captchaSlot = ToggleSlot(captcha)
        content.addView(
            RowView(
                context,
                "Hide CAPTCHA popups",
                "Skip the risk-control puzzle while browsing. Account verification (login, SMS, "
                    + "two-factor) is never hidden.",
                captcha,
            ),
        )

        content.addView(SectionHeader.create(context, "Contacts"))
        val contacts = SettingRow.toggle(
            context,
            false,
            object : ToggleView.OnCheckedChangeListener {
                override fun onCheckedChanged(checked: Boolean) {
                    val current = events
                    if (current != null) current.onContactsChanged(checked)
                }
            },
        )
        contactsSlot = ToggleSlot(contacts)
        content.addView(
            RowView(
                context,
                "Remove contacts access popup",
                "Stops the contacts access and Facebook friends/email prompts.",
                contacts,
            ),
        )
    }

    override fun render(state: PrivacyUiState) {
        val captcha = captchaSlot
        if (captcha != null) captcha.bind(state.captchaHidden)
        val contacts = contactsSlot
        if (contacts != null) contacts.bind(state.contactsPopupRemoved)
    }
}

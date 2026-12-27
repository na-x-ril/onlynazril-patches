package app.onlynazril.patches.tiktok.account

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.util.getReference
import app.morphe.patcher.util.returnEarly
import app.onlynazril.patches.shared.Constants.COMPATIBILITY_TIKTOK
import com.android.tools.smali.dexlib2.iface.reference.FieldReference

private const val PATCH = "Skip passkey"

private const val PASSKEY_POPUP_HELPER =
    "Lcom/ss/android/ugc/aweme/account/popup/popuphelper/PasskeyPopUpHelper;"
private const val LOGIN_METHODS_SERVICE =
    "Lcom/ss/android/ugc/aweme/account/login/config/AccountLoginMethodsService;"
private const val LOGIN_METHODS = "Lcom/ss/android/ugc/aweme/account/login/config/LoginMethods;"

/** The one `() -> boolean` gate that decides whether the passkey popup may be shown. */
private val PasskeyPopupFingerprint = Fingerprint(
    definingClass = PASSKEY_POPUP_HELPER,
    returnType = "Z",
    parameters = emptyList(),
)

/** The login-method config getter that reads `LoginMethods.passkey`. */
private val PasskeyLoginMethodFingerprint = Fingerprint(
    definingClass = LOGIN_METHODS_SERVICE,
    returnType = "Z",
    parameters = emptyList(),
    custom = { method, _ ->
        method.implementation?.instructions?.any { instruction ->
            val field = instruction.getReference<FieldReference>() ?: return@any false
            field.definingClass == LOGIN_METHODS && field.name == "passkey"
        } == true
    },
)

/**
 * Disables TikTok's passkey login method and skips the passkey setup popup.
 *
 * We only hit this service and the popup helper at the points that depend on the host's passkey
 * feature config; returning false leaves ordinary password, SMS and Google/Facebook login intact.
 */
@Suppress("unused")
val tiktokSkipPasskeyPatch = bytecodePatch(
    name = PATCH,
    description = "Skips TikTok's passkey login option and passkey setup popup.",
    default = true,
) {
    compatibleWith(COMPATIBILITY_TIKTOK)

    execute {
        PasskeyLoginMethodFingerprint.method.returnEarly(false)
        PasskeyPopupFingerprint.method.returnEarly(false)
    }
}

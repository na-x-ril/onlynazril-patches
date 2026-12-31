package app.onlynazril.patches.tiktok.account

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.util.findMutableMethodOf
import app.morphe.patcher.util.returnEarly
import app.onlynazril.patches.shared.Constants.COMPATIBILITY_TIKTOK

private const val PATCH = "Fix login"

private const val GOOGLE_AUTH = "Lcom/bytedance/lobby/google/GoogleAuth;"
private const val FACEBOOK_REQUEST = "Lcom/facebook/login/LoginClient\$Request;"
private const val FACEBOOK_BEHAVIOR_FIELD = "loginBehavior"
private const val FACEBOOK_APP_AUTH = "allowsKatanaAuth"
private const val FACEBOOK_TOKEN_AUTH = "allowsGetTokenAuth"

/**
 * Makes Google and Facebook sign-in work in the patched app.
 *
 * Google Play services and the Facebook app both verify TikTok's signing certificate and refuse
 * the patched APK. Marking the native Google provider unavailable and the native Facebook app
 * auth handlers unavailable makes both flows fall back to the browser/WebView, which does not
 * check the app certificate.
 */
private val GoogleAuthAvailableFingerprint = Fingerprint(
    definingClass = GOOGLE_AUTH,
    name = "isAvailable",
    returnType = "Z",
    parameters = emptyList(),
)

@Suppress("unused")
val tiktokFixLoginPatch = bytecodePatch(
    name = PATCH,
    description = "Makes signing in with Google and Facebook work in the patched app.",
    default = true,
) {
    compatibleWith(COMPATIBILITY_TIKTOK)

    execute {
        GoogleAuthAvailableFingerprint.method.returnEarly(false)

        val request = classDefByOrNull(FACEBOOK_REQUEST)
            ?: throw PatchException("$PATCH: the Facebook login request class was not found.")
        val field = request.fields.firstOrNull { it.name == FACEBOOK_BEHAVIOR_FIELD }
            ?: throw PatchException("$PATCH: the Facebook login behavior field was not found.")
        val behavior = classDefByOrNull(field.type)
            ?: throw PatchException("$PATCH: the Facebook login behavior class was not found.")
        val mutable = mutableClassDefBy(behavior.type)
        var hooked = 0
        for (name in listOf(FACEBOOK_APP_AUTH, FACEBOOK_TOKEN_AUTH)) {
            val target = behavior.methods.firstOrNull { method ->
                method.name == name &&
                    method.returnType == "Z" &&
                    method.parameterTypes.isEmpty() &&
                    method.implementation != null
            } ?: throw PatchException("$PATCH: Facebook login behavior $name was not found.")
            mutable.findMutableMethodOf(target).returnEarly(false)
            hooked++
        }
        if (hooked != 2) {
            throw PatchException("$PATCH: expected two Facebook login behavior hooks, got $hooked.")
        }
    }
}

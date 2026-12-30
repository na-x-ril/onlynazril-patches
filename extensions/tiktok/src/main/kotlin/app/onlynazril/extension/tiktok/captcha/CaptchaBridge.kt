package app.onlynazril.extension.tiktok.captcha

import android.app.Activity
import android.content.Intent

import org.json.JSONObject


import app.onlynazril.extension.tiktok.internal.Debug
import app.onlynazril.extension.tiktok.internal.Reflect
import app.onlynazril.extension.tiktok.settings.CaptchaSettings

/**
 * The captcha patch's decision: may this risk-control puzzle be hidden?
 *
 * The patch guards every entry point that asks TikTok to show a puzzle and asks here first. The
 * answer is false, so the puzzle shows, in three cases: the switch is off; the host is an account
 * screen or the risk info names a verification scene; or there is no activity to judge. Everything
 * else is hidden.
 *
 * The account test is deliberately broad. Login, SMS and two-factor flows run inside
 * com.ss.android.ugc.aweme.account.* activities or carry login/passport/sms/twice_verify in their
 * route or risk info, and hiding one of those would strand the account, so they are always shown
 * even while the switch is on.
 *
 * A puzzle the server raised over a like, a follow or a comment is hidden like any other, which is
 * the feature and its one cost: that single action does not complete. Every branch is reported, so a
 * puzzle that still appears says which rule kept it.
 */
object CaptchaBridge {
    private const val LOG_CAP = 12
    private const val ACCOUNT_ACTIVITY_PREFIX = "com.ss.android.ugc.aweme.account."

    private var logged = 0

    /** The sec entry point and the LIVE host's copy of it. */
    @JvmStatic
    fun shouldHideCaptchaPopup(activity: Activity?, riskInfo: String?): Boolean =
        decide("risk " + shortOf(riskInfo), activity, riskInfo)

    /** The older entry point, which carries only the server's error code. */
    @JvmStatic
    fun shouldHideLegacyCaptchaPopup(activity: Activity?, errorCode: Int): Boolean =
        decide("error " + errorCode, activity, null)

    /**
     * The Turing (oecverify) dialog. May it be hidden?
     *
     * When it may, the callback is told the SDK's own "the dialog was closed" answer (code 3), so
     * the caller's flow learns the verification did not complete instead of waiting for a dialog
     * that will never be shown.
     */
    @JvmStatic
    fun shouldHideTuringPopup(activity: Activity?, callback: Any?): Boolean {
        if (activity == null) {
            report("showing turing: no activity")
            return false
        }
        if (!decide("turing at " + activity.javaClass.name, activity, turingRiskInfo())) {
            return false
        }
        dismissTuring(callback)
        return true
    }

    /** Tells the SDK's callback the dialog was closed. The method name is kept on every build. */
    private fun dismissTuring(callback: Any?) {
        if (callback == null) return
        try {
            val method = Reflect.declaredMethod(
                callback.javaClass,
                "onFail",
                Int::class.javaPrimitiveType!!,
                JSONObject::class.java,
            ) ?: return
            method.invoke(callback, 3, null)
        } catch (t: Throwable) {
            report("turing: dismissing failed (" + t + ")")
        }
    }

    /** The SDK's own risk info, read without a compile-time dependency on it. */
    private fun turingRiskInfo(): String? {
        try {
            val turing = Reflect.findClass("com.tts.oecverify.BdTuring") ?: return null
            val getInstance = Reflect.method(turing, "getInstance") ?: return null
            val instance = getInstance.invoke(null) ?: return null
            val getConfig = Reflect.method(instance.javaClass, "getConfig") ?: return null
            val config = getConfig.invoke(instance) ?: return null
            val getRisk = Reflect.method(config.javaClass, "getRiskInfo") ?: return null
            val risk = getRisk.invoke(config)
            return if (risk is String) risk else null
        } catch (_: Throwable) {
            return null
        }
    }

    private fun decide(checkId: String, activity: Activity?, detail: String?): Boolean {
        if (!CaptchaSettings.isEnabled()) {
            report("showing " + checkId + ": the switch is off")
            return false
        }
        if (isAccountVerification(activity, detail)) {
            report("showing " + checkId + ": account verification")
            return false
        }
        report("hiding " + checkId)
        return true
    }

    private fun isAccountVerification(activity: Activity?, detail: String?): Boolean {
        if (activity != null
            && activity.javaClass.name.startsWith(ACCOUNT_ACTIVITY_PREFIX)
        ) {
            return true
        }
        val intent: Intent? = if (activity == null) null else activity.intent
        val route: String? = if (intent == null) null else intent.dataString
        return isAccountRoute(route) || isAccountRoute(detail)
    }

    /** The markers a login, passport, SMS or two-factor flow carries in a route or a risk info. */
    private fun isAccountRoute(value: String?): Boolean {
        if (value == null) return false
        val normalized = value.lowercase()
        return normalized == "login"
            || normalized == "passport"
            || normalized == "sms"
            || normalized == "twice_verify"
            || normalized.contains("/passport/")
            || normalized.contains("/login/")
            || normalized.contains("\"passport\"")
            || normalized.contains("\"login\"")
    }



    /** A short, loggable name for a risk info blob, which can be long JSON. */
    private fun shortOf(riskInfo: String?): String {
        if (riskInfo == null || riskInfo.length == 0) return "unknown"
        val out = StringBuilder(riskInfo.length)
        var index = 0
        while (index < riskInfo.length) {
            val ch = riskInfo[index]
            out.append(if (ch == '\n' || ch == '\r') ' ' else ch)
            index++
        }
        val single = out.toString().trim { it <= ' ' }
        if (single.length > 60) return single.substring(0, 60)
        return single
    }




    private fun report(message: String) {
        if (logged++ < LOG_CAP) Debug.print("captcha: " + message + Debug.by(4))
    }
}

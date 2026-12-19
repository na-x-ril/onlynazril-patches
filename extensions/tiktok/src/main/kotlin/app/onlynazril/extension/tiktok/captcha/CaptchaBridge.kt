@file:Suppress("PLATFORM_CLASS_MAPPED_TO_KOTLIN")

package app.onlynazril.extension.tiktok.captcha

import android.app.Activity
import android.content.Intent

import org.json.JSONObject

import java.lang.Integer as JavaInteger
import java.util.Locale

import app.onlynazril.extension.tiktok.internal.Debug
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
            val type = Class.forName("org.json.JSONObject")
            callback.javaClass.getMethod("onFail", JavaInteger.TYPE, type)
                .invoke(callback, JavaInteger.valueOf(3), null)
        } catch (t: Throwable) {
            report("turing: dismissing failed (" + t + ")")
        }
    }

    /** The SDK's own risk info, read without a compile-time dependency on it. */
    private fun turingRiskInfo(): String? {
        try {
            val turing = Class.forName("com.tts.oecverify.BdTuring")
            val instance = turing.getMethod("getInstance").invoke(null) ?: return null
            val config = instance.javaClass.getMethod("getConfig").invoke(instance) ?: return null
            val risk = config.javaClass.getMethod("getRiskInfo").invoke(config)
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
            && startsWithText(activity.javaClass.name, ACCOUNT_ACTIVITY_PREFIX)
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
        val normalized = lowerAscii(value)
        return normalized.equals("login")
            || normalized.equals("passport")
            || normalized.equals("sms")
            || normalized.equals("twice_verify")
            || containsText(normalized, "/passport/")
            || containsText(normalized, "/login/")
            || containsText(normalized, "\"passport\"")
            || containsText(normalized, "\"login\"")
    }

    private fun startsWithText(value: String, prefix: String): Boolean {
        if (prefix.length > value.length) return false
        var index = 0
        while (index < prefix.length) {
            if (value[index] != prefix[index]) return false
            index++
        }
        return true
    }

    private fun containsText(value: String, needle: String): Boolean {
        if (needle.length == 0) return true
        if (needle.length > value.length) return false
        var start = 0
        while (start <= value.length - needle.length) {
            var index = 0
            while (index < needle.length && value[start + index] == needle[index]) index++
            if (index == needle.length) return true
            start++
        }
        return false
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
        val single = trimAscii(out.toString())
        if (single.length > 60) return slice(single, 0, 60)
        return single
    }

    private fun lowerAscii(value: String): String {
        val out = StringBuilder(value.length)
        var index = 0
        while (index < value.length) {
            val ch = value[index]
            out.append(if (ch >= 'A' && ch <= 'Z') (ch.code + 32).toChar() else ch)
            index++
        }
        val text: String? = out.toString()
        return text ?: value
    }

    private fun trimAscii(value: String): String {
        var start = 0
        var end = value.length
        while (start < end && value[start] <= ' ') start++
        while (end > start && value[end - 1] <= ' ') end--
        if (start == 0 && end == value.length) return value
        return slice(value, start, end)
    }

    private fun slice(value: String, start: Int, end: Int): String {
        val out = StringBuilder(end - start)
        var index = start
        while (index < end) {
            out.append(value[index])
            index++
        }
        val text: String? = out.toString()
        return text ?: ""
    }

    private fun report(message: String) {
        if (logged++ < LOG_CAP) Debug.print("captcha: " + message + Debug.by(4))
    }
}

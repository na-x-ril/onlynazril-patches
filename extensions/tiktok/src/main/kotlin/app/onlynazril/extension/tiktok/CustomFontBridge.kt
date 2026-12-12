@file:JvmName("CustomFontBridge")
@file:Suppress("PLATFORM_CLASS_MAPPED_TO_KOTLIN")

package app.onlynazril.extension.tiktok

import android.app.Activity
import android.content.Intent
import android.graphics.Typeface
import android.net.Uri
import android.util.Base64
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView

import app.onlynazril.extension.tiktok.internal.Debug
import app.onlynazril.extension.tiktok.internal.RestartPrompt
import app.onlynazril.extension.tiktok.settings.importFont
import app.onlynazril.extension.tiktok.settings.isBundledFace
import app.onlynazril.extension.tiktok.settings.selectedFile
import app.onlynazril.extension.tiktok.settings.typeface as customFontTypeface

import org.json.JSONObject

import java.io.File
import java.io.FileInputStream
import java.lang.String as JavaString
import java.util.concurrent.locks.ReentrantLock

/**
 * The custom-font patch's hooks.
 *
 * Every engine the app draws text with asks for a face of its own
 * somewhere else: the native factory and the Compose loader are asked
 * for a face outright, Lynx reads the bundled files through the app's
 * asset loader, and a hybrid (H5) page is served font bytes over the
 * WebView client. This class answers each of them with the imported
 * file while the switch says so, and answers nothing otherwise, so the
 * app's own resolution runs as it always did.
 *
 * The factory's callers ask for faces by weight (bold, medium), which
 * one file cannot carry, so a heavier style draws in the file's own
 * face. Nothing here measures text: the app keeps its own metrics, and
 * only the face changes.
 *
 * The picker rides on the foundation activity's onActivityResult, which
 * every activity result in the app passes through. Only the picker's own
 * request code is kept, and only a result that carries a file is
 * imported.
 */
private const val LOG_CAP = 8

/** The picker's request code: high enough that the app's own codes never reach it. */
const val REQUEST_PICK_FONT = 0x4F4E54

private val SCRIPT_LOCK = ReentrantLock()
private var logged = 0
private var pagesLogged = 0
private var cachedScript: String? = null
private var cachedKey: String? = null

/** The face every resolver draws with, or null to keep the app's own. */
fun typeface(): Typeface? = serve()

/**
 * The face for one bundled asset path, or null for anything else.
 *
 * The app's own asset loader is handed every asset font it reads, so the path
 * is checked first: only the faces TikTok bundles are answered, and a Lynx
 * page's or a sticker's own asset font keeps the app's resolution.
 */
fun typefaceFor(path: String?): Typeface? {
    if (!isBundledFace(path)) return null
    return serve()
}

/**
 * A page's font request, answered with the imported file. Any other
 * request answers null, so the app's own WebView client handles it as
 * it always did.
 */
fun webFont(view: WebView?, request: WebResourceRequest?): WebResourceResponse? {
    if (request == null) return null
    val url: Uri? = request.url
    return webFontResponse(url?.toString(), request.requestHeaders)
}

/** The deprecated WebView overload: the request is the URL itself. */
fun webFont(view: WebView?, url: String?): WebResourceResponse? =
    webFontResponse(url, null)

private fun webFontResponse(
    url: String?,
    headers: Map<String?, String?>?,
): WebResourceResponse? {
    try {
        if (!isFontRequest(url, headers)) return null
        val file = selectedFile() ?: return null
        report("customfont: font served to a page")
        return WebResourceResponse(mime(file), "", FileInputStream(file))
    } catch (_: Throwable) {
        return null
    }
}

/**
 * Gives a finished page the imported face.
 *
 * The interceptor only replaces bytes for a font the page already asks for; a hybrid page that
 * never asks for one kept its own fonts. Here the face is carried in as a data URI and applied
 * with a stylesheet, so the page does not have to request anything.
 */
fun onPageFinished(view: WebView?, url: String?) {
    try {
        if (view == null) return
        val file = selectedFile() ?: return
        val script = script(file) ?: return
        view.post(Runnable {
            try {
                view.evaluateJavascript(script, null)
                reportPage("customfont: page font injected")
            } catch (t: Throwable) {
                reportPage("customfont: page injection failed (" + t + ")")
            }
        })
    } catch (t: Throwable) {
        reportPage("customfont: page injection failed (" + t + ")")
    }
}

/** The injection script, rebuilt only when the chosen file changes. */
private fun script(file: File): String? {
    SCRIPT_LOCK.lock()
    try {
        val key = file.absolutePath + "|" + file.lastModified() + "|" + file.length()
        if (key.equals(cachedKey) && cachedScript != null) return cachedScript
        try {
            val bytes = read(file)
            if (bytes == null || bytes.size == 0) return null
            val data = Base64.encodeToString(bytes, Base64.NO_WRAP)
            val source =
                "url(data:" + mime(file) + ";base64," + data + ") format('" + format(file) + "')"
            val css = "@font-face{font-family:'MorpheFont';src:" + source + ";font-display:swap}" +
                "body,p,span,div,a,button,input,textarea,select,li,h1,h2,h3,h4,h5,h6," +
                "label,td,th,strong,em,small{font-family:'MorpheFont',sans-serif!important}"
            val js = "(function(){function go(){" +
                "if(document.getElementById('morphe-font'))return;" +
                "var s=document.createElement('style');s.id='morphe-font';s.textContent=" +
                JSONObject.quote(css) +
                ";(document.head||document.documentElement).appendChild(s);}" +
                "if(document.readyState==='loading'){" +
                "document.addEventListener('DOMContentLoaded',go);}else{go();}})();"
            cachedKey = key
            cachedScript = js
            return js
        } catch (t: Throwable) {
            report("customfont: page font failed (" + t + ")")
            return null
        }
    } finally {
        SCRIPT_LOCK.unlock()
    }
}

private fun read(file: File): ByteArray? {
    val input = FileInputStream(file)
    try {
        val out = ByteArray(file.length().toInt())
        var offset = 0
        while (offset < out.size) {
            val count = input.read(out, offset, out.size - offset)
            if (count < 0) break
            offset += count
        }
        return out
    } finally {
        input.close()
    }
}

private fun mime(file: File): String {
    val name = lowerAscii(file.name)
    if (hasSuffix(name, ".woff2")) return "font/woff2"
    if (hasSuffix(name, ".woff")) return "font/woff"
    if (hasSuffix(name, ".ttf")) return "font/ttf"
    return "font/otf"
}

private fun format(file: File): String {
    val name = lowerAscii(file.name)
    if (hasSuffix(name, ".woff2")) return "woff2"
    if (hasSuffix(name, ".woff")) return "woff"
    if (hasSuffix(name, ".ttf")) return "truetype"
    return "opentype"
}

/**
 * Whether the request is one the app's own font interceptor would answer: a
 * font URL, a font content type, or one of the named font endpoints a page's
 * CSS asks for. Kept to those, so a request that is not a font is never
 * answered here.
 */
private fun isFontRequest(url: String?, headers: Map<String?, String?>?): Boolean {
    if (headers != null) {
        for (header in headers.entries) {
            val key = header.key
            val value = header.value
            if (key == null || value == null) continue
            if (!equalsIgnoreCase("content-type", key)) continue
            if (containsText(lowerAscii(value), "font")) return true
        }
    }
    if (url == null) return false
    val lower = lowerAscii(url)
    return containsText(lower, ".woff") ||
        containsText(lower, ".woff2") ||
        containsText(lower, ".otf") ||
        containsText(lower, "_default_font") ||
        containsText(lower, "tiktokvffont") ||
        containsText(lower, "tiktoksans-vf")
}

/** The imported face, or null while the switch is off or nothing is picked. */
private fun serve(): Typeface? {
    try {
        val font = customFontTypeface() ?: return null
        report("customfont: font served")
        return font
    } catch (t: Throwable) {
        report("customfont: font lookup failed (" + t + ")")
        return null
    }
}

/**
 * The foundation activity's result delivery, hooked at its entry.
 *
 * A picked font is copied into the app's own files before the
 * prompt asks for the restart the already-laid-out text needs;
 * anything else falls through untouched.
 */
fun onActivityResult(
    activity: Activity?,
    requestCode: Int,
    resultCode: Int,
    data: Intent?,
) {
    try {
        if (requestCode != REQUEST_PICK_FONT) return
        if (resultCode != Activity.RESULT_OK || data == null) return
        val uri = data.data ?: return
        val imported = importFont(activity, uri)
        report("customfont: import " + (if (imported) "succeeded" else "failed"))
        if (imported) RestartPrompt.askNow(activity)
    } catch (t: Throwable) {
        report("customfont: import handling failed (" + t + ")")
    }
}

private fun report(message: String) {
    if (logged++ < LOG_CAP) Debug.print(message + Debug.by(4))
}

/**
 * The page injection has its own cap: the face resolvers log first and would otherwise use up
 * the shared one before a page has even finished loading.
 */
private fun reportPage(message: String) {
    if (pagesLogged++ < LOG_CAP) Debug.print(message + Debug.by(4))
}

private fun hasSuffix(value: String, suffix: String): Boolean {
    if (suffix.length > value.length) return false
    val start = value.length - suffix.length
    var index = 0
    while (index < suffix.length) {
        if (value[start + index] != suffix[index]) return false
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

private fun equalsIgnoreCase(a: String?, b: String?): Boolean =
    a != null && b != null && JavaString.CASE_INSENSITIVE_ORDER.compare(a, b) == 0

private fun lowerAscii(value: String): String {
    val out = StringBuilder(value.length)
    var index = 0
    while (index < value.length) {
        val ch = value[index]
        if (ch >= 'A' && ch <= 'Z') {
            out.append((ch.code + 32).toChar())
        } else {
            out.append(ch)
        }
        index++
    }
    val text: String? = out.toString()
    return text ?: value
}

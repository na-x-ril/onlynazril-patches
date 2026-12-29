@file:Suppress("PLATFORM_CLASS_MAPPED_TO_KOTLIN")

package app.onlynazril.extension.tiktok.ui.pages.about

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context

import app.onlynazril.extension.tiktok.feedfilter.FeedFilterStats
import app.onlynazril.extension.tiktok.internal.Debug
import app.onlynazril.extension.tiktok.internal.RestartPrompt
import app.onlynazril.extension.tiktok.playback.ResumePlayback
import app.onlynazril.extension.tiktok.settings.DebugSettings
import app.onlynazril.extension.tiktok.ui.pages.support.StateController
import app.onlynazril.extension.tiktok.ui.support.replaceChar

internal interface AboutEvents {
    fun onVerboseChanged(checked: Boolean)
    fun onDiagnosticsClicked()
    fun onRestartClicked()
}

/**
 * Owns the About page's settings reads/writes and side effects. The view only binds a snapshot
 * and forwards user events here.
 */
internal class AboutController(context: Context) :
    StateController<AboutUiState>(context),
    AboutEvents {

    private var cachedVersionSuffix: String? = null

    override fun onVerboseChanged(checked: Boolean) {
        if (closing) return
        DebugSettings.setVerbose(context, checked)
        Debug.setVerbose(checked)
        publish(readState())
    }

    override fun onDiagnosticsClicked() {
        if (closing) return
        val report = readState().diagnostics
        Debug.print("state: " + replaceChar(report, '\n', ' '))
        copy(report)
    }

    override fun onRestartClicked() {
        if (closing) return
        RestartPrompt.restartNow(context)
    }

    override fun readState(): AboutUiState {
        val sinkFile = Debug.sink()
        return aboutUiState(
            DebugSettings.isVerbose(context),
            versionSuffix(),
            Debug.BUILD,
            FeedFilterStats.summary(),
            ResumePlayback.summary(),
            if (sinkFile == null) null else sinkFile.absolutePath,
        )
    }

    private fun versionSuffix(): String {
        val cached = cachedVersionSuffix
        if (cached != null) return cached
        val version = appVersion(context)
        val suffix = if (version.length == 0) "" else " " + version
        cachedVersionSuffix = suffix
        return suffix
    }

    private fun copy(text: String) {
        val manager = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        if (manager == null) return
        manager.setPrimaryClip(ClipData.newPlainText("Tweaks", text))
    }

    /** "48.0.2" from the installed package, or "" when the name cannot be read. */
    private fun appVersion(context: Context): String {
        try {
            val version = context.getPackageManager()
                .getPackageInfo(context.getPackageName(), 0).versionName
            return if (version == null || version.length == 0) "" else version
        } catch (_: Throwable) {
            return ""
        }
    }
}

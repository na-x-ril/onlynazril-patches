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
import app.onlynazril.extension.tiktok.ui.shell.PageSession
import app.onlynazril.extension.tiktok.ui.support.replaceChar

internal interface AboutEvents {
    fun onVerboseChanged(checked: Boolean)
    fun onDiagnosticsClicked()
    fun onRestartClicked()
}

internal interface AboutStateSink {
    fun render(state: AboutUiState)
}

/**
 * Owns the About page's settings reads/writes and side effects. The view only binds a snapshot
 * and forwards user events here.
 */
internal class AboutController(private val context: Context) : AboutEvents, PageSession {
    private var sink: AboutStateSink? = null

    @Volatile private var closing = false

    fun attach(listener: AboutStateSink) {
        sink = listener
    }

    fun snapshot(): AboutUiState = readState()

    override fun start() {
        if (closing) return
        publish(readState())
    }

    override fun pause() {}

    override fun resume() {
        if (closing) return
        publish(readState())
    }

    override fun close() {
        closing = true
        sink = null
    }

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

    private fun publish(state: AboutUiState) {
        val listener = sink
        if (listener != null) listener.render(state)
    }

    private fun readState(): AboutUiState {
        val sinkFile = Debug.sink()
        return aboutUiState(
            DebugSettings.isVerbose(context),
            appVersionSuffix(context),
            Debug.BUILD,
            FeedFilterStats.summary(),
            ResumePlayback.summary(),
            if (sinkFile == null) null else sinkFile.absolutePath,
        )
    }

    private fun copy(text: String) {
        val manager = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        if (manager == null) return
        manager.setPrimaryClip(ClipData.newPlainText("Tweaks", text))
    }

    /** " 48.0.2" from the installed package, or "" when the name cannot be read. */
    private fun appVersionSuffix(context: Context): String {
        try {
            val version = context.getPackageManager()
                .getPackageInfo(context.getPackageName(), 0).versionName
            return if (version == null || version.length == 0) "" else " " + version
        } catch (_: Throwable) {
            return ""
        }
    }
}

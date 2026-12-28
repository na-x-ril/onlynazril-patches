@file:Suppress("PLATFORM_CLASS_MAPPED_TO_KOTLIN")

package app.onlynazril.extension.tiktok.ui.pages.about

internal fun aboutVersionSummary(versionSuffix: String, build: String): String {
    return "Tweaks for TikTok" + versionSuffix + ". " +
        "The display name is read, never rewritten. Build " + build + "."
}

internal fun aboutDiagnosticsReport(
    build: String,
    feedFilter: String,
    resumePlayback: String,
    logPath: String?,
): String {
    return "Build " + build + "\n" +
        "Feed filter: " + feedFilter + "\n" +
        "Resume playback: " + resumePlayback + "\n" +
        "Log: " + (if (logPath == null) "not written yet" else logPath)
}

internal fun aboutUiState(
    verbose: Boolean,
    versionSuffix: String,
    build: String,
    feedFilter: String,
    resumePlayback: String,
    logPath: String?,
): AboutUiState {
    return AboutUiState(
        verbose,
        aboutVersionSummary(versionSuffix, build),
        aboutDiagnosticsReport(build, feedFilter, resumePlayback, logPath),
    )
}

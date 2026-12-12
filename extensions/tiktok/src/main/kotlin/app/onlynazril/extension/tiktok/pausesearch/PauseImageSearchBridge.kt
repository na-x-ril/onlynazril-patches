package app.onlynazril.extension.tiktok.pausesearch

import app.onlynazril.extension.tiktok.settings.PauseImageSearchSettings

/**
 * The bytecode guard for the pause-panel image-search item and visual search tag.
 */
object PauseImageSearchBridge {
    @JvmStatic
    fun hidden(): Boolean {
        try {
            return PauseImageSearchSettings.isDisabled()
        } catch (_: Throwable) {
            return true
        }
    }
}

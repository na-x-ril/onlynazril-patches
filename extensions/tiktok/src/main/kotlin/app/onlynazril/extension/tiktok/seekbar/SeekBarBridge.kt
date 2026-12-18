package app.onlynazril.extension.tiktok.seekbar

import app.onlynazril.extension.tiktok.internal.Debug
import app.onlynazril.extension.tiktok.internal.Reflect
import app.onlynazril.extension.tiktok.settings.AlwaysShowSeekBarSettings

/** Hooks for the always-show-seekbar patch. */
object SeekBarBridge {
    private const val FLAG_SHOWN = 1
    private const val FIELD_DRAFT_PROGRESS_BAR = "draftProgressBar"
    private const val FIELD_SHOW_PROGRESS_BAR = "showProgressBar"

    @JvmStatic
    fun isEnabled(): Boolean = AlwaysShowSeekBarSettings.isEnabled()

    @JvmStatic
    fun forceFlags(videoControl: Any?) {
        if (videoControl == null || !isEnabled()) return
        try {
            setIntFlag(videoControl, FIELD_DRAFT_PROGRESS_BAR)
            setIntFlag(videoControl, FIELD_SHOW_PROGRESS_BAR)
        } catch (t: Throwable) {
            Debug.warn("seekbar flags failed", t)
        }
    }

    private fun setIntFlag(target: Any, fieldName: String) {
        val field = Reflect.field(target.javaClass, fieldName) ?: return
        field.isAccessible = true
        field.setInt(target, FLAG_SHOWN)
    }
}

package app.onlynazril.extension.tiktok

import app.onlynazril.extension.tiktok.internal.Debug
import app.onlynazril.extension.tiktok.settings.ProfileBgSettings

/**
 * The profile-background patch's hook.
 *
 * The app gates the whole feature (the background component, the image and video pickers, the save
 * endpoint) behind one AB decision held by an obfuscated class that reads
 * profile_bg_in_allow_list. The patch answers that class's gate, so the feature runs the path it
 * already ships with; nothing here builds a UI or fetches anything.
 */
object ProfileBgBridge {
    private const val LOG_CAP = 8

    private var logged = 0

    /** The AB gate the profile page asks: answered while the switch says so. */
    @JvmStatic
    fun forceEnabled(): Boolean {
        try {
            if (ProfileBgSettings.forceOn()) {
                report("profilebg: gate forced on")
                return true
            }
            return false
        } catch (t: Throwable) {
            report("profilebg: gate lookup failed (" + t + ")")
            return false
        }
    }

    private fun report(message: String) {
        if (logged++ < LOG_CAP) Debug.print(message + Debug.by(4))
    }
}

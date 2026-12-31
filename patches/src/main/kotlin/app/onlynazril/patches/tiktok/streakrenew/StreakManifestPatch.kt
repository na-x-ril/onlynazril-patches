package app.onlynazril.patches.tiktok.streakrenew

import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.ResourcePatchContext
import app.morphe.patcher.patch.resourcePatch
import app.morphe.patcher.xml.ResourceXml
import app.morphe.patcher.xml.XmlElement
import app.onlynazril.patches.shared.Constants.COMPATIBILITY_TIKTOK

private const val PATCH = "Daily streak alarm"
private const val RECEIVER =
    "app.onlynazril.extension.tiktok.streakrenew.StreakAlarmReceiver"
private const val FIRE_ACTION =
    "app.onlynazril.extension.tiktok.streakrenew.FIRE"
private val PERMISSIONS = listOf(
    "android.permission.RECEIVE_BOOT_COMPLETED",
    "android.permission.WAKE_LOCK",
    "android.permission.SCHEDULE_EXACT_ALARM",
    "android.permission.USE_EXACT_ALARM",
    "android.permission.REQUEST_IGNORE_BATTERY_OPTIMIZATIONS",
)

/**
 * Registers the daily streak receiver in the manifest, so the exact alarm can fire with the app
 * closed and re-arm after a reboot.
 *
 * The bytecode patch hooks the render and resume; this resource patch only adds the receiver and
 * the boot/time-change actions it listens to. Without it the alarm has no target and the daily
 * send never leaves the process.
 */
@Suppress("unused")
val streakManifestPatch = resourcePatch(
    name = PATCH,
    description = "Registers the receiver that fires the daily streak send at the picked time " +
        "even with TikTok closed, and re-arms it after a reboot. Off by default in Tweaks.",
    default = true,
) {
    compatibleWith(COMPATIBILITY_TIKTOK)

    execute {
        val xmlMethod = ResourcePatchContext::class.java.getMethod(
            "xml\$morphe_patcher",
            String::class.java,
            Boolean::class.javaPrimitiveType,
            String::class.java,
        )
        val manifest = xmlMethod.invoke(this, "AndroidManifest.xml", true, null) as ResourceXml
        try {
            val root = manifest.root
            val application = findApplication(root)
                ?: throw PatchException("$PATCH: the manifest has no application element.")
            ensurePermissions(root, application)
            if (findReceiver(application) != null) return@execute

            application.appendChild("receiver") {
                setAttribute("android:name", RECEIVER)
                setAttribute("android:exported", "false")
                appendChild("intent-filter") {
                    addAction("android.intent.action.BOOT_COMPLETED")
                    addAction("android.intent.action.TIME_CHANGED")
                    addAction("android.intent.action.TIMEZONE_CHANGED")
                    addAction(FIRE_ACTION)
                }
            }
        } finally {
            manifest.close()
        }
    }
}

private fun findApplication(root: XmlElement): XmlElement? {
    for (child in root.children) {
        if (child.tag == "application") return child
    }
    return null
}

private fun ensurePermissions(root: XmlElement, application: XmlElement) {
    var index = 0
    while (index < PERMISSIONS.size) {
        val permission = PERMISSIONS[index]
        index++
        if (hasPermission(root, permission)) continue
        val insertAt = application.index
        root.insertChild(insertAt.coerceAtLeast(0), "uses-permission") {
            setAttribute("android:name", permission)
        }
    }
}

private fun hasPermission(root: XmlElement, permission: String): Boolean {
    for (child in root.children) {
        if (child.tag == "uses-permission" &&
            child.attribute("android:name") == permission
        ) {
            return true
        }
    }
    return false
}

private fun findReceiver(application: XmlElement): XmlElement? {
    for (child in application.children) {
        if (child.tag == "receiver" &&
            child.attribute("android:name") == RECEIVER
        ) {
            return child
        }
    }
    return null
}

private fun XmlElement.addAction(action: String) {
    appendChild("action") {
        setAttribute("android:name", action)
    }
}

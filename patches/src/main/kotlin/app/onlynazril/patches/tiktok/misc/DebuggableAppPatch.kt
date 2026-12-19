package app.onlynazril.patches.tiktok.misc

import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.ResourcePatchContext
import app.morphe.patcher.patch.resourcePatch
import app.morphe.patcher.xml.ResourceXml
import app.morphe.patcher.xml.XmlElement
import app.onlynazril.patches.shared.Constants.COMPATIBILITY_TIKTOK

private const val PATCH = "Debuggable app"

/**
 * Marks TikTok debuggable so ADB run-as can reach its private files.
 *
 * Off by default: any app on the device can read TikTok's private files through run-as while a
 * debuggable build is installed. Opt in for on-device debugging only.
 */
@Suppress("unused")
val tiktokDebuggableAppPatch = resourcePatch(
    name = PATCH,
    description = "Marks TikTok debuggable so ADB run-as can read its private files for on-device " +
        "debugging. Off by default; do not ship a daily-driver build with this on.",
    default = false,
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
            var application: XmlElement? = null
            val children = manifest.root.children
            var index = 0
            while (index < children.size) {
                val child = children[index]
                index++
                if (child.tag == "application") {
                    application = child
                    break
                }
            }
            val found = application ?: throw PatchException("$PATCH: the manifest has no application")
            found.setAttribute("android:debuggable", "true")
        } finally {
            manifest.close()
        }
    }
}

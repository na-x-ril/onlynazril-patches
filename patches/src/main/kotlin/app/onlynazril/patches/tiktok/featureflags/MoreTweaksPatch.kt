package app.onlynazril.patches.tiktok.featureflags

import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.util.proxy.mutableTypes.MutableMethod
import app.morphe.util.findMutableMethodOf
import app.morphe.util.implementationOrPatchException
import app.onlynazril.patches.shared.Constants.COMPATIBILITY_TIKTOK
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.reference.StringReference

private const val PATCH = "More tweaks"
private const val BRIDGE = "Lapp/onlynazril/extension/tiktok/feedsearch/FeedSearchBridge;"
private const val COMPAT = "Lapp/onlynazril/extension/tiktok/internal/JavaCompat;"
private const val IESSETTINGS_PROXY =
    "Lcom/ss/android/ugc/aweme/global/config/settings/pojo/IESSettingsProxy;"
private const val LIVE_SPLASH_KEY = "enable_live_splash"
private const val SPLASH_FIRST_SHOW_KEY = "is_enable_splash_first_show_retrieval"

/**
 * Extra tweaks that work by changing TikTok's own feature flags.
 *
 * Currently this forces the full profile-left layout flags, the search transition flags, the startup
 * and splash flags, and optionally TikTok's lite mode config. Every boolean and int getter shape
 * of the AB class is hooked, plus the SettingsManager boolean reader and the two IESSettingsProxy
 * object getters used by live splash and splash first-show retrieval.
 */
@Suppress("unused")
val tiktokMoreTweaksPatch = bytecodePatch(
    name = PATCH,
    description = "Adds extra tweaks backed by TikTok's feature flags: avatar alignment on the " +
        "left, a shorter video-opening transition, the smoother search transition, faster " +
        "startup/splash, comment media, 3x playback, background playback, creator HD upload "
        + "and an optional Lite mode startup boost.",
    default = true,
) {
    compatibleWith(COMPATIBILITY_TIKTOK)

    extendWith("extensions/tiktok.mpe")

    execute {
        hookBooleanAndIntGetters(
            PATCH,
            Hook("moreTweaksBoolean", "(Ljava/lang/String;Z)Z", BRIDGE),
            Hook("moreTweaksInt", "(Ljava/lang/String;I)I", BRIDGE),
        )
        hookSettingsManagerBoolean(
            PATCH,
            Hook("moreTweaksBoolean", "(Ljava/lang/String;Z)Z", BRIDGE),
        )

        val proxy = classDefByOrNull(IESSETTINGS_PROXY)
            ?: throw PatchException("$PATCH: IESSettingsProxy was not found.")
        val mutableProxy = mutableClassDefBy(proxy.type)
        val liveSplash = proxy.methods.singleOrNull { method ->
            method.parameterTypes.isEmpty() &&
                method.returnType == "Ljava/lang/Boolean;" &&
                method.readsString(LIVE_SPLASH_KEY)
        } ?: throw PatchException("$PATCH: the live splash getter was not found.")
        mutableProxy.findMutableMethodOf(liveSplash).hookObjectReturns(
            "forceLiveSplash",
            "Ljava/lang/Boolean;",
        )
        val splashFirstShow = proxy.methods.singleOrNull { method ->
            method.parameterTypes.isEmpty() &&
                method.returnType == "Ljava/lang/Integer;" &&
                method.readsString(SPLASH_FIRST_SHOW_KEY)
        } ?: throw PatchException("$PATCH: the splash first-show getter was not found.")
        mutableProxy.findMutableMethodOf(splashFirstShow).hookObjectReturns(
            "forceSplashFirstShow",
            "Ljava/lang/Integer;",
        )
    }
}

private fun com.android.tools.smali.dexlib2.iface.Method.readsString(value: String): Boolean {
    val instructions = implementation?.instructions ?: return false
    return instructions.any { instruction ->
        val reference = (instruction as? ReferenceInstruction)?.reference
        reference is StringReference && reference.string == value
    }
}

/** Passes every object return through the bridge helper, keeping the returned register. */
private fun MutableMethod.hookObjectReturns(entry: String, type: String) {
    val returns = implementationOrPatchException(PATCH).instructions
        .withIndex()
        .filter { it.value.opcode == Opcode.RETURN_OBJECT }
        .map { it.index to (it.value as OneRegisterInstruction).registerA }
    if (returns.isEmpty()) throw PatchException("$PATCH: $definingClass->$name returns no object.")
    for ((index, register) in returns.sortedByDescending { it.first }) {
        val target = "$COMPAT->$entry($type)$type"
        val call = if (register <= 15) {
            "invoke-static {v$register}, $target"
        } else {
            "invoke-static/range { v$register .. v$register }, $target"
        }
        addInstructions(index, "$call\nmove-result-object v$register")
    }
}

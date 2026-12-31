package app.onlynazril.patches.tiktok.seekbar

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patches.tiktok.shared.guardAtEntry
import app.morphe.patcher.util.findMutableMethodOf
import app.morphe.util.implementationOrPatchException
import app.onlynazril.patches.shared.Constants.COMPATIBILITY_TIKTOK
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.Method
import com.android.tools.smali.dexlib2.iface.instruction.NarrowLiteralInstruction
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.reference.StringReference

private const val PATCH = "Always show seekbar"
private const val BRIDGE = "Lapp/onlynazril/extension/tiktok/seekbar/SeekBarBridge;"
private const val VIDEO_CONTROL = "Lcom/ss/android/ugc/aweme/feed/model/VideoControl;"

private val VideoControlGetFingerprint = Fingerprint(
    definingClass = "Lcom/ss/android/ugc/aweme/feed/model/Aweme;",
    name = "getVideoControl",
    parameters = emptyList(),
    returnType = VIDEO_CONTROL,
)

@Suppress("unused")
val tiktokAlwaysShowSeekBarPatch = bytecodePatch(
    name = PATCH,
    description = "Shows the seekbar on every video, not only long ones. On by default; the switch is in Tweaks.",
    default = true,
) {
    compatibleWith(COMPATIBILITY_TIKTOK)

    extendWith("extensions/tiktok.mpe")

    execute {
        val videoControl = VideoControlGetFingerprint.method
        val returns = videoControl.implementationOrPatchException(PATCH).instructions
            .withIndex()
            .filter { it.value.opcode == Opcode.RETURN_OBJECT }
        if (returns.isEmpty()) {
            throw PatchException("$PATCH: Aweme#getVideoControl returns no VideoControl.")
        }
        for ((index, instruction) in returns.sortedByDescending { it.index }) {
            val register = (instruction as OneRegisterInstruction).registerA
            val call = if (register <= 15) {
                "invoke-static { v$register }, $BRIDGE->forceFlags(Ljava/lang/Object;)V"
            } else {
                "invoke-static/range { v$register .. v$register }, $BRIDGE->forceFlags(Ljava/lang/Object;)V"
            }
            videoControl.addInstructions(index, call)
        }

        var styleMethod: Method? = null
        var styleClass: String? = null
        classDefForEach { classDef ->
            var hasTag = false
            for (method in classDef.methods) {
                val implementation = method.implementation ?: continue
                for (instruction in implementation.instructions) {
                    if (instruction !is ReferenceInstruction) continue
                    val reference = instruction.reference
                    if (reference is StringReference &&
                        reference.string == "can not show seekbar, state: 2, can not drag"
                    ) {
                        hasTag = true
                        break
                    }
                }
            }
            if (!hasTag) return@classDefForEach
            for (method in classDef.methods) {
                if (method.returnType != "I") continue
                if (method.parameterTypes != listOf("Z")) continue
                val implementation = method.implementation ?: continue
                var has30 = false
                var has502 = false
                for (instruction in implementation.instructions) {
                    if (instruction !is NarrowLiteralInstruction) continue
                    val value = instruction.narrowLiteral
                    if (value == 30) has30 = true
                    if (value == 502) has502 = true
                }
                if (has30 && has502) {
                    styleMethod = method
                    styleClass = classDef.type
                }
            }
        }
        val foundStyle = styleMethod ?: throw PatchException("$PATCH: seekBarStyle was not found.")
        val foundClass = styleClass ?: throw PatchException("$PATCH: seekBarStyle class was not found.")
        val mutableStyle = mutableClassDefBy(foundClass).findMutableMethodOf(foundStyle)
        mutableStyle.guardAtEntry(
            PATCH,
            "invoke-static {}, $BRIDGE->isEnabled()Z",
            "const/4 v0, 0x0\nreturn v0",
        )
    }
}

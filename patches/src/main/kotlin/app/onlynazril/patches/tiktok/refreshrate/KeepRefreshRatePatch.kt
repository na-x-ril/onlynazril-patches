package app.onlynazril.patches.tiktok.refreshrate

import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.extensions.InstructionExtensions.replaceInstruction
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.util.proxy.mutableTypes.MutableMethod
import app.morphe.patcher.util.findMutableMethodOf
import app.morphe.util.implementationOrPatchException
import app.onlynazril.patches.shared.Constants.COMPATIBILITY_TIKTOK
import app.onlynazril.patches.tiktok.shared.freeRegistersAt
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.Method
import com.android.tools.smali.dexlib2.iface.instruction.FiveRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.Instruction
import com.android.tools.smali.dexlib2.iface.instruction.RegisterRangeInstruction
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.reference.FieldReference
import com.android.tools.smali.dexlib2.iface.reference.MethodReference
import com.android.tools.smali.dexlib2.iface.reference.StringReference

private const val PATCH = "Keep the refresh rate"
private const val BRIDGE = "Lapp/onlynazril/extension/tiktok/refreshrate/RefreshRate;"
private const val WINDOW = "Landroid/view/Window;"
private const val LAYOUT_PARAMS = "Landroid/view/WindowManager\$LayoutParams;"
private const val PREFERRED = "preferredRefreshRate"
private const val STARTUP_LOG = "setRefreshRateIfNeeded preferredRefreshRate:"

@Suppress("unused")
val tiktokKeepRefreshRatePatch = bytecodePatch(
    name = PATCH,
    description = "Stops TikTok from lowering the screen's refresh rate. The fixed app rate wins while set. Off by default; the switch is in Tweaks.",
    default = true,
) {
    compatibleWith(COMPATIBILITY_TIKTOK)

    extendWith("extensions/tiktok.mpe")

    execute {
        var redirected = 0
        val playerClass = classDefByOrNull("Lcom/ss/android/ugc/aweme/feed/controller/PlayerController;")
            ?: throw PatchException("$PATCH: PlayerController was not found.")
        var playerMethod: Method? = null
        for (method in playerClass.methods) {
            val implementation = method.implementation ?: continue
            var hasPreferredRefreshRate = false
            var callsSetAttributes = false
            for (instruction in implementation.instructions) {
                if (instruction !is ReferenceInstruction) continue
                val ref = instruction.reference
                if (ref is FieldReference && ref.name == PREFERRED) hasPreferredRefreshRate = true
                if (isWindowSetAttributes(ref)) callsSetAttributes = true
            }
            if (hasPreferredRefreshRate && callsSetAttributes) playerMethod = method
        }
        val player = playerMethod ?: throw PatchException("$PATCH: PlayerController refresh hook was not found.")
        redirected += redirectSetAttributes(
            mutableClassDefBy(playerClass.type).findMutableMethodOf(player),
        )

        var startupMethod: Method? = null
        var startupClass: String? = null
        classDefForEach { classDef ->
            for (method in classDef.methods) {
                val implementation = method.implementation ?: continue
                var hasStartupLog = false
                var callsSetAttributes = false
                for (instruction in implementation.instructions) {
                    if (instruction !is ReferenceInstruction) continue
                    val ref = instruction.reference
                    if (ref is StringReference && ref.string == STARTUP_LOG) hasStartupLog = true
                    if (isWindowSetAttributes(ref)) callsSetAttributes = true
                }
                if (hasStartupLog && callsSetAttributes) {
                    startupMethod = method
                    startupClass = classDef.type
                }
            }
        }
        val startup = startupMethod ?: throw PatchException("$PATCH: startup refresh hook was not found.")
        val startupType = startupClass ?: throw PatchException("$PATCH: startup refresh class was not found.")
        redirected += redirectSetAttributes(
            mutableClassDefBy(startupType).findMutableMethodOf(startup),
        )
        if (redirected == 0) {
            throw PatchException("$PATCH: no Window.setAttributes call was redirected.")
        }
    }
}

private fun isWindowSetAttributes(ref: Any?): Boolean {
    if (ref !is MethodReference) return false
    if (ref.definingClass != WINDOW) return false
    if (ref.name != "setAttributes") return false
    return ref.parameterTypes == listOf(LAYOUT_PARAMS)
}

private fun redirectSetAttributes(method: MutableMethod): Int {
    val instructions = method.implementationOrPatchException(PATCH).instructions.toList()
    var count = 0
    for (index in instructions.indices.reversed()) {
        val instruction = instructions.elementAt(index)
        if (instruction.opcode != Opcode.INVOKE_VIRTUAL &&
            instruction.opcode != Opcode.INVOKE_VIRTUAL_RANGE
        ) {
            continue
        }
        val reference = (instruction as? ReferenceInstruction)?.reference
        if (!isWindowSetAttributes(reference)) continue
        val args = invokeRegisters(instruction)
        if (args.size < 2) {
            throw PatchException("$PATCH: Window.setAttributes has too few registers.")
        }
        val windowReg = args[0]
        val paramsReg = args[1]
        val needsRegisterMove = windowReg > 15 || paramsReg > 15
        val call = if (!needsRegisterMove) {
            "invoke-static { v$windowReg, v$paramsReg }, " +
                "$BRIDGE->setAttributes($WINDOW$LAYOUT_PARAMS)V"
        } else {
            val free = method.freeRegistersAt(PATCH, index, 2)
            val targetWindow = free[0]
            val targetParams = free[1]
            if (targetWindow > 15 || targetParams > 15) {
                throw PatchException("$PATCH: no four-bit registers for setAttributes redirect.")
            }
            val moves = "move-object/from16 v$targetWindow, v$windowReg\n" +
                "move-object/from16 v$targetParams, v$paramsReg\n"
            method.addInstructions(index, moves.trim())
            "invoke-static { v$targetWindow, v$targetParams }, " +
                "$BRIDGE->setAttributes($WINDOW$LAYOUT_PARAMS)V"
        }
        // The fallback's moves were inserted before the invocation; adjust the index when present.
        val replacementIndex = if (needsRegisterMove) index + 2 else index
        method.replaceInstruction(replacementIndex, call)
        count++
    }
    return count
}

private fun invokeRegisters(instruction: Instruction): IntArray {
    if (instruction is FiveRegisterInstruction) {
        val count = instruction.registerCount
        val all = intArrayOf(
            instruction.registerC,
            instruction.registerD,
            instruction.registerE,
            instruction.registerF,
            instruction.registerG,
        )
        return if (count == all.size) all else all.copyOf(count)
    }
    if (instruction is RegisterRangeInstruction) {
        val start = instruction.startRegister
        val count = instruction.registerCount
        val out = IntArray(count)
        var index = 0
        while (index < count) {
            out[index] = start + index
            index++
        }
        return out
    }
    return IntArray(0)
}

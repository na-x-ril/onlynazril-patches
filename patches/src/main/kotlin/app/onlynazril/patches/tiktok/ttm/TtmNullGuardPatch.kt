package app.onlynazril.patches.tiktok.ttm

import app.morphe.patcher.extensions.InstructionExtensions.replaceInstruction
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.util.proxy.mutableTypes.MutableMethod
import app.morphe.patcher.util.findMutableMethodOf
import app.onlynazril.patches.shared.Constants.COMPATIBILITY_TIKTOK
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.FiveRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.Instruction
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.instruction.RegisterRangeInstruction
import com.android.tools.smali.dexlib2.iface.reference.MethodReference

private const val PATCH = "Guard TTM feature writes"
private const val BRIDGE = "Lapp/onlynazril/extension/tiktok/ttm/TtmGuard;"
private const val TTM_CONTAINER = "Lcom/tiktok/ttm/ttmparam/container/TTMContainer;"
private const val PUT_STRING = "ttmNativePutString"
private const val PUT_STRING_ARGS = "JLjava/lang/String;ILjava/lang/String;"
private const val PUT_STRING_SIGNATURE = "($PUT_STRING_ARGS)Z"

/**
 * Routes TikTok's TTM string writes through a null guard.
 *
 * The TTM feature pipeline sometimes hands a null string to the native container, which aborts
 * the process when CheckJNI sees the null jstring. The bridge drops that write and returns false;
 * non-null writes still reach the app's own native method. No obfuscated class or field name is
 * written down: the anchor is the call to the real-named TTMContainer method.
 */
@Suppress("unused")
val tiktokTtmNullGuardPatch = bytecodePatch(
    name = PATCH,
    description = "Stops TikTok force-closing when its TTM feature pipeline sends a null string " +
        "to the native feature container. On by default.",
    default = true,
) {
    compatibleWith(COMPATIBILITY_TIKTOK)

    extendWith("extensions/tiktok.mpe")

    execute {
        var hooks = 0
        classDefForEach { classDef ->
            for (method in classDef.methods) {
                val implementation = method.implementation ?: continue
                val instructions = implementation.instructions.toList()
                var mutable: MutableMethod? = null
                var index = 0
                while (index < instructions.size) {
                    val instruction = instructions.get(index)
                    if (!isTtmPutString(instruction)) {
                        index++
                        continue
                    }
                    if (mutable == null) {
                        mutable = mutableClassDefBy(classDef.type).findMutableMethodOf(method)
                    }
                    val rewrite = rewrite(instruction)
                    if (rewrite == null) {
                        throw PatchException("$PATCH: TTM write call could not be rewritten.")
                    }
                    mutable.replaceInstruction(index, rewrite)
                    hooks++
                    index++
                }
            }
        }
        if (hooks == 0) {
            throw PatchException("$PATCH: TTM string write call was not found.")
        }
    }
}

private fun isTtmPutString(instruction: Instruction): Boolean {
    val opcode = instruction.opcode
    if (opcode != Opcode.INVOKE_STATIC && opcode != Opcode.INVOKE_STATIC_RANGE) return false
    val reference = (instruction as? ReferenceInstruction)?.reference as? MethodReference
        ?: return false
    return reference.definingClass == TTM_CONTAINER &&
        reference.name == PUT_STRING &&
        reference.parameterTypes.joinToString(separator = "") +
        reference.returnType == PUT_STRING_ARGS + "Z"
}

private fun rewrite(instruction: Instruction): String? {
    val target = "$BRIDGE->putString$PUT_STRING_SIGNATURE"
    if (instruction is FiveRegisterInstruction) {
        val count = instruction.registerCount
        val registers = intArrayOf(
            instruction.registerC,
            instruction.registerD,
            instruction.registerE,
            instruction.registerF,
            instruction.registerG,
        )
        val builder = StringBuilder("invoke-static { ")
        var index = 0
        while (index < count) {
            if (index > 0) builder.append(", ")
            builder.append('v').append(registers[index])
            index++
        }
        builder.append(" }, ").append(target)
        return builder.toString()
    }
    if (instruction is RegisterRangeInstruction) {
        val start = instruction.startRegister
        val end = start + instruction.registerCount - 1
        return "invoke-static/range { v$start .. v$end }, $target"
    }
    return null
}

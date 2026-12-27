package app.onlynazril.patches.tiktok.contacts

import app.morphe.patcher.extensions.InstructionExtensions.replaceInstruction
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.util.proxy.mutableTypes.MutableMethod
import app.morphe.patches.tiktok.shared.callThroughLocals
import app.morphe.patches.tiktok.shared.guardAtEntry
import app.morphe.patches.tiktok.shared.objectIn
import app.morphe.patcher.util.findMutableMethodOf
import app.onlynazril.patches.shared.Constants.COMPATIBILITY_TIKTOK
import app.onlynazril.patches.tiktok.shared.parameterLabel
import com.android.tools.smali.dexlib2.AccessFlags
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.Method
import com.android.tools.smali.dexlib2.iface.instruction.FiveRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.Instruction
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.instruction.RegisterRangeInstruction
import com.android.tools.smali.dexlib2.iface.reference.FieldReference
import com.android.tools.smali.dexlib2.iface.reference.MethodReference
import com.android.tools.smali.dexlib2.iface.reference.StringReference

private const val PATCH = "Remove contacts access popup"
private const val BRIDGE = "Lapp/onlynazril/extension/tiktok/contacts/ContactsGuard;"
private const val POPUP_MANAGER = "Lcom/bytedance/poplayer/core/PopupManager;"
private const val ACTIVITY = "Landroid/app/Activity;"
private const val CONTEXT = "Landroid/content/Context;"
private const val CONTEXT_WRAPPER = "Landroid/content/ContextWrapper;"
private const val STRING = "Ljava/lang/String;"
private const val STRING_ARRAY = "[Ljava/lang/String;"
private const val ANDROIDX_CONTEXT_COMPAT = "Landroidx/core/content/ContextCompat;"
private const val ANDROIDX_ACTIVITY_COMPAT = "Landroidx/core/app/ActivityCompat;"
private const val ANDROIDX_FRAGMENT = "Landroidx/fragment/app/Fragment;"
private const val ANDROIDX_FRAGMENT_COMPAT = "Landroidx/core/app/FragmentCompat;"
private const val LEGACY_FRAGMENT = "Landroid/app/Fragment;"

@Suppress("unused")
val tiktokRemoveContactsPopupPatch = bytecodePatch(
    name = PATCH,
    description = "Stops the contacts access and Facebook friends/email prompts. On by default; the switch is in Tweaks.",
    default = true,
) {
    compatibleWith(COMPATIBILITY_TIKTOK)

    extendWith("extensions/tiktok.mpe")

    execute {
        var popupHooks = 0
        val popupClass = classDefByOrNull(POPUP_MANAGER)
            ?: throw PatchException("$PATCH: PopupManager was not found.")
        for (method in popupClass.methods) {
            // Matched by shape, not by name: the keyed show method renames between builds
            // (`LJIJ` on 48.2.4, `LJIJI` on 48.3.x), while its three-parameter void shape with
            // the dialog key second stays the same.
            if (method.returnType != "V") continue
            if (method.parameterTypes.size != 3) continue
            if (method.parameterTypes[1] != "Ljava/lang/String;") continue
            val key = method.parameterLabel(1)
            val mutable = mutableClassDefBy(popupClass.type).findMutableMethodOf(method)
            mutable.returnVoidIf(PATCH, "invoke-static { $key }, $BRIDGE->shouldSkipDialog(Ljava/lang/String;)Z")
            popupHooks++
        }
        if (popupHooks == 0) {
            throw PatchException("$PATCH: PopupManager keyed show method was not found.")
        }

        var permissionHooks = 0
        var authHooks = 0
        var contactDialogHooks = 0
        // No BPEA entry hook: answering its permission request with a synthetic result
        // crashes TikTok, because downstream BPEA/TTM telemetry receives a null string.
        var redirectedCalls = 0
        classDefForEach { classDef ->
            val extensionClass = classDef.type.startsWith("Lapp/onlynazril/")
            for (method in classDef.methods) {
                val implementation = method.implementation ?: continue
                if (!extensionClass) {
                    val dialogTarget = contactAuthDialogTarget(classDef.type, method)
                    if (dialogTarget != null) {
                        val dialogMutable = mutableClassDefBy(classDef.type)
                            .findMutableMethodOf(method)
                        dialogMutable.guardContactAuthDialog(dialogTarget)
                        contactDialogHooks++
                    }
                    var redirectMutable: MutableMethod? = null
                    val instructions = implementation.instructions.toList()
                    var instructionIndex = 0
                    while (instructionIndex < instructions.size) {
                        val instruction = instructions.get(instructionIndex)
                        val target = permissionCallTarget(instruction)
                        if (target != null) {
                            if (redirectMutable == null) {
                                redirectMutable = mutableClassDefBy(classDef.type)
                                    .findMutableMethodOf(method)
                            }
                            if (rewritePermissionCall(
                                    redirectMutable,
                                    instructionIndex,
                                    instruction,
                                    target,
                                )
                            ) {
                                redirectedCalls++
                            }
                        }
                        instructionIndex++
                    }
                }
                if (AccessFlags.STATIC.isSet(method.accessFlags) &&
                    method.returnType == "Z" &&
                    method.parameterTypes == listOf(ACTIVITY, "Ljava/lang/String;", "Z")
                ) {
                    val permission = method.parameterLabel(1)
                    val mutable = mutableClassDefBy(classDef.type).findMutableMethodOf(method)
                    mutable.returnTrueIf(
                        PATCH,
                        "invoke-static { $permission }, $BRIDGE->shouldSkipPermission(Ljava/lang/String;)Z",
                    )
                    permissionHooks++
                }
                if (AccessFlags.STATIC.isSet(method.accessFlags) &&
                    method.returnType == "Z" &&
                    method.parameterTypes.size == 1 &&
                    method.parameterTypes[0].startsWith("L")
                ) {
                    var hasContact = false
                    for (instruction in implementation.instructions) {
                        if (instruction !is ReferenceInstruction) continue
                        val ref = instruction.reference
                        if (ref is FieldReference && ref.name == "CONTACT") {
                            hasContact = true
                            break
                        }
                    }
                    if (hasContact) {
                        val arg = method.parameterLabel(0)
                        val mutable = mutableClassDefBy(classDef.type).findMutableMethodOf(method)
                        mutable.returnTrueIf(
                            PATCH,
                            "invoke-static { $arg }, $BRIDGE->shouldSkipContactAuth(Ljava/lang/Object;)Z",
                        )
                        authHooks++
                    }
                }
            }
        }
        if (permissionHooks == 0) {
            throw PatchException("$PATCH: contacts permission gate was not found.")
        }
        if (authHooks == 0) {
            throw PatchException("$PATCH: contact auth state was not found.")
        }
        if (redirectedCalls == 0) {
            throw PatchException("$PATCH: platform contacts permission calls were not found.")
        }
        if (contactDialogHooks == 0) {
            throw PatchException("$PATCH: contact auth dialog was not found.")
        }
    }
}

private const val ACCESS_CONTACTS_DIALOG = "access_contact_dialog"
private const val FIND_CONTACTS_DIALOG = "find_contacts_dialog"

private data class ContactAuthDialogTarget(
    val callbackType: String,
    val cancelCall: String,
)

/**
 * Finds the callback that shows `access_contact_dialog` / `find_contacts_dialog`.
 *
 * Its class renames between builds (`LX/17Dk` on 48.3.3, `LX/1BWc` on 48.3.2, `LX/1Lz7` on
 * 48.2.4), while its method has a `void` return, a callback parameter, and both dialog keys. The
 * dialog is skipped by cancelling the callback through the method that method already calls twice
 * for its cancel paths; the other no-argument void callback method is called once for the inline
 * proceed path.
 */
private fun contactAuthDialogTarget(classType: String, method: Method): ContactAuthDialogTarget? {
    if (method.returnType != "V") return null
    if (method.parameterTypes.size < 2) return null
    val callbackType = method.parameterTypes[0].toString()
    if (!callbackType.startsWith("L")) return null
    val implementation = method.implementation ?: return null
    var hasAccessDialog = false
    var hasFindDialog = false
    val callbackCalls = mutableMapOf<String, Int>()
    for (instruction in implementation.instructions) {
        if (instruction !is ReferenceInstruction) continue
        when (val reference = instruction.reference) {
            is StringReference -> {
                if (reference.string == ACCESS_CONTACTS_DIALOG) hasAccessDialog = true
                if (reference.string == FIND_CONTACTS_DIALOG) hasFindDialog = true
            }
            is MethodReference -> {
                if (reference.definingClass == callbackType &&
                    reference.parameterTypes.isEmpty() &&
                    reference.returnType == "V"
                ) {
                    callbackCalls[reference.name] = (callbackCalls[reference.name] ?: 0) + 1
                }
            }
        }
    }
    if (!hasAccessDialog || !hasFindDialog) return null
    val cancelCall = callbackCalls.entries
        .filter { it.value > 1 }
        .maxByOrNull { it.value }
        ?.key
        ?: throw PatchException(
            "$PATCH: $classType->${method.name} has no repeated callback cancel call.",
        )
    return ContactAuthDialogTarget(callbackType, cancelCall)
}

private fun MutableMethod.guardContactAuthDialog(target: ContactAuthDialogTarget) {
    val callback = parameterLabel(0)
    val cancel = callThroughLocals(
        PATCH,
        "invoke-virtual",
        "${target.callbackType}->${target.cancelCall}()V",
        objectIn(callback),
    )
    guardAtEntry(
        PATCH,
        "invoke-static {}, $BRIDGE->shouldSkipContactDialog()Z",
        """
            if-eqz $callback, :morphe_contacts_dialog_no_callback
            $cancel
            :morphe_contacts_dialog_no_callback
            return-void
        """.trimIndent(),
    )
}

private fun permissionCallTarget(instruction: Instruction): String? {
    val opcode = instruction.opcode
    if (opcode != Opcode.INVOKE_VIRTUAL && opcode != Opcode.INVOKE_VIRTUAL_RANGE &&
        opcode != Opcode.INVOKE_STATIC && opcode != Opcode.INVOKE_STATIC_RANGE
    ) {
        return null
    }
    val reference = (instruction as? ReferenceInstruction)?.reference as? MethodReference
        ?: return null
    val name = reference.name
    if (name != "checkPermission" && name != "checkSelfPermission" &&
        name != "shouldShowRequestPermissionRationale" && name != "requestPermissions"
    ) {
        return null
    }
    val owner = reference.definingClass
    val params = reference.parameterTypes
    val returns = reference.returnType
    if (name == "checkPermission") {
        if ((owner == CONTEXT || owner == CONTEXT_WRAPPER) &&
            returns == "I" &&
            params == listOf(STRING, "I", "I")
        ) {
            return "$BRIDGE->checkPermission($CONTEXT$STRING" + "II)I"
        }
        return null
    }
    if (name == "checkSelfPermission") {
        if (returns != "I") return null
        if ((owner == CONTEXT || owner == CONTEXT_WRAPPER || owner == ACTIVITY) &&
            params == listOf(STRING)
        ) {
            return "$BRIDGE->checkSelfPermission($CONTEXT$STRING)I"
        }
        if ((owner == ANDROIDX_CONTEXT_COMPAT || owner == ANDROIDX_ACTIVITY_COMPAT) &&
            params == listOf(CONTEXT, STRING)
        ) {
            return "$BRIDGE->checkSelfPermission($CONTEXT$STRING)I"
        }
        return null
    }
    if (name == "shouldShowRequestPermissionRationale") {
        if (returns != "Z") return null
        if ((owner == ACTIVITY && params == listOf(STRING)) ||
            (owner == ANDROIDX_ACTIVITY_COMPAT && params == listOf(ACTIVITY, STRING))
        ) {
            return "$BRIDGE->shouldShowRationale($ACTIVITY$STRING)Z"
        }
        if ((owner == ANDROIDX_FRAGMENT || owner == LEGACY_FRAGMENT) &&
            params == listOf(STRING)
        ) {
            return "$BRIDGE->fragmentShouldShowRationale(Ljava/lang/Object;$STRING)Z"
        }
        return null
    }
    if (returns != "V") return null
    if ((owner == ACTIVITY && params == listOf(STRING_ARRAY, "I")) ||
        (owner == ANDROIDX_ACTIVITY_COMPAT && params == listOf(ACTIVITY, STRING_ARRAY, "I"))
    ) {
        return "$BRIDGE->requestPermissions($ACTIVITY${STRING_ARRAY}I)V"
    }
    if ((owner == ANDROIDX_FRAGMENT && params == listOf(STRING_ARRAY, "I")) ||
        (owner == LEGACY_FRAGMENT && params == listOf(STRING_ARRAY, "I")) ||
        (owner == ANDROIDX_FRAGMENT_COMPAT &&
            params == listOf(ANDROIDX_FRAGMENT, STRING_ARRAY, "I"))
    ) {
        return "$BRIDGE->fragmentRequestPermissions(Ljava/lang/Object;${STRING_ARRAY}I)V"
    }
    return null
}

private fun rewritePermissionCall(
    method: MutableMethod,
    index: Int,
    instruction: Instruction,
    target: String,
): Boolean {
    val call: String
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
        var registerIndex = 0
        while (registerIndex < count) {
            if (registerIndex > 0) builder.append(", ")
            builder.append('v').append(registers[registerIndex])
            registerIndex++
        }
        builder.append(" }, ").append(target)
        call = builder.toString()
    } else if (instruction is RegisterRangeInstruction) {
        val start = instruction.startRegister
        val end = start + instruction.registerCount - 1
        call = "invoke-static/range { v$start .. v$end }, $target"
    } else {
        return false
    }
    method.replaceInstruction(index, call)
    return true
}

private fun MutableMethod.returnVoidIf(patch: String, condition: String) {
    guardAtEntry(patch, condition, "return-void")
}

private fun MutableMethod.returnTrueIf(patch: String, condition: String) {
    guardAtEntry(patch, condition, "const/4 v0, 0x1\nreturn v0")
}

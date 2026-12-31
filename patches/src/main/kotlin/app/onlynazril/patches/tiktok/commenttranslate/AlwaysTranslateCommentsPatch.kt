package app.onlynazril.patches.tiktok.commenttranslate

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patches.tiktok.shared.guardAtEntry
import app.morphe.patcher.util.findMutableMethodOf
import app.onlynazril.patches.shared.Constants.COMPATIBILITY_TIKTOK
import app.onlynazril.patches.tiktok.shared.ApplicationOnCreateFingerprint
import app.onlynazril.patches.tiktok.shared.freeRegistersAt
import app.onlynazril.patches.tiktok.shared.parameterRegister
import com.android.tools.smali.dexlib2.AccessFlags
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.Method
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.reference.FieldReference
import com.android.tools.smali.dexlib2.iface.reference.MethodReference

private const val PATCH = "Always auto-translate comments"
private const val BRIDGE = "Lapp/onlynazril/extension/tiktok/commenttranslate/CommentTranslateBridge;"
private const val COMMENT_ITEM_LIST = "Lcom/ss/android/ugc/aweme/comment/model/CommentItemList;"
private const val MULTI_TRANSLATION_BODY = "Lcom/ss/android/ugc/aweme/comment/translation/MultiTranslationBody;"

private val CommentTranslationGateFingerprint = Fingerprint(
    name = "LIZLLL",
    parameters = emptyList(),
    returnType = "Z",
    strings = listOf("key_is_comment_translation_on"),
)

@Suppress("unused")
val tiktokAlwaysTranslateCommentsPatch = bytecodePatch(
    name = PATCH,
    description = "Translates comments as they load with TikTok's own translator. On by default; the switch is in Tweaks.",
    default = true,
) {
    compatibleWith(COMPATIBILITY_TIKTOK)

    extendWith("extensions/tiktok.mpe")

    execute {
        val gate = CommentTranslationGateFingerprint.method
        gate.guardAtEntry(
            PATCH,
            "invoke-static {}, $BRIDGE->isEnabled()Z",
            "const/4 v0, 0x1\nreturn v0",
        )

        var batchOwner: String? = null
        var batchName: String? = null
        var listMethod: Method? = null
        var listClass: String? = null
        classDefForEach { classDef ->
            for (method in classDef.methods) {
                val implementation = method.implementation ?: continue
                if (AccessFlags.STATIC.isSet(method.accessFlags) &&
                    method.returnType == "V" &&
                    method.parameterTypes.size == 3 &&
                    method.parameterTypes[0] == "Ljava/util/List;"
                ) {
                    var refsBatch = false
                    for (instruction in implementation.instructions) {
                        if (instruction !is ReferenceInstruction) continue
                        val ref = instruction.reference
                        if (ref is MethodReference && ref.definingClass == MULTI_TRANSLATION_BODY) {
                            refsBatch = true
                            break
                        }
                    }
                    if (refsBatch) {
                        batchOwner = classDef.type
                        batchName = method.name
                    }
                }
                if (method.returnType == "V" &&
                    method.parameterTypes.isNotEmpty() &&
                    method.parameterTypes[0] == COMMENT_ITEM_LIST
                ) {
                    var lazy = false
                    var items = false
                    for (instruction in implementation.instructions) {
                        if (instruction !is ReferenceInstruction) continue
                        val ref = instruction.reference
                        if (ref !is FieldReference) continue
                        if (ref.definingClass != COMMENT_ITEM_LIST) continue
                        if (ref.name == "lazySplitItemsParseTask") lazy = true
                        if (ref.name == "items") items = true
                    }
                    if (lazy && items) {
                        listMethod = method
                        listClass = classDef.type
                    }
                }
            }
        }

        val owner = batchOwner ?: throw PatchException("$PATCH: comment batch translator was not found.")
        val name = batchName ?: throw PatchException("$PATCH: comment batch method was not found.")
        val loaded = listMethod ?: throw PatchException("$PATCH: comment list loader was not found.")
        val loadedClass = listClass ?: throw PatchException("$PATCH: comment list loader class was not found.")

        val onCreate = ApplicationOnCreateFingerprint.method
        val configRegs = onCreate.freeRegistersAt(PATCH, 0, 2)
        val ownerReg = configRegs[0]
        val nameReg = configRegs[1]
        if (ownerReg > 15 || nameReg > 15) {
            throw PatchException("$PATCH: no four-bit registers for batch configuration.")
        }
        onCreate.addInstructions(
            0,
            """
                const-string v$ownerReg, "$owner"
                const-string v$nameReg, "$name"
                invoke-static { v$ownerReg, v$nameReg }, $BRIDGE->configure(Ljava/lang/String;Ljava/lang/String;)V
            """.trimIndent(),
        )

        val mutableLoaded = mutableClassDefBy(loadedClass).findMutableMethodOf(loaded)
        val param = loaded.parameterRegister(0)
        val call = if (param <= 15) {
            "invoke-static { v$param }, $BRIDGE->translateLoadedComments(Ljava/lang/Object;)V"
        } else {
            "invoke-static/range { v$param .. v$param }, $BRIDGE->translateLoadedComments(Ljava/lang/Object;)V"
        }
        val returns = mutableLoaded.implementation!!.instructions
            .withIndex()
            .filter { it.value.opcode == Opcode.RETURN_VOID }
            .map { it.index }
            .sortedDescending()
        if (returns.isEmpty()) {
            throw PatchException("$PATCH: comment list loader has no return.")
        }
        for (index in returns) {
            mutableLoaded.addInstructions(index, call)
        }
    }
}

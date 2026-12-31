package app.onlynazril.patches.tiktok.streakrenew

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.extensions.InstructionExtensions.replaceInstruction
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.util.proxy.mutableTypes.MutableMethod
import app.morphe.patcher.util.findMutableMethodOf
import app.morphe.util.implementationOrPatchException
import app.onlynazril.patches.shared.Constants.COMPATIBILITY_TIKTOK
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.instruction.TwoRegisterInstruction
import com.android.tools.smali.dexlib2.iface.reference.FieldReference

private const val PATCH = "Daily streak auto-send"
private const val BRIDGE =
    "Lapp/onlynazril/extension/tiktok/streakrenew/StreakRenewBridge;"
private const val BASE_ACTIVITY =
    "Lcom/bytedance/ies/foundation/activity/BaseActivity;"

/**
 * Auto-sends the daily streak message at the user-picked local time and adds one pending day to
 * the streak count shown in a conversation after that time on the same day.
 *
 * The alarm receiver added by [streakManifestPatch] runs the actual send through TikTok's own IM
 * core, even while the app is closed. The render hook replaces the single `StreakData.streak`
 * read with a bridge call that adds the pending day locally once the send has fired. The branch
 * above that read (no data, ended streak, zero) still runs on the server value, so an ended
 * streak is never shown with the extra day. The resume hook re-arms the alarm and catches up
 * today's send after a reboot or denied exact alarm. Off by default in Tweaks.
 */
@Suppress("unused")
val streakRenewPatch = bytecodePatch(
    name = PATCH,
    description = "Auto-sends the picked text and/or favorite sticker to your selected streak " +
        "chats at the HH:MM:SS time set in Tweaks, including with TikTok closed. Shows one " +
        "extra day on the local streak count after it fires. Off by default.",
    default = true,
) {
    compatibleWith(COMPATIBILITY_TIKTOK)
    dependsOn(streakManifestPatch)

    extendWith("extensions/tiktok.mpe")

    execute {
        val matches = StreakCountRenderFingerprint.matchAllOrNull().orEmpty()
        if (matches.size != 1) {
            throw PatchException(
                "$PATCH: expected one streak count render, found ${matches.size}.",
            )
        }
        val match = matches.single()
        val mutableRender = mutableClassDefBy(match.originalClassDef)
            .findMutableMethodOf(match.originalMethod)
        mutableRender.replaceStreakCountRead()

        val onResumeMatches = StreakResumeFingerprint.matchAllOrNull().orEmpty()
        if (onResumeMatches.size != 1) {
            throw PatchException(
                "$PATCH: expected one base activity onResume, found ${onResumeMatches.size}.",
            )
        }
        val resumeMatch = onResumeMatches.single()
        val mutableResume = mutableClassDefBy(resumeMatch.originalClassDef)
            .findMutableMethodOf(resumeMatch.originalMethod)
        mutableResume.addInstructions(
            0,
            "invoke-static {p0}, $BRIDGE->onActivityResume(Landroid/app/Activity;)V",
        )
    }
}

/**
 * Replaces the render's `iget StreakData->streak` with a bridge call on the same register.
 *
 * The read is `iget {v4, v4}, StreakData->streak:I` in a wide method, so v4 sits below v16 and a
 * plain four-bit invoke can name the data object the value came from.
 */
private fun MutableMethod.replaceStreakCountRead() {
    val instructions = implementationOrPatchException(PATCH).instructions.withIndex()
    val reads = instructions.filter { (_, instruction) ->
        val reference = (instruction as? ReferenceInstruction)?.reference as? FieldReference
            ?: return@filter false
        reference.definingClass == STREAK_DATA && reference.name == "streak"
    }
    if (reads.size != 1) {
        throw PatchException(
            "$PATCH: expected one StreakData->streak read in ${definingClass}->${name}, found ${reads.size}.",
        )
    }
    val (index, instruction) = reads.single()
    if (instruction.opcode != Opcode.IGET) {
        throw PatchException(
            "$PATCH: StreakData->streak read in ${definingClass}->${name} is " +
                "${instruction.opcode}, not iget.",
        )
    }
    val twoRegister = instruction as? TwoRegisterInstruction
        ?: throw PatchException(
            "$PATCH: streak read in ${definingClass}->${name} has no registers.",
        )
    val destination = twoRegister.registerA
    if (destination > 15) {
        throw PatchException(
            "$PATCH: streak read destination v$destination is too high for a four-bit invoke.",
        )
    }
    replaceInstruction(
        index,
        """
            invoke-static {v$destination}, $BRIDGE->onStreakRead(Ljava/lang/Object;)I
            move-result v$destination
        """.trimIndent(),
    )
}

/**
 * The base activity resume the bridge hooks its daily check into.
 *
 * `BaseActivity` is the real-named base every TikTok screen extends, and this is the same pair of
 * lifecycle overrides the keep-screen patch drives, so the anchor is shared rather than new.
 */
private val StreakResumeFingerprint = Fingerprint(
    definingClass = BASE_ACTIVITY,
    name = "onResume",
    returnType = "V",
    parameters = emptyList(),
)

package app.onlynazril.patches.tiktok.streakrenew

import app.morphe.patcher.Fingerprint
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.reference.FieldReference

/** The streak model the hook reads: real-named, its day count lives in `streak`. */
internal const val STREAK_DATA =
    "Lcom/ss/android/ugc/aweme/im/streak/api/StreakData;"

/** The streak service that renders the day count in the conversation, real-named as well. */
private const val STREAK_SERVICE =
    "Lcom/ss/android/ugc/aweme/im/streak/impl/StreakService;"

private const val CONVERSATION =
    "Lcom/bytedance/im/core/conversation/core/model/Conversation;"

/**
 * The streak count render: `(Conversation, String) -> streak result` on the real-named service.
 *
 * The method branches on the scene strings (`streak_remind`, `streak_restore`, ...) and, for the
 * ended-with-count branch, reads `StreakData.streak` once and formats it through
 * `getQuantityString`. That single field read is the anchor: it is the only place in the method
 * the count is shown, so the patch replaces exactly that read and nothing else.
 */
internal val StreakCountRenderFingerprint = Fingerprint(
    definingClass = STREAK_SERVICE,
    parameters = listOf(CONVERSATION, "Ljava/lang/String;"),
    custom = { method, _ ->
        val instructions = method.implementation?.instructions ?: return@Fingerprint false
        var readsStreakCount = false
        var seenRemindScene = false
        for (instruction in instructions) {
            val reference = (instruction as? ReferenceInstruction)?.reference ?: continue
            if (reference is FieldReference &&
                reference.definingClass == STREAK_DATA &&
                reference.name == "streak"
            ) {
                readsStreakCount = true
            }
            if (reference.toString().contains("streak_remind")) seenRemindScene = true
        }
        readsStreakCount && seenRemindScene
    },
)

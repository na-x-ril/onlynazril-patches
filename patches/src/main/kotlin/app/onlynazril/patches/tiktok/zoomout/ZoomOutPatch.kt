package app.onlynazril.patches.tiktok.zoomout

import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.extensions.InstructionExtensions.addInstructionsWithLabels
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patches.tiktok.shared.requireLocals
import app.morphe.util.findMutableMethodOf
import app.onlynazril.patches.shared.Constants.COMPATIBILITY_TIKTOK

private const val PATCH = "Zoom out video"
private const val BRIDGE = "Lapp/onlynazril/extension/tiktok/zoomout/ZoomOutBridge;"

/**
 * Fits the whole video frame into the player through TikTok's own adaptation pipeline.
 *
 * TikTok decides the video's layout in its adaptation handlers: a threshold operator marks the
 * frame FIT or CROP, and a result builder turns that operator plus the container and video sizes
 * into the final width and height. The patch hooks both points by shape. The threshold answer is
 * forced to FIT, and the builder answer is recomputed as the largest frame that fits inside the
 * container while keeping the video's aspect ratio. The app then lays out its own wrapper and
 * player surface at that size, so pinch zoom and its reset work inside the fitted layout instead
 * of overwriting a scale set outside the layout.
 *
 * The bridge returns null while the Tweaks switch is off, or when it cannot read the operator
 * types, and the app's own answer runs unchanged. No obfuscated class or method name is written
 * down: the two signatures are the anchors, and the operator class names used by the bridge are
 * real-named model classes.
 */
@Suppress("unused")
val tiktokZoomOutVideoPatch = bytecodePatch(
    name = PATCH,
    description = "Fits each video's whole frame inside the player instead of center-cropping " +
        "it, using TikTok's own layout adaptation, so pinch zoom resets back to the fitted frame. " +
        "Tweaks can shrink that fitted frame further and anchor it at the top, center, or bottom (top by default). On by default.",
    default = true,
) {
    compatibleWith(COMPATIBILITY_TIKTOK)

    extendWith("extensions/tiktok.mpe")

    execute {
        val threshold = AdaptionThresholdFingerprint.matchAllOrNull().orEmpty()
        if (threshold.size != 1) {
            throw PatchException(
                "$PATCH: expected one adaption threshold method, found ${threshold.size}.",
            )
        }
        val thresholdMatch = threshold.single()
        val mutableThreshold = mutableClassDefBy(thresholdMatch.originalClassDef)
            .findMutableMethodOf(thresholdMatch.originalMethod)
        mutableThreshold.requireLocals(PATCH, 1)
        mutableThreshold.addInstructionsWithLabels(
            0,
            """
                invoke-static/range {p0 .. p5}, $BRIDGE->fitThreshold(FFIIII)Ljava/lang/Object;
                move-result-object v0
                if-eqz v0, :morphe_zoomout_threshold_keep
                check-cast v0, $THRESHOLD_RESULT_OPERATOR
                return-object v0
                :morphe_zoomout_threshold_keep
                nop
            """.trimIndent(),
        )

        val result = AdaptionResultFingerprint.matchAllOrNull().orEmpty()
        if (result.size != 1) {
            throw PatchException(
                "$PATCH: expected one adaption result builder, found ${result.size}.",
            )
        }
        val resultMatch = result.single()
        val mutableResult = mutableClassDefBy(resultMatch.originalClassDef)
            .findMutableMethodOf(resultMatch.originalMethod)
        mutableResult.requireLocals(PATCH, 1)
        mutableResult.addInstructionsWithLabels(
            0,
            """
                invoke-static/range {p0 .. p4}, $BRIDGE->fitAdaptionResult(IIIILjava/lang/Object;)Ljava/lang/Object;
                move-result-object v0
                if-eqz v0, :morphe_zoomout_result_keep
                check-cast v0, $VIDEO_ADAPTION_RESULT
                return-object v0
                :morphe_zoomout_result_keep
                nop
            """.trimIndent(),
        )

        val apply = AdaptionApplyFingerprint.matchAllOrNull().orEmpty()
        if (apply.size != 1) {
            throw PatchException(
                "$PATCH: expected one adaption apply method, found ${apply.size}.",
            )
        }
        val applyMatch = apply.single()
        val mutableApply = mutableClassDefBy(applyMatch.originalClassDef)
            .findMutableMethodOf(applyMatch.originalMethod)
        mutableApply.addInstructions(
            0,
            """
                invoke-static/range {p0 .. p1}, $BRIDGE->adjustApply(Landroid/view/View;Ljava/lang/Object;)Ljava/lang/Object;
                move-result-object v0
                if-eqz v0, :morphe_zoomout_apply_keep
                move-object p1, v0
                :morphe_zoomout_apply_keep
                nop
            """.trimIndent(),
        )
    }
}

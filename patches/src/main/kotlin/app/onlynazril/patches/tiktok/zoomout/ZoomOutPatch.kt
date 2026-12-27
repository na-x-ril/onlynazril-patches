package app.onlynazril.patches.tiktok.zoomout

import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.extensions.InstructionExtensions.addInstructionsWithLabels
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.util.proxy.mutableTypes.MutableMethod
import app.morphe.patches.tiktok.shared.requireLocals
import app.morphe.patcher.util.findMutableMethodOf
import app.morphe.util.implementationOrPatchException
import app.onlynazril.patches.shared.Constants.COMPATIBILITY_TIKTOK
import app.onlynazril.patches.tiktok.shared.injectBeforeReturn
import app.onlynazril.patches.tiktok.shared.returnIndexesDescending
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.reference.MethodReference

private const val PATCH = "Zoom out video"
private const val BRIDGE = "Lapp/onlynazril/extension/tiktok/zoomout/ZoomOutBridge;"
private const val PHOTO_HOLDER =
    "Lcom/ss/android/ugc/aweme/ui/feed/subphoto/holders/SmartImagePhotoViewHolderV2;"

/** Sends every returned adaption result through the bridge so direct results get scaled too. */
private fun MutableMethod.hookResultReturns(label: String) {
    val returns = implementationOrPatchException(PATCH).instructions
        .withIndex()
        .filter { it.value.opcode == Opcode.RETURN_OBJECT }
        .map { it.index to (it.value as OneRegisterInstruction).registerA }
        .sortedByDescending { it.first }
    if (returns.isEmpty()) {
        throw PatchException("$PATCH: $label returns no result.")
    }
    for ((index, register) in returns) {
        if (register > 15) {
            throw PatchException(
                "$PATCH: $label returns in v$register, too high for a four-bit invoke.",
            )
        }
        addInstructions(
            index,
            """
                invoke-static {v$register}, $BRIDGE->rescaleResult(Ljava/lang/Object;)Ljava/lang/Object;
                move-result-object v$register
                check-cast v$register, $VIDEO_ADAPTION_RESULT
            """.trimIndent(),
        )
    }
}

private fun MutableMethod.injectPhotoRefreshBeforeReturns(body: String) {
    val returns = returnIndexesDescending(PATCH, Opcode.RETURN_VOID)
    if (returns.isEmpty()) {
        throw PatchException("$PATCH: $definingClass->$name has no return-void to hook.")
    }
    for (index in returns) {
        injectBeforeReturn(index, body)
    }
}

/**
 * Fits whole video and photo posts into the player through TikTok's own layout paths.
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
 * types, and the app's own answer runs unchanged. Photo-mode views share the same controls
 * through the real-named SmartImagePhotoViewHolderV2, matched by method shape. No obfuscated
 * class or method name is written down.
 */
@Suppress("unused")
val tiktokZoomOutVideoPatch = bytecodePatch(
    name = PATCH,
    description = "Fits each video and photo post inside the player instead of center-cropping " +
        "it, using TikTok's own layout adaptation, so pinch zoom resets back to the fitted frame. " +
        "Tweaks can shrink that fitted frame further and anchor it at the top, center, or bottom " +
        "(top by default). On by default.",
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

        val legacyThreshold = LegacyThresholdResultFingerprint.matchAllOrNull().orEmpty()
        if (legacyThreshold.size != 1) {
            throw PatchException(
                "$PATCH: expected one legacy threshold handler, found ${legacyThreshold.size}.",
            )
        }
        val legacyMatch = legacyThreshold.single()
        mutableClassDefBy(legacyMatch.originalClassDef)
            .findMutableMethodOf(legacyMatch.originalMethod)
            .hookResultReturns("the legacy threshold handler")

        val geometryMatches = TransitionGeometryFingerprint.matchAllOrNull().orEmpty()
        if (geometryMatches.size != 1) {
            throw PatchException(
                "$PATCH: expected one transition geometry method, found ${geometryMatches.size}.",
            )
        }
        val geometryMatch = geometryMatches.single()
        val geometryType = geometryMatch.originalMethod.returnType.toString()
        val geometryClass = geometryMatch.originalMethod.definingClass
        val geometryName = geometryMatch.originalMethod.name
        val geometryParameters = geometryMatch.originalMethod.parameterTypes
        val mutableGeometry = mutableClassDefBy(geometryMatch.originalClassDef)
            .findMutableMethodOf(geometryMatch.originalMethod)
        mutableGeometry.requireLocals(PATCH, 6)
        mutableGeometry.addInstructionsWithLabels(
            0,
            """
                const-class v5, $geometryType
                move v0, p0
                move v1, p1
                move v2, p2
                move v3, p3
                move v4, p4
                invoke-static/range {v0 .. v5}, $BRIDGE->buildTransitionGeometry(IIIIILjava/lang/Class;)Ljava/lang/Object;
                move-result-object v0
                if-eqz v0, :morphe_zoomout_geometry_keep
                check-cast v0, $geometryType
                return-object v0
                :morphe_zoomout_geometry_keep
                nop
            """.trimIndent(),
        )

        val animationMatches = TransitionAnimationFingerprint.matchAllOrNull().orEmpty()
        if (animationMatches.size != 1) {
            throw PatchException(
                "$PATCH: expected one transition animation callback, found ${animationMatches.size}.",
            )
        }
        val animationMatch = animationMatches.single()
        val mutableAnimation = mutableClassDefBy(animationMatch.originalClassDef)
            .findMutableMethodOf(animationMatch.originalMethod)
        val animationInstructions = mutableAnimation
            .implementationOrPatchException(PATCH).instructions
        val geometryCalls = animationInstructions.withIndex()
            .filter { (_, instruction) ->
                val reference = (instruction as? ReferenceInstruction)?.reference
                    as? MethodReference ?: return@filter false
                reference.definingClass == geometryClass &&
                    reference.name == geometryName &&
                    reference.parameterTypes == geometryParameters
            }
            .map { it.index }
        if (geometryCalls.size != 3) {
            throw PatchException(
                "$PATCH: expected three transition geometry calls, found ${geometryCalls.size}.",
            )
        }
        val targetCallIndex = geometryCalls.last()
        val resultIndex = targetCallIndex + 1
        val resultOpcode = animationInstructions.elementAt(resultIndex).opcode
        if (resultOpcode != Opcode.MOVE_RESULT_OBJECT) {
            throw PatchException(
                "$PATCH: the transition target call has no move-result-object.",
            )
        }
        mutableAnimation.addInstructions(
            resultIndex + 1,
            "invoke-static {}, $BRIDGE->endTransitionTarget()V",
        )
        mutableAnimation.addInstructions(
            targetCallIndex,
            "invoke-static {}, $BRIDGE->beginTransitionTarget()V",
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

        val photoImage = PhotoImageFingerprint.matchAllOrNull().orEmpty()
        if (photoImage.size != 1) {
            throw PatchException(
                "$PATCH: expected one photo image apply method, found ${photoImage.size}.",
            )
        }
        val photoImageMatch = photoImage.single()
        val mutablePhotoImage = mutableClassDefBy(photoImageMatch.originalClassDef)
            .findMutableMethodOf(photoImageMatch.originalMethod)
        mutablePhotoImage.requireLocals(PATCH, 3)
        mutablePhotoImage.injectPhotoRefreshBeforeReturns(
            """
                move-object/from16 v0, p0
                invoke-virtual {v0}, $PHOTO_HOLDER->getImageView()Landroid/view/View;
                move-result-object v0
                move/from16 v1, p1
                move/from16 v2, p2
                invoke-static {v0, v1, v2}, $BRIDGE->onPhotoImage(Landroid/view/View;II)V
            """.trimIndent(),
        )

        val photoTouches = listOf(
            PhotoScaleTypeFingerprint.matchAllOrNull().orEmpty(),
            PhotoScaleResetFingerprint.matchAllOrNull().orEmpty(),
        )
        for (matches in photoTouches) {
            if (matches.size != 1) {
                throw PatchException(
                    "$PATCH: expected one photo scale-type refresh method, found ${matches.size}.",
                )
            }
            val match = matches.single()
            val mutablePhoto = mutableClassDefBy(match.originalClassDef)
                .findMutableMethodOf(match.originalMethod)
            mutablePhoto.requireLocals(PATCH, 1)
            mutablePhoto.injectPhotoRefreshBeforeReturns(
                """
                    move-object/from16 v0, p0
                    invoke-virtual {v0}, $PHOTO_HOLDER->getImageView()Landroid/view/View;
                    move-result-object v0
                    invoke-static {v0}, $BRIDGE->refreshPhotoImage(Landroid/view/View;)V
                """.trimIndent(),
            )
        }
    }
}

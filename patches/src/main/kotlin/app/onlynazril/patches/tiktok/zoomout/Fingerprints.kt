package app.onlynazril.patches.tiktok.zoomout

import app.morphe.patcher.Fingerprint

internal const val VIDEO_ADAPTION_RESULT =
    "Lcom/ss/android/ugc/aweme/videoadaption/adaptionparams/VideoAdaptionResult;"

internal const val THRESHOLD_RESULT_OPERATOR =
    "Lcom/ss/android/ugc/aweme/videoadaption/adaptionparams/resultoperator/" +
        "ThresholdAdaptionResultOperator;"

private const val INT = "I"
private const val FLOAT = "F"

/**
 * The threshold decision: `(float, float, int, int, int, int) -> ThresholdAdaptionResultOperator`.
 *
 * The holder class is obfuscated and renames every build (`X.08TS` on 48.2.4). The method is
 * static and returns the real-named operator; no other static method in the bundle takes two
 * floats followed by four ints and answers that operator, so the signature is the anchor.
 */
internal val AdaptionThresholdFingerprint = Fingerprint(
    returnType = THRESHOLD_RESULT_OPERATOR,
    isStatic = true,
    parameters = listOf(FLOAT, FLOAT, INT, INT, INT, INT),
    custom = { method, _ -> method.implementation != null },
)

/**
 * The result builder: `(int, int, int, int, operator) -> VideoAdaptionResult`.
 *
 * This is where the adaption pipeline turns the container size, the video's own width and height,
 * and the threshold operator into the final layout dimensions. The operator parameter is an
 * obfuscated interface, so it is matched by shape: four ints followed by a reference type, on a
 * static method returning the real-named result. No other method in the bundle has that shape.
 */
internal val AdaptionResultFingerprint = Fingerprint(
    returnType = VIDEO_ADAPTION_RESULT,
    isStatic = true,
    custom = { method, _ ->
        val parameters = method.parameterTypes.map(CharSequence::toString)
        parameters.size == 5 &&
            parameters[0] == INT &&
            parameters[1] == INT &&
            parameters[2] == INT &&
            parameters[3] == INT &&
            parameters[4].startsWith("L") &&
            method.implementation != null
    },
)

private const val VIEW = "Landroid/view/View;"
private const val FUNCTION0 = "Lkotlin/jvm/functions/Function0;"

/**
 * Applies an adaptation result to a view: `(View, VideoAdaptionResult, Function0) -> void`.
 *
 * The function type is a Kotlin lambda passed by the cell; the method sets the view's layout
 * dimensions and translation. The bridge can replace the result before it is applied and tracks
 * the view so scale and vertical-position changes update the live feed without reopening the app.
 */
internal val AdaptionApplyFingerprint = Fingerprint(
    returnType = "V",
    isStatic = true,
    custom = { method, _ ->
        val parameters = method.parameterTypes.map(CharSequence::toString)
        parameters.size == 3 &&
            parameters[0] == VIEW &&
            parameters[1] == VIDEO_ADAPTION_RESULT &&
            parameters[2] == FUNCTION0 &&
            method.implementation != null
    },
)

private const val PHOTO_HOLDER =
    "Lcom/ss/android/ugc/aweme/ui/feed/subphoto/holders/SmartImagePhotoViewHolderV2;"

/**
 * The photo-mode image apply method: `(int, int, Bitmap, boolean, boolean) -> void`.
 *
 * The holder is real-named; the method name is obfuscated, so only its shape and holder are
 * matched. It receives the source image dimensions that the bridge needs to fit the photo.
 */
internal val PhotoImageFingerprint = Fingerprint(
    definingClass = PHOTO_HOLDER,
    returnType = "V",
    custom = { method, _ ->
        val parameters = method.parameterTypes.map(CharSequence::toString)
        parameters.size == 5 &&
            parameters[0] == INT &&
            parameters[1] == INT &&
            parameters[2] == "Landroid/graphics/Bitmap;" &&
            parameters[3] == "Z" &&
            parameters[4] == "Z" &&
            method.implementation != null
    },
)

/**
 * The photo scale-type updater: `(long, boolean) -> void`. It can switch the image back to a
 * crop after the first apply, so the bridge refreshes the fitted scale type on every return.
 */
internal val PhotoScaleTypeFingerprint = Fingerprint(
    definingClass = PHOTO_HOLDER,
    returnType = "V",
    custom = { method, _ ->
        val parameters = method.parameterTypes.map(CharSequence::toString)
        parameters.size == 2 &&
            parameters[0] == "J" &&
            parameters[1] == "Z" &&
            method.implementation != null
    },
)

/** The photo scale-type reset: `(long) -> void`, called after pinch zoom resets. */
internal val PhotoScaleResetFingerprint = Fingerprint(
    definingClass = PHOTO_HOLDER,
    returnType = "V",
    custom = { method, _ ->
        val parameters = method.parameterTypes.map(CharSequence::toString)
        parameters.size == 1 &&
            parameters[0] == "J" &&
            method.implementation != null
    },
)

package app.onlynazril.patches.tiktok.zoomout

import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.util.findMutableMethodOf
import app.onlynazril.patches.shared.Constants.COMPATIBILITY_TIKTOK
import app.onlynazril.patches.tiktok.shared.returnIndexesDescending
import com.android.tools.smali.dexlib2.Opcode

private const val PATCH = "Zoom out video"
private const val BRIDGE = "Lapp/onlynazril/extension/tiktok/zoomout/ZoomOutBridge;"

private const val FEED_PLAYER_VIEW =
    "Lcom/ss/android/ugc/aweme/feed/adapter/playerview/FeedVideoPlayerView;"
private const val BASE_FEED_PAGE_PARAMS =
    "Lcom/ss/android/ugc/aweme/feed/model/BaseFeedPageParams;"
private const val VIEW_GROUP = "Landroid/view/ViewGroup;"

/**
 * Scales the feed player's container so the whole frame is visible.
 *
 * TikTok renders a video center-cropped into the player surface, so on a screen whose aspect
 * ratio differs from the video's, the overflow is cut off. The bridge instead scales the
 * container the player was built in by the smallest factor that fits the frame inside the
 * container: the shrink is computed per item from the container's measured size and the
 * video's own width and height, so a portrait video on a matching screen is not shrunk at
 * all, and no fixed factor is baked in for one device's aspect ratio.
 *
 * The hook sits at the feed player view's constructor exit. The class is real-named; the
 * constructor is matched by shape (a `(ViewGroup, params)` constructor, exactly one in the
 * class) because the params type is obfuscated and renames per build. The params type is
 * checked to carry the real-named `BaseFeedPageParams`, which is where the bridge reads the
 * video's width and height from at runtime. Nothing else about the player is touched: the
 * pinch gesture scales the content inside this container, so the two scales multiply rather
 * than overwrite each other.
 */
@Suppress("unused")
val tiktokZoomOutVideoPatch = bytecodePatch(
    name = PATCH,
    description = "Zooms each video out only as much as this screen's aspect ratio requires, " +
        "so the whole frame is visible instead of center-cropped. On by default; the switch " +
        "is in Tweaks.",
    default = true,
) {
    compatibleWith(COMPATIBILITY_TIKTOK)

    extendWith("extensions/tiktok.mpe")

    execute {
        val playerClass = classDefByOrNull(FEED_PLAYER_VIEW)
            ?: throw PatchException("$PATCH: the feed player view was not found.")
        val constructors = playerClass.methods.filter { method ->
            method.name == "<init>" &&
                method.parameterTypes.size == 2 &&
                method.parameterTypes[0] == VIEW_GROUP
        }
        if (constructors.size != 1) {
            throw PatchException(
                "$PATCH: expected one (ViewGroup, params) constructor in $FEED_PLAYER_VIEW, " +
                    "found ${constructors.size}.",
            )
        }
        val constructor = constructors.single()
        val paramsType = constructor.parameterTypes[1].toString()
        val paramsClass = classDefByOrNull(paramsType)
            ?: throw PatchException(
                "$PATCH: the player view's params type $paramsType was not found.",
            )
        if (paramsClass.fields.none { field -> field.type == BASE_FEED_PAGE_PARAMS }) {
            throw PatchException(
                "$PATCH: ${paramsClass.type} carries no $BASE_FEED_PAGE_PARAMS field.",
            )
        }

        val mutableConstructor = mutableClassDefBy(FEED_PLAYER_VIEW)
            .findMutableMethodOf(constructor)
        val returns = mutableConstructor.returnIndexesDescending(PATCH, Opcode.RETURN_VOID)
        if (returns.isEmpty()) {
            throw PatchException("$PATCH: the player view's constructor returns no void.")
        }
        // p0 is this: at every return the player view exists with its container and params
        // in place, and the bridge reads both off it by reflection.
        returns.forEach { index ->
            mutableConstructor.addInstructions(
                index,
                "invoke-static {p0}, $BRIDGE->onPlayerViewCreated(Ljava/lang/Object;)V",
            )
        }
    }
}

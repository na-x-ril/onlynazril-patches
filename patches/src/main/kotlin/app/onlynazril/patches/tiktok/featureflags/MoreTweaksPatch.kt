package app.onlynazril.patches.tiktok.featureflags

import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.util.findMutableMethodOf
import app.onlynazril.patches.shared.Constants.COMPATIBILITY_TIKTOK

private const val PATCH = "More tweaks"
private const val BRIDGE = "Lapp/onlynazril/extension/tiktok/feedsearch/FeedSearchBridge;"
private const val SEAMLESS_SEARCH = "search_detail_seamless_transition_v1"

/**
 * Extra tweaks that work by changing TikTok's own feature flags.
 *
 * Currently this forces avatar alignment on the left (boolean), keeps the seamless search
 * transition (boolean) and the shorter video-opening transition (int) flags on while their
 * switches under More tweaks are on. Only the boolean and int getters of the AB class are hooked;
 * other flag types are not recorded or overridden here.
 */
@Suppress("unused")
val tiktokMoreTweaksPatch = bytecodePatch(
    name = PATCH,
    description = "Adds extra tweaks backed by TikTok's feature flags: avatar alignment on the " +
        "left, a shorter video-opening transition and the smoother search transition.",
    default = true,
) {
    compatibleWith(COMPATIBILITY_TIKTOK)

    extendWith("extensions/tiktok.mpe")

    execute {
        val classes = findAbClasses(PATCH)
        for (ab in classes) {
            val mutable = mutableClassDefBy(ab.type)
            val booleanGetter = ab.methods.singleOrNull { it.matches(BOOLEAN) }
                ?: throw PatchException("$PATCH: TikTok's AB boolean getter was not found.")
            hookReturns(
                mutable.findMutableMethodOf(booleanGetter),
                booleanGetter,
                BOOLEAN,
                Hook("moreTweaksBoolean", "(Ljava/lang/String;Z)Z", BRIDGE),
                PATCH,
            )
            val intGetter = ab.methods.singleOrNull { it.matches(INT) }
                ?: throw PatchException("$PATCH: TikTok's AB int getter was not found.")
            hookReturns(
                mutable.findMutableMethodOf(intGetter),
                intGetter,
                INT,
                Hook("moreTweaksInt", "(Ljava/lang/String;I)I", BRIDGE),
                PATCH,
            )
        }
    }
}

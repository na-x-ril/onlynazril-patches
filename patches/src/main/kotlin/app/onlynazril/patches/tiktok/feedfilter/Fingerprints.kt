package app.onlynazril.patches.tiktok.feedfilter

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.fieldAccess
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.reference.MethodReference

internal const val FEED_FILTER_CLASS =
    "Lapp/onlynazril/extension/tiktok/feedfilter/FeedFilter;"
internal const val FEED_ITEM_LIST = "Lcom/ss/android/ugc/aweme/feed/model/FeedItemList;"
internal const val FOLLOW_FEED_LIST =
    "Lcom/ss/android/ugc/aweme/follow/presenter/FollowFeedList;"
internal const val FOLLOW_PRESENTER_DATA_FIELD = "mData"

/**
 * Every list that becomes a page's items , the generic model, shared by the profile, search and
 * repost lists as well as the feed. Only the ad filter runs here; a count range would hide a
 * profile owner's own posts, but an item marked as an ad belongs nowhere.
 *
 * Matched on the field it writes as well as on its name: this is a real-named model accessor, and
 * the write to `items` is what makes it the setter being hooked rather than a namesake.
 */
internal val FeedItemListSetItemsFingerprint = Fingerprint(
    definingClass = FEED_ITEM_LIST,
    name = "setItems",
    returnType = "V",
    parameters = listOf("Ljava/util/List;"),
    filters = listOf(
        fieldAccess(
            definingClass = FEED_ITEM_LIST,
            name = "items",
            opcode = Opcode.IPUT_OBJECT,
        ),
    ),
)

/**
 * The search results page entry. `setRequestId` walks `mItems` and hands the request id to every
 * card, so it runs for every results page before the cards are rendered. Hooked at entry to drop
 * ads from `mItems` in place.
 */
internal const val SEARCH_MIX_FEED_LIST =
    "Lcom/ss/android/ugc/aweme/search/pages/result/topsearch/core/model/SearchMixFeedList;"

internal val SearchMixFeedListFingerprint = Fingerprint(
    definingClass = SEARCH_MIX_FEED_LIST,
    name = "setRequestId",
    returnType = "V",
    parameters = listOf("Ljava/lang/String;"),
    filters = listOf(
        fieldAccess(
            definingClass = SEARCH_MIX_FEED_LIST,
            name = "mItems",
            opcode = Opcode.IGET_OBJECT,
        ),
    ),
)

/**
 * The search chunk patch applier: `(Object root, List<ChunkPatch> patches) -> boolean`. The
 * server can add an ad card through a `data/<index>` chunk patch after the response hooks have
 * already run, so the root list is filtered again before this returns.
 */
internal val SearchChunkPatchApplyFingerprint = Fingerprint(
    returnType = "Z",
    parameters = listOf("Ljava/lang/Object;", "Ljava/util/List;"),
    strings = listOf("reorder", "replace"),
    custom = { method, _ -> method.implementation != null },
)

/**
 * The page's copy , the write to `items` that is not a setter call. Hooked for the ad filter only,
 * for the same reason as the setter above.
 */
internal val FeedItemListCloneFingerprint = Fingerprint(
    definingClass = FEED_ITEM_LIST,
    name = "clone",
    returnType = FEED_ITEM_LIST,
    parameters = emptyList(),
)

/**
 * The feed panel's insert callback: `(int, String, List)`. The name moves between builds
 * (`yX2` on 47.7.1, `xX2` on 47.7.2, `zX2` on 47.7.3), so only the real-named panel class and the
 * shape are matched. The list is what `DataLayerAbility` hands over for an insert, including ads.
 */
internal val FeedPanelInsertFingerprint = Fingerprint(
    definingClass = "Lcom/ss/android/ugc/aweme/feed/panel/BaseListFragmentPanel;",
    returnType = "V",
    parameters = listOf("I", "Ljava/lang/String;", "Ljava/util/List;"),
    custom = { method, _ -> method.implementation != null },
)

/**
 * The direct survey-card insert on the same panel. It does not pass through the callback above:
 * it builds the event itself and inserts a singleton list whose source is the literal
 * `"survey_card"`. The method name moves, so the literal is the anchor.
 */
internal val FeedPanelSurveyFingerprint = Fingerprint(
    definingClass = "Lcom/ss/android/ugc/aweme/feed/panel/BaseListFragmentPanel;",
    returnType = "V",
    parameters = listOf("I", "Lcom/ss/android/ugc/aweme/feed/model/Aweme;"),
    strings = listOf("survey_card"),
)

/**
 * The Following feed cache loader parses a `FollowFeedList` with Gson, which sets its fields
 * reflectively and bypasses `setItems`. The parser is the method returning that model and calling
 * Gson; filtering on its return catches cached items before the presenter reads them.
 */
internal val FollowingCacheLoadFingerprint = Fingerprint(
    returnType = FOLLOW_FEED_LIST,
    custom = { method, _ ->
        val instructions = method.implementation?.instructions ?: return@Fingerprint false
        var usesGson = false
        for (instruction in instructions) {
            val reference = (instruction as? ReferenceInstruction)?.reference
                as? MethodReference ?: continue
            if (reference.definingClass == "Lcom/google/gson/Gson;") usesGson = true
        }
        usesGson
    },
)

/**
 * The Following presenter's response handler: `(FollowFeedList) -> void`. It mutates the parsed
 * response after the first setter pass, adds live and history entries, then publishes the list
 * through `mData`. The method also checks live rooms and calls `FollowFeedList.setItems`.
 */
internal val FollowingResponseFingerprint = Fingerprint(
    returnType = "V",
    parameters = listOf(FOLLOW_FEED_LIST),
    custom = { method, _ ->
        val instructions = method.implementation?.instructions ?: return@Fingerprint false
        var callsSetItems = false
        var checksLive = false
        for (instruction in instructions) {
            val reference = (instruction as? ReferenceInstruction)?.reference
                as? MethodReference ?: continue
            if (reference.definingClass == FOLLOW_FEED_LIST && reference.name == "setItems") {
                callsSetItems = true
            }
            if (reference.definingClass ==
                "Lcom/ss/android/ugc/aweme/feed/model/live/LiveRoomStruct;" &&
                reference.name == "isValid"
            ) {
                checksLive = true
            }
        }
        callsSetItems && checksLive
    },
)

/**
 * The home pager model's own method names. The class that carries all four is the recommend feed's
 * presenter/model, and its page entry is the only one the filter may hook; the shared base class is
 * used by every presenter in the app, and hooking that filtered screens it has nothing to do with.
 */
internal const val PAGER_MODEL_GET_ITEMS = "getItems"
internal const val PAGER_MODEL_GET_COUNT = "getListCount"
internal const val PAGER_MODEL_INSERT = "insertItemList"
internal const val PAGER_MODEL_SET = "setItems"
internal val PAGER_MODEL_METHODS = listOf(
    PAGER_MODEL_GET_ITEMS,
    PAGER_MODEL_GET_COUNT,
    PAGER_MODEL_INSERT,
    PAGER_MODEL_SET,
)

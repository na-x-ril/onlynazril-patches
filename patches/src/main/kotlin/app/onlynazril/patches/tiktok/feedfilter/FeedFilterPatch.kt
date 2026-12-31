package app.onlynazril.patches.tiktok.feedfilter

import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.extensions.InstructionExtensions.addInstructionsWithLabels
import app.morphe.patcher.extensions.InstructionExtensions.getInstruction
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.util.proxy.mutableTypes.MutableMethod
import app.morphe.patches.tiktok.shared.guardAtEntry
import app.morphe.patches.tiktok.shared.requireLocals
import app.morphe.patcher.util.cloneMutable
import app.morphe.patcher.util.findMutableMethodOf
import app.morphe.util.implementationOrPatchException
import app.morphe.util.superclassChain
import app.onlynazril.patches.shared.Constants.COMPATIBILITY_TIKTOK
import app.onlynazril.patches.tiktok.featureflags.Hook
import app.onlynazril.patches.tiktok.featureflags.hookBooleanAndIntGetters
import app.onlynazril.patches.tiktok.featureflags.hookSettingsManagerBoolean
import app.onlynazril.patches.tiktok.shared.parameterLabel
import app.onlynazril.patches.tiktok.shared.returnIndexesDescending
import com.android.tools.smali.dexlib2.AccessFlags
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.Method
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.instruction.TwoRegisterInstruction
import com.android.tools.smali.dexlib2.iface.reference.FieldReference
import com.android.tools.smali.dexlib2.iface.reference.MethodReference
import com.android.tools.smali.dexlib2.iface.reference.StringReference

/**
 * Drops ads, survey cards, LIVE items, drama videos, TikTok Shop posts and out-of-range videos from the feed page.
 *
 * Two hooks, both before an item can reach a list the pager counts:
 *
 *  1. the fetch's return: the full filter, after the app has merged its preloaded ads into the page.
 *     A one-item page is filtered like any other, because the page TikTok shows at launch is
 *     exactly one item and exempting it left that video on screen regardless of the switches;
 *  2. \`FeedItemList#setItems\` and \`#clone\`: the **ad filter only**. The generic page model is
 *     shared with the profile, search and repost lists, where a count range would hide the profile
 *     owner's own posts.
 *
 * The panel's insert callback and the direct survey insert handle the card paths that never touch
 * the page.
 *
 * Nothing is wrapped and nothing is removed after it has entered a list: that shift positions the
 * pager holds, and refusing the last item empties the feed, which the app draws as its own error
 * view. The docs keep both attempts for the next reader.
 */
@Suppress("unused")
val tiktokFeedFilterPatch = bytecodePatch(
    name = "Feed filter",
    description = "Removes ads, promotional-music posts, survey cards, LIVE items, drama videos, " +
        "TikTok Shop posts, and videos outside a view- or like-count range from the feed. Each part " +
        "has a switch in Tweaks; ads and TikTok Shop posts are on by default, survey, LIVE and drama are off.",
    default = true,
) {
    compatibleWith(COMPATIBILITY_TIKTOK)

    extendWith("extensions/tiktok.mpe")

    execute {
        hookBooleanAndIntGetters(
            "Feed filter",
            Hook("adsBoolean", "(Ljava/lang/String;Z)Z", FEED_FILTER_CLASS),
            Hook("adsInt", "(Ljava/lang/String;I)I", FEED_FILTER_CLASS),
        )
        hookSettingsManagerBoolean(
            "Feed filter",
            Hook("adsBoolean", "(Ljava/lang/String;Z)Z", FEED_FILTER_CLASS),
        )

        // The page's entry to the presenter: the one point every page passes before it is copied
        // into a list, and the only place the full filter runs. The fetch return is not used: its
        // hook never fired on 47.9.3 (zero lines in every session).
        //
        // It is scoped to the **home** presenter, and that is the whole reason for the shape below.
        // Hooking the shared base class filtered every presenter in the app: the log showed another
        // screen (`X.0OKB`) losing every item of every page to the drama filter. The home presenter
        // is the class that carries the pager model's own methods (`getItems`, `getListCount`,
        // `insertItemList`, `setItems`); its `(FeedItemList) -> void` override is its own page entry,
        // so other presenters never reach this hook.
        var pageHooks = 0
        var pagerType: String? = null
        classDefForEach { classDef ->
            val names = classDef.methods.map { it.name }.toSet()
            if (!names.containsAll(PAGER_MODEL_METHODS)) return@classDefForEach
            val handler = classDef.methods.firstOrNull { method ->
                method.name == "handleData" &&
                    method.parameterTypes == listOf("Ljava/lang/Object;") &&
                    method.implementation != null
            } ?: return@classDefForEach
            // `handleData` has no spare local: its regs=2 means v0 is `this` and v1 is the page.
            // One added register keeps both parameters intact while giving the filter call a
            // boolean result, so an emptied page can return before the pager publishes it.
            val mutableClass = mutableClassDefBy(classDef)
            val original = mutableClass.findMutableMethodOf(handler)
            val cloned = handler.cloneMutable(additionalRegisters = 1)
            mutableClass.methods.apply {
                remove(original)
                add(cloned)
            }
            cloned.addInstructionsWithLabels(
                2,
                // After the clone's parameter moves, v0 holds `this` and v1 holds the page;
                // the new p0 no longer points at `this`, so the call names v1 and v0 directly.
                """
                    invoke-static {v1, v0}, $FEED_FILTER_CLASS->filterPage(Ljava/lang/Object;Ljava/lang/Object;)Z
                    move-result v2
                    if-eqz v2, :morphe_feed_continue
                    return-void
                    :morphe_feed_continue
                    nop
                """,
            )
            pagerType = classDef.type
            pageHooks++
        }
        if (pageHooks != 1) {
            throw PatchException(
                "Feed filter: expected one home page entry, found $pageHooks.",
            )
        }
        val sendRequest = superclassChain(pagerType!!)
            .mapNotNull { classDefByOrNull(it) }
            .flatMap { it.methods.asSequence() }
            .firstOrNull { method ->
                method.name == "sendRequest" &&
                    method.returnType == "Z" &&
                    method.parameterTypes == listOf("[Ljava/lang/Object;") &&
                    method.implementation != null
            } ?: throw PatchException(
            "Feed filter: the home pager model has no sendRequest(Object[]).",
        )
        val requestArgs = sendRequest.parameterLabel(0)
        mutableClassDefBy(sendRequest.definingClass).findMutableMethodOf(sendRequest)
            .addInstructions(
                0,
                "invoke-static {$requestArgs}, $FEED_FILTER_CLASS->" +
                    "captureRequest([Ljava/lang/Object;)V",
            )
        // The error view's retry runs the home feed component's own no-argument retry method. Keep
        // the component so an emptied page can invoke that same path instead of staying on the
        // error view.
        val feedComponent = classDefByOrNull(
            "Lcom/ss/android/ugc/aweme/feed/component/RecommendFeedComponent;",
        ) ?: throw PatchException("Feed filter: the home feed component was not found.")
        val componentCreate = feedComponent.methods.firstOrNull { method ->
            method.name == "onCreate" &&
                method.returnType == "V" &&
                method.parameterTypes.isEmpty() &&
                method.implementation != null
        } ?: throw PatchException("Feed filter: the home feed component has no onCreate.")
        mutableClassDefBy(feedComponent.type).findMutableMethodOf(componentCreate)
            .addInstructions(
                0,
                "invoke-static {p0}, $FEED_FILTER_CLASS->captureFeedComponent(Ljava/lang/Object;)V",
            )

        // The pager model reports success to its listeners after `handleData`. That callback is
        // what hides the loader and shows the error view, so while a retry is being scheduled the
        // success notification is skipped and the loading state stays up until the next page.
        var notifyHooks = 0
        superclassChain(pagerType).mapNotNull { classDefByOrNull(it) }
            .flatMap { it.methods.asSequence() }
            .filter { method ->
                method.name == "handleMsg" &&
                    method.returnType == "V" &&
                    method.parameterTypes == listOf("Landroid/os/Message;") &&
                    method.implementation != null
            }
            .forEach { handleMsg ->
                val callIndex = handleMsg.implementation!!.instructions.indexOfFirst { instruction ->
                    if (instruction !is ReferenceInstruction) return@indexOfFirst false
                    if (instruction.opcode != Opcode.INVOKE_VIRTUAL) return@indexOfFirst false
                    val reference = instruction.reference as? MethodReference ?: return@indexOfFirst false
                    reference.name == "handleData" &&
                        reference.parameterTypes == listOf("Ljava/lang/Object;")
                }
                if (callIndex < 0) return@forEach
                mutableClassDefBy(handleMsg.definingClass).findMutableMethodOf(handleMsg)
                    .addInstructionsWithLabels(
                        callIndex + 1,
                        """
                            invoke-static {p0}, $FEED_FILTER_CLASS->shouldSkipNotify(Ljava/lang/Object;)Z
                            move-result v0
                            if-eqz v0, :morphe_feed_notify_continue
                            return-void
                            :morphe_feed_notify_continue
                            nop
                        """,
                    )
                notifyHooks++
            }
        if (notifyHooks != 1) {
            throw PatchException(
                "Feed filter: expected one pager success notification, found $notifyHooks.",
            )
        }

        // Ads are the one thing a page hook cannot cover. An ad can be added straight into a list's
        // `ArrayList`, and the profile feed does exactly that: the log shows the ad rendered with no
        // page or setter line before it. Every storage that takes a list, and the adapter model
        // behind it, is wrapped at construction with an ads-only list. It refuses **ads only**: the
        // same storage backs the detail feed and a profile's own feed, where refusing a LIVE, drama
        // or out-of-range item drops the video the user just opened.
        val panel = classDefByOrNull(
            "Lcom/ss/android/ugc/aweme/feed/panel/BaseListFragmentPanel;",
        ) ?: throw PatchException("Feed filter: the feed panel was not found.")
        val adapter = panel.fields
            .mapNotNull { classDefByOrNull(it.type) }
            .firstOrNull { candidate ->
                candidate.methods.any {
                    it.name == "setData" && it.parameterTypes == listOf("Ljava/util/List;")
                } &&
                    candidate.methods.any { it.name == "getCount" && it.parameterTypes.isEmpty() } &&
                    candidate.methods.any { it.name == "getItem" && it.parameterTypes == listOf("I") }
            } ?: throw PatchException("Feed filter: the feed adapter was not found.")
        val adapterModel = adapter.fields
            .mapNotNull { classDefByOrNull(it.type) }
            .firstOrNull { candidate ->
                candidate.fields.any { it.type == "Ljava/util/ArrayList;" } &&
                    candidate.methods.any {
                        it.returnType == "Ljava/util/List;" && it.parameterTypes.isEmpty()
                    }
            } ?: throw PatchException("Feed filter: the adapter's item list was not found.")

        var wrapped = 0
        val mutableTarget = mutableClassDefBy(adapterModel)
        for (method in adapterModel.methods) {
            if (method.name != "<init>" || method.implementation == null) continue
            val mutableInit = mutableTarget.findMutableMethodOf(method)
            for (index in mutableInit.returnIndexesDescending("Feed filter", Opcode.RETURN_VOID)) {
                mutableInit.addInstructions(
                    index,
                    "invoke-static {p0}, $FEED_FILTER_CLASS->wrapStorage(Ljava/lang/Object;)V",
                )
            }
            wrapped++
        }
        if (wrapped == 0) {
            throw PatchException("Feed filter: the adapter list has no constructor to wrap.")
        }

        // The generic page model is shared with the profile, search and repost lists. Only the ad
        // filter is safe there: a like/view range would drop the profile owner's own posts, but an
        // item marked as an ad is not wanted on any surface.
        val setItems = FeedItemListSetItemsFingerprint.methodOrNull
            ?: throw PatchException("Feed filter: FeedItemList#setItems was not found.")
        setItems.addInstructions(
            0,
            "invoke-static {p1}, $FEED_FILTER_CLASS->filterGenericSet(Ljava/lang/Object;)V",
        )

        val clone = FeedItemListCloneFingerprint.methodOrNull
            ?: throw PatchException("Feed filter: FeedItemList#clone was not found.")
        clone.filterOnReturns("filterGenericClone")

        // The feed panel's insert callback. The ad path in the detail feed does not touch
        // `FeedItemList` or the pager storage; it inserts the ad through `DataLayerAbility`, which
        // ends here with a bare list. The list is `(int, String, List)`'s last parameter, replaced
        // with a copy without ads.
        // The search results page carries its own SearchMixFeedList, not a FeedItemList. Hook
        // its response processor before it walks mItems for DynamicPatch ad cards and preloads
        // them. The class is obfuscated, so locate the one onNext(Object) that reads mItems.
        var responseHooks = 0
        classDefForEach { classDef ->
            val onNext = classDef.methods.firstOrNull { method ->
                if (method.name != "onNext" || method.returnType != "V") return@firstOrNull false
                if (method.parameterTypes != listOf("Ljava/lang/Object;")) return@firstOrNull false
                method.implementation?.instructions?.any { instruction ->
                    if (instruction !is ReferenceInstruction) return@any false
                    if (instruction.opcode != Opcode.IGET_OBJECT) return@any false
                    val reference = instruction.reference
                    reference is FieldReference &&
                        reference.definingClass == SEARCH_MIX_FEED_LIST &&
                        reference.name == "mItems"
                } == true
            } ?: return@classDefForEach
            val page = onNext.parameterLabel(0)
            mutableClassDefBy(classDef).findMutableMethodOf(onNext).addInstructions(
                0,
                "invoke-static {$page}, $FEED_FILTER_CLASS->filterSearch(Ljava/lang/Object;)V",
            )
            responseHooks++
        }
        if (responseHooks != 1) {
            throw PatchException(
                "Feed filter: expected one search response processor, found $responseHooks.",
            )
        }

        // Older builds call setRequestId on the list; keep that hook alongside the processor.
        SearchMixFeedListFingerprint.methodOrNull?.addInstructions(
            0,
            "invoke-static {p0}, $FEED_FILTER_CLASS->filterSearch(Ljava/lang/Object;)V",
        )

        // The search reorder helper keeps ad cards in static maps keyed by page and puts them back
        // while chunks are merged, after the response hooks have already filtered the raw response.
        // Filter both merge results: the chunk merge `(List, List, int, boolean, String, String,
        // String, boolean, String) -> List` and the single-card reorder `(LinkedList, int, boolean)
        // -> LinkedList`. Their parameter types are stable across obfuscation.
        val mergeSignature = listOf(
            "Ljava/util/List;",
            "Ljava/util/List;",
            "I",
            "Z",
            "Ljava/lang/String;",
            "Ljava/lang/String;",
            "Ljava/lang/String;",
            "Z",
            "Ljava/lang/String;",
        )
        val reorderSignature = listOf("Ljava/util/LinkedList;", "I", "Z")
        var mergeHooks = 0
        classDefForEach { classDef ->
            val merge = classDef.methods.firstOrNull { method ->
                method.parameterTypes == mergeSignature &&
                    method.returnType == "Ljava/util/List;" &&
                    method.implementation != null
            } ?: return@classDefForEach
            val reorder = classDef.methods.firstOrNull { method ->
                method.parameterTypes == reorderSignature &&
                    method.returnType == "Ljava/util/LinkedList;" &&
                    method.implementation != null
            } ?: return@classDefForEach
            mutableClassDefBy(classDef).findMutableMethodOf(merge)
                .filterOnReturns("filterSearchList")
            mutableClassDefBy(classDef).findMutableMethodOf(reorder)
                .filterOnReturns("filterSearchList")
            mergeHooks += 2
        }
        if (mergeHooks != 2) {
            throw PatchException(
                "Feed filter: expected two search merge results, found $mergeHooks.",
            )
        }

        // Chunk patches can add an ad card into the list after the response hooks have run.
        val applyPatch = SearchChunkPatchApplyFingerprint.methodOrNull
            ?: throw PatchException("Feed filter: the search chunk patch applier was not found.")
        val patchedRoot = applyPatch.parameterLabel(0)
        for (index in applyPatch.returnIndexesDescending("Feed filter", Opcode.RETURN)) {
            applyPatch.addInstructions(
                index,
                "invoke-static {$patchedRoot}, $FEED_FILTER_CLASS->filterSearch(Ljava/lang/Object;)V",
            )
        }

        val insert = FeedPanelInsertFingerprint.methodOrNull
            ?: throw PatchException("Feed filter: the feed panel's insert callback was not found.")
        val source = insert.parameterLabel(1)
        val list = insert.parameterLabel(2)
        insert.addInstructions(
            0,
            "invoke-static {$source, $list}, $FEED_FILTER_CLASS->filterInsertList(" +
                "Ljava/lang/String;Ljava/util/List;)Ljava/util/List;\n" +
                "move-result-object $list",
        )

        // The direct survey-card insert does not pass through the callback above. Skip the whole
        // method when the switch is on; the card is not an item the feed should carry.
        FeedPanelSurveyFingerprint.methodOrNull?.addInstructions(
            0,
            "invoke-static {}, $FEED_FILTER_CLASS->isSurveyEnabled()Z\n" +
                "move-result v0\n" +
                "if-eqz v0, :onlynazril_survey_keep\n" +
                "return-void\n" +
                ":onlynazril_survey_keep",
        )

        // Cold-cache entry: refuse out-of-range videos before bytes are written.
        val cacheClass = classDefByOrNull("Lcom/ss/android/ugc/aweme/coldcache/VideoCacheImpl;")
            ?: throw PatchException("Feed filter: VideoCacheImpl was not found.")
        val cacheMethod = cacheClass.methods.firstOrNull { method ->
            method.returnType == "V" &&
                method.parameterTypes.size == 3 &&
                method.parameterTypes[0] == "Lcom/ss/android/ugc/aweme/feed/model/Aweme;" &&
                method.parameterTypes[1] == "Ljava/lang/String;"
        } ?: throw PatchException("Feed filter: VideoCacheImpl cache method was not found.")
        val cacheParam = cacheMethod.parameterLabel(0)
        mutableClassDefBy(cacheClass.type).findMutableMethodOf(cacheMethod).returnVoidUnless(
            "invoke-static { $cacheParam }, $FEED_FILTER_CLASS->shouldCacheLocally(Ljava/lang/Object;)Z",
        )

        // The three ad paths that never reach the page or the shared model.
        val midAdClass = classDefByOrNull("Lcom/ss/android/ugc/aweme/commercialize/feed/assem/midad/MidAdResponse;")
            ?: throw PatchException("Feed filter: MidAdResponse was not found.")
        val midAd = midAdClass.methods.firstOrNull { method ->
            method.name == "getAweme" &&
                method.returnType == "Lcom/ss/android/ugc/aweme/feed/model/Aweme;" &&
                method.parameterTypes.isEmpty()
        } ?: throw PatchException("Feed filter: MidAdResponse#getAweme was not found.")
        mutableClassDefBy(midAdClass.type).findMutableMethodOf(midAd).returnNullIfAds("shouldDropMidAd")

        var profileFetch: Method? = null
        var profileFetchClass: String? = null
        var splashMethod: Method? = null
        var splashClass: String? = null
        classDefForEach { classDef ->
            for (method in classDef.methods) {
                val implementation = method.implementation ?: continue
                var profileString = false
                var coldBoot = false
                var splashFlag = false
                for (instruction in implementation.instructions) {
                    if (instruction !is ReferenceInstruction) continue
                    val ref = instruction.reference
                    if (ref !is StringReference) continue
                    if (ref.string == "don't insert: author is empty.") profileString = true
                    if (ref.string == "ab_repo_cold_boot") coldBoot = true
                    if (ref.string == "splash_ad_enable") splashFlag = true
                }
                if (profileString && method.returnType == "V") {
                    profileFetch = method
                    profileFetchClass = classDef.type
                }
                if (coldBoot && splashFlag &&
                    AccessFlags.STATIC.isSet(method.accessFlags) &&
                    method.parameterTypes.isEmpty() &&
                    method.returnType == "Z"
                ) {
                    splashMethod = method
                    splashClass = classDef.type
                }
            }
        }
        val profile = profileFetch ?: throw PatchException("Feed filter: profile feed ad fetch was not found.")
        val profileType = profileFetchClass ?: throw PatchException("Feed filter: profile feed ad fetch class was not found.")
        mutableClassDefBy(profileType).findMutableMethodOf(profile).returnVoidIfAds("shouldDropProfileAd")
        val splash = splashMethod ?: throw PatchException("Feed filter: splash ad flag was not found.")
        val splashType = splashClass ?: throw PatchException("Feed filter: splash ad flag class was not found.")
        mutableClassDefBy(splashType).findMutableMethodOf(splash).returnFalseIfAds("shouldDropSplashAd")

        // Following feed and Friends feed carry their own list models.
        // Filter at writes, not in getItems: several background threads read getItems at the
        // same time, and removing items during those reads corrupted the shared list.
        val followClass = classDefByOrNull("Lcom/ss/android/ugc/aweme/follow/presenter/FollowFeedList;")
            ?: throw PatchException("Feed filter: FollowFeedList was not found.")
        val followSet = followClass.methods.firstOrNull { method ->
            method.name == "setItems" &&
                method.returnType == "V" &&
                method.parameterTypes == listOf("Ljava/util/List;")
        } ?: throw PatchException("Feed filter: FollowFeedList#setItems was not found.")
        val followItems = followSet.parameterLabel(0)
        mutableClassDefBy(followClass.type).findMutableMethodOf(followSet).addInstructions(
            0,
            "invoke-static { $followItems }, $FEED_FILTER_CLASS->filterFollowingList(Ljava/lang/Object;)V",
        )
        val followClone = followClass.methods.firstOrNull { method ->
            method.name == "clone" &&
                method.returnType == "Lcom/ss/android/ugc/aweme/follow/presenter/FollowFeedList;" &&
                method.parameterTypes.isEmpty()
        } ?: throw PatchException("Feed filter: FollowFeedList#clone was not found.")
        mutableClassDefBy(followClass.type).findMutableMethodOf(followClone)
            .filterOnReturns("filterFollowingPage")

        // Cache files are parsed by Gson directly into FollowFeedList fields, bypassing setItems.
        val followCacheLoad = FollowingCacheLoadFingerprint.matchAllOrNull().orEmpty()
        if (followCacheLoad.size != 1) {
            throw PatchException(
                "Feed filter: expected one Following cache loader, found ${followCacheLoad.size}.",
            )
        }
        val followCacheMatch = followCacheLoad.single()
        mutableClassDefBy(followCacheMatch.originalClassDef)
            .findMutableMethodOf(followCacheMatch.originalMethod)
            .filterOnReturns("filterFollowingPage")

        // The response handler mutates the parsed page after its first setter pass and then
        // publishes it through mData. Filter right before that write so every path sees the
        // final list, without mutating a list other threads may already be reading.
        val followResponse = FollowingResponseFingerprint.matchAllOrNull().orEmpty()
        if (followResponse.size != 1) {
            throw PatchException(
                "Feed filter: expected one Following response handler, found ${followResponse.size}.",
            )
        }
        val followResponseMatch = followResponse.single()
        val mutableFollowResponse = mutableClassDefBy(followResponseMatch.originalClassDef)
            .findMutableMethodOf(followResponseMatch.originalMethod)
        val responseInstructions = mutableFollowResponse
            .implementationOrPatchException("Feed filter").instructions
        val publishSites = responseInstructions.withIndex()
            .filter { (_, instruction) ->
                if (instruction.opcode != Opcode.IPUT_OBJECT) return@filter false
                val reference = (instruction as? ReferenceInstruction)?.reference
                reference is FieldReference &&
                    reference.name == FOLLOW_PRESENTER_DATA_FIELD &&
                    reference.type == "Ljava/lang/Object;"
            }
            .map { it.index }
            .sortedDescending()
        if (publishSites.isEmpty()) {
            throw PatchException("Feed filter: the Following response handler publishes no page.")
        }
        for (index in publishSites) {
            val publish = responseInstructions.elementAt(index) as TwoRegisterInstruction
            mutableFollowResponse.addInstructions(
                index,
                filterCall(publish.registerA, "filterFollowingPage"),
            )
        }

        var friendsMethod: Method? = null
        var friendsClass: String? = null
        classDefForEach { classDef ->
            for (method in classDef.methods) {
                if (!AccessFlags.STATIC.isSet(method.accessFlags)) continue
                if (method.returnType != FRIENDS_FEED_RESPONSE) continue
                val implementation = method.implementation ?: continue
                var callsEnhance = false
                for (instruction in implementation.instructions) {
                    if (instruction !is ReferenceInstruction) continue
                    val ref = instruction.reference
                    if (ref is MethodReference && ref.name == "getFriendsFeedListEnhance") {
                        callsEnhance = true
                        break
                    }
                }
                if (callsEnhance) {
                    friendsMethod = method
                    friendsClass = classDef.type
                }
            }
        }
        val friends = friendsMethod ?: throw PatchException("Feed filter: Friends feed loader was not found.")
        val friendsType = friendsClass ?: throw PatchException("Feed filter: Friends feed loader class was not found.")
        mutableClassDefBy(friendsType).findMutableMethodOf(friends).filterOnReturns("filterFriendsPage")
    }
}

private const val FRIENDS_FEED_RESPONSE =
    "Lcom/ss/android/ugc/aweme/friendstab/api/FriendsFeedResponse;"

private fun MutableMethod.returnVoidUnless(condition: String) {
    requireLocals("Feed filter", 1)
    addInstructionsWithLabels(
        0,
        """
            $condition
            move-result v0
            if-nez v0, :morphe_feed_cache_keep
            return-void
            :morphe_feed_cache_keep
            nop
        """.trimIndent(),
    )
}

private fun MutableMethod.returnVoidIfAds(entry: String) {
    guardAtEntry("Feed filter", "invoke-static {}, $FEED_FILTER_CLASS->$entry()Z", "return-void")
}

private fun MutableMethod.returnNullIfAds(entry: String) {
    guardAtEntry(
        "Feed filter",
        "invoke-static {}, $FEED_FILTER_CLASS->$entry()Z",
        "const/4 v0, 0x0\nreturn-object v0",
    )
}

private fun MutableMethod.returnFalseIfAds(entry: String) {
    guardAtEntry(
        "Feed filter",
        "invoke-static {}, $FEED_FILTER_CLASS->$entry()Z",
        "const/4 v0, 0x0\nreturn v0",
    )
}

/** Runs the filter just before every object return, so a caller never receives an unfiltered list. */
private fun MutableMethod.filterOnReturns(entry: String) {
    val returns = implementationOrPatchException("Feed filter").instructions
        .withIndex()
        .filter { it.value.opcode == Opcode.RETURN_OBJECT }
        .map { it.index to (it.value as OneRegisterInstruction).registerA }
    if (returns.isEmpty()) {
        throw PatchException(
            "Feed filter: ${definingClass}->${name} returns no object to filter.",
        )
    }

    // Highest index first: inserting shifts every index above it.
    for ((index, register) in returns.sortedByDescending { it.first }) {
        addInstructions(index, filterCall(register, entry))
    }
}

/**
 * The call, in whichever form reaches the register: a plain invoke names four bits, and a return
 * register above v15 needs the ranged form. The entry point is named per hook, so the log says which
 * one is talking.
 */
private fun filterCall(register: Int, entry: String): String =
    if (register <= 15) {
        "invoke-static { v$register }, $FEED_FILTER_CLASS->$entry(Ljava/lang/Object;)V"
    } else {
        "invoke-static/range { v$register .. v$register }, " +
            "$FEED_FILTER_CLASS->$entry(Ljava/lang/Object;)V"
    }

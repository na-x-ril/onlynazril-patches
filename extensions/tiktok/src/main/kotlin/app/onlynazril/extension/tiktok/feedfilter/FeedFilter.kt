@file:Suppress("PLATFORM_CLASS_MAPPED_TO_KOTLIN")

package app.onlynazril.extension.tiktok.feedfilter

import android.os.Handler
import android.os.Looper

import java.lang.Boolean as JavaBoolean
import java.lang.Long as JavaLong
import java.lang.String as JavaString
import java.lang.Void as JavaVoid
import java.lang.reflect.Method
import java.util.ArrayList
import java.util.List as JavaList

import app.onlynazril.extension.tiktok.internal.Debug
import app.onlynazril.extension.tiktok.internal.JavaCompat
import app.onlynazril.extension.tiktok.internal.Reflect
import app.onlynazril.extension.tiktok.settings.FeedFilterSettings

/**
 * Drops the items a page should not show, in place, on the list the app is about to use.
 *
 * Two entry points, both before an item can reach a list the pager counts:
 *
 * The feed's page, at its presenter entry, runs the full filter. The generic FeedItemList setter
 * and clone, shared with the profile, search and repost lists, run the ad filter only. The panel's
 * insert callback handles the ad and card paths that never touch the page. The search results page
 * runs the ad filter on its own SearchMixFeedList before the cards are requested.
 *
 * No list is wrapped and nothing is removed after it has entered a list. Removing there shifts the
 * positions the pager holds, and refusing the last item empties the feed, which the app renders as
 * its own error view; both were tried and both are recorded in the docs. The page's own filter is
 * the only place a drop happens; when it empties a page, the pager keeps its loading state and
 * asks for another page so the error view does not stay on screen.
 *
 * The list is walked with an Iterator and items are removed through it. Rebuilding the list would
 * leave the caller holding the old one, and removeIf needs Android 7 while the app reaches lower.
 *
 * Every link is optional: the page, its item list and an item's counters can each be absent. An
 * absent count is outside every range, which is what used to leak a video once its count filled in.
 *
 * One census line per call (capped in the log, never in the screen) says what was handed over and
 * what each filter did with it.
 */
object FeedFilter {
    private const val MAX_ACTIONS = 100
    private const val MAX_IDLE = 6
    private const val MAX_REASONS = 6
    private const val ENABLE_NORMAL_SPLASH_AD = "enable_normal_splash_ad"
    private const val ENABLE_NORMAL_SPLASH_AD_AB = "enable_normal_splash_ad_ab"
    private const val PROFILE_AD_EXPERIMENT = "profile_ad_experiment"

    /** How many consecutive emptied pages may ask the pager for another page. */
    private const val MAX_EMPTY_RETRIES = 3

    /** The load-more query type the pager model expects for the next page. */
    private const val QUERY_TYPE_LOAD_MORE = 4

    private var actions = 0
    private var idle = 0
    private var refusedItems = 0
    private var firstPage = false
    private var emptyRetries = 0
    private var lastRequestParams: Any? = null
    private var feedComponent: Any? = null
    private var pendingRetryModel: Any? = null
    private var scheduledRetryModel: Any? = null

    /**
     * Filters one page and answers true when the page was emptied and a retry request was started
     * in its place. The pager then skips publishing the empty page so the loading state stays up.
     */
    @JvmStatic
    fun filterPage(page: Any?, model: Any?): Boolean {
        if (!firstPage) {
            firstPage = true
            Debug.mark("first feed page")
        }
        val items = itemsOf(page)
        val before = if (items == null) 0 else items.size
        FeedFilterStats.page()
        filter(page, "page", false, false)
        if (items == null || before == 0) return false
        if (items.size != 0) {
            emptyRetries = 0
            return false
        }
        FeedFilterStats.record("page emptied by the filter (was " + before + ")", 0)
        FeedFilterStats.emptied(before)
        Debug.print(
            "feedfilter: page emptied, all " + before + " items were filtered" + Debug.by(6),
        )
        if (model == null || emptyRetries >= MAX_EMPTY_RETRIES) {
            if (emptyRetries >= MAX_EMPTY_RETRIES) {
                Debug.print(
                    "feedfilter: page empty retry limit reached after " + emptyRetries +
                        " retries",
                )
                // Start a fresh budget once the app's own error view is shown, so a later
                // manual or automatic retry gets the same chance to recover.
                emptyRetries = 0
            }
            return false
        }
        pendingRetryModel = model
        if (scheduledRetryModel !== model) {
            scheduledRetryModel = model
            scheduleNextPage(model, before)
        }
        return true
    }

    /** True when the pager model must skip its success callbacks to keep the loading state up. */
    @JvmStatic
    fun shouldSkipNotify(model: Any?): Boolean {
        if (model == null || model !== pendingRetryModel) return false
        pendingRetryModel = null
        return true
    }

    /**
     * Remembers the request arguments the pager model last sent. The same params are reused for
     * a load-more request when a page filters down to nothing and the app would show its error view.
     */
    @JvmStatic
    fun captureRequest(args: Array<Any?>?) {
        if (args == null || args.size < 2) return
        val params = args[1]
        if (params != null) lastRequestParams = params
    }

    /** Keeps the home feed component whose own retry path the error view's tap runs. */
    @JvmStatic
    fun captureFeedComponent(component: Any?) {
        if (component != null) feedComponent = component
    }

    private fun scheduleNextPage(model: Any, filtered: Int) {
        emptyRetries++
        val attempt = emptyRetries
        Handler(Looper.getMainLooper()).post(object : Runnable {
            override fun run() {
                requestNextPage(model, filtered, attempt)
            }
        })
    }

    private fun requestNextPage(model: Any, filtered: Int, attempt: Int) {
        if (scheduledRetryModel === model) scheduledRetryModel = null
        val component = feedComponent
        if (component != null) {
            val retry = findFeedRetryMethod(component.javaClass)
            if (retry != null) {
                try {
                    retry.isAccessible = true
                    retry.invoke(component)
                    Debug.print(
                        "feedfilter: requested feed retry after empty filter (attempt " +
                            attempt + ", was " + filtered + " items)" + Debug.by(4),
                    )
                    return
                } catch (t: Throwable) {
                    Debug.print("feedfilter: feed retry failed: " + t)
                }
            }
        }
        val params = lastRequestParams
        if (params == null) {
            Debug.print("feedfilter: next page skipped, no request params captured")
            return
        }
        try {
            Reflect.field(model.javaClass, "mListQueryType")?.setInt(model, QUERY_TYPE_LOAD_MORE)
            val method = findVarargsMethod(model.javaClass, "loadMoreList")
            if (method == null) {
                Debug.print("feedfilter: next page skipped, loadMoreList was not found")
                return
            }
            method.isAccessible = true
            val args = arrayOfNulls<Any?>(2)
            args[0] = Integer.valueOf(QUERY_TYPE_LOAD_MORE)
            args[1] = params
            method.invoke(model, args)
            Debug.print(
                "feedfilter: requested next page after empty filter (attempt " + attempt +
                    ", was " + filtered + " items)" + Debug.by(4),
            )
        } catch (t: Throwable) {
            Debug.print("feedfilter: next page request failed: " + t)
            Debug.mark("feedfilter: next page request failed")
        }
    }

    /**
     * The component's own no-argument void retry method, excluding Android lifecycle callbacks.
     * Its name is obfuscated per build, so it is selected by shape instead.
     */
    private fun findFeedRetryMethod(type: Class<*>): Method? {
        val methods = type.declaredMethods
        var match: Method? = null
        var index = 0
        while (index < methods.size) {
            val method = methods[index]
            index++
            if (method.isSynthetic) continue
            if (method.parameterTypes.size != 0) continue
            if (!method.returnType.equals(JavaVoid.TYPE)) continue
            val name = method.name
            if (name.equals("onCreate") || name.equals("onDestroy") ||
                name.equals("onViewCreated") || name.equals("onParentSet")
            ) {
                continue
            }
            if (match != null) return null
            match = method
        }
        return match
    }

    private fun findVarargsMethod(type: Class<*>, name: String): Method? {
        val methods = type.methods
        var index = 0
        while (index < methods.size) {
            val method = methods[index]
            index++
            if (!method.name.equals(name)) continue
            val parameters = method.parameterTypes
            if (parameters.size == 1 && parameters[0].isArray) return method
        }
        return null
    }

    @JvmStatic
    fun filterGenericSet(list: Any?) {
        filter(list, "generic-set", true, true)
    }

    @JvmStatic
    fun filterGenericClone(page: Any?) {
        filter(page, "generic-clone", true, true)
    }

    /**
     * Removes ads from a search results page in place: ad card types, AI ad cards, precise/brand
     * ad cards, dynamic-patch ad cards, and search items whose Aweme carries an ad signal.
     */
    @JvmStatic
    fun filterSearch(page: Any?) {
        if (page == null) return
        val raw = Reflect.readField(page, "mItems")
        if (raw !is List<*>) return
        @Suppress("UNCHECKED_CAST")
        filterSearchItems(raw as JavaList<Any?>, "search", true)
    }

    /**
     * Removes ads from a search list built on the client side: reorder keeps ad cards in a static
     * map across chunks, and the presenter merges them back after the response hooks have run.
     */
    @JvmStatic
    fun filterSearchList(list: Any?) {
        if (list !is List<*>) return
        @Suppress("UNCHECKED_CAST")
        filterSearchItems(list as JavaList<Any?>, "search-list", false)
    }

    private fun filterSearchItems(
        items: JavaList<Any?>,
        site: String,
        dumpAll: Boolean,
    ) {
        val ads = FeedFilterSettings.isAdsEnabled()
        val shop = FeedFilterSettings.isShopEnabled()
        if (!ads && !shop) return
        val before = items.size
        if (before == 0) return
        if (dumpAll && Debug.verbose()) {
            var debugIndex = 0
            while (debugIndex < items.size) {
                try {
                    val line = describeSearchItem(items.get(debugIndex))
                    Debug.print("search item " + debugIndex + ": " + line)
                } catch (t: Throwable) {
                    // Diagnostics must never abort the search response or hide their own failure.
                    Debug.print("search item " + debugIndex + " failed: " + t)
                    Debug.warn("search item " + debugIndex + " failed", t)
                }
                debugIndex++
            }
        }
        var removed = 0
        val iterator = items.iterator()
        while (iterator.hasNext()) {
            val item = iterator.next()
            val drop = (ads && isSearchAd(item)) || (shop && isSearchShop(item))
            if (!drop) continue
            if (Debug.verbose() && removed < MAX_REASONS) {
                try {
                    Debug.print(site + " dropped: " + describeSearchItem(item))
                } catch (t: Throwable) {
                    Debug.print(site + " dropped description failed: " + t)
                }
            }
            iterator.remove()
            removed++
        }
        if (removed == 0) return
        val line = site + " removed=" + removed + " of " + before
        FeedFilterStats.record(line, removed)
        if (actions++ < MAX_ACTIONS) Debug.print("feedfilter: " + line + Debug.by(6))
    }

    private fun isSearchAd(item: Any?): Boolean {
        if (item == null) return false
        if (JavaBoolean.TRUE.equals(
                Reflect.property(item, "isAdOrContainAd", "isAdOrContainAd"),
            )
        ) {
            return true
        }
        // Search ad card protocols on 48.2.4: mix LIVE ad (62), multi ad hybrid (106), top single
        // card (109), brand zone (113), single ad hybrid (115), brand-zone hybrid (116),
        // mixed-creative ad (120), AI summary ad (128).
        val feedType = intProperty(item, "getFeedType", "feedType")
        if (feedType == 62 || feedType == 106 || feedType == 109 || feedType == 113 ||
            feedType == 115 || feedType == 116 || feedType == 120 || feedType == 128
        ) {
            return true
        }
        // Dynamic-patch ad cards carry their tracking IDs in createIds; docType 10008 is the
        // ad-card branch of SearchMixFeed.getAdCidList.
        if (intProperty(item, "getDocType", "docType") == 10008) return true
        if (Reflect.readField(item, "aiAdCard") != null) return true
        if (Reflect.readField(item, "preciseAd") != null) return true
        if (Reflect.readField(item, "brandZoneCard") != null) return true
        if (Reflect.readField(item, "multiAdCard") != null) return true
        if (isAwemeAd(Reflect.readField(item, "aweme"))) return true
        if (isAwemeAd(singleLiveAweme(Reflect.readField(item, "singleLive")))) return true
        if (isAwemeAd(singleLiveAweme(Reflect.readField(item, "authorLiveInfo")))) return true
        val collection = Reflect.readField(item, "collectionLive")
        if (collection != null && anyAwemeAd(Reflect.readField(collection, "lives"))) return true
        val patch = Reflect.property(item, "getDynamicPatch", "dynamicPatch")
        if (patch != null) {
            if (anyAwemeAd(Reflect.property(patch, "getAwemeList", "awemeList"))) return true
        }
        return false
    }

    private fun isSearchShop(item: Any?): Boolean {
        if (item == null) return false
        if (Reflect.readField(item, "shopCard") != null) return true
        if (Reflect.readField(item, "productStruct") != null) return true
        if (isAwemeShop(Reflect.readField(item, "aweme"))) return true
        if (isAwemeShop(singleLiveAweme(Reflect.readField(item, "singleLive")))) return true
        if (isAwemeShop(singleLiveAweme(Reflect.readField(item, "authorLiveInfo")))) return true
        val collection = Reflect.readField(item, "collectionLive")
        if (collection != null && anyAwemeShop(Reflect.readField(collection, "lives"))) return true
        val patch = Reflect.property(item, "getDynamicPatch", "dynamicPatch")
        if (patch != null) {
            if (anyAwemeShop(Reflect.property(patch, "getAwemeList", "awemeList"))) return true
        }
        return false
    }

    private fun isAwemeShop(aweme: Any?): Boolean =
        aweme != null && ShopFilter.shouldRemove(aweme)

    private fun anyAwemeShop(items: Any?): Boolean {
        if (items !is List<*>) return false
        var index = 0
        while (index < items.size) {
            if (isAwemeShop(items.get(index))) return true
            index++
        }
        return false
    }

    private fun singleLiveAweme(live: Any?): Any? =
        if (live == null) null else Reflect.readField(live, "aweme")

    private fun isAwemeAd(aweme: Any?): Boolean =
        aweme != null && AdsFilter.shouldRemove(aweme)

    private fun anyAwemeAd(items: Any?): Boolean {
        if (items !is List<*>) return false
        var index = 0
        while (index < items.size) {
            if (isAwemeAd(items.get(index))) return true
            index++
        }
        return false
    }

    private fun describeSearchItem(item: Any?): String {
        if (item == null) return "null"
        val out = StringBuilder(item.javaClass.name)
        var type: Class<*>? = item.javaClass
        while (type != null && type !== Any::class.java) {
            val fields = try { type.declaredFields } catch (_: Throwable) { emptyArray() }
            var i = 0
            while (i < fields.size) {
                val field = fields[i]
                i++
                try {
                    field.isAccessible = true
                    val value = field.get(item)
                    if (value != null) {
                        val shown = when (value) {
                            is Number, is Boolean, is String -> value.toString()
                            else -> value.javaClass.simpleName
                        }
                        out.append(' ').append(field.name).append('=').append(shown)
                        if (out.length > 3000) return out.toString()
                    }
                } catch (_: Throwable) {
                }
            }
            type = type.superclass
        }
        val aweme = Reflect.readField(item, "aweme")
        if (aweme != null) {
            out.append(" aweme._isAd=").append(Reflect.readField(aweme, "_isAd"))
            out.append(" aweme._isSoftAd=").append(Reflect.readField(aweme, "_isSoftAd"))
            out.append(" aweme.promo=").append(Reflect.readField(aweme, "withPromotionalMusic"))
            out.append(" aweme.rawAd=").append(Reflect.readField(aweme, "awemeRawAd")?.javaClass?.name)
            val author = Reflect.property(aweme, "getAuthor", "author")
            if (author != null) {
                out.append(" aweme.author=").append(
                    Reflect.string(author, "getUniqueId", "uniqueId"),
                )
            }
            val desc = Reflect.property(aweme, "getDesc", "desc")
            if (desc is String) {
                out.append(" aweme.desc=").append(
                    if (desc.length > 120) JavaCompat.substring(desc, 0, 120) else desc,
                )
            }
            val commerce = Reflect.property(
                aweme,
                "getCommerceVideoAuthInfo",
                "mCommerceVideoAuthInfo",
            )
            if (commerce != null) {
                out.append(" commerce.pseudo=").append(
                    Reflect.property(commerce, "isPseudoAd", "isPseudoAd"),
                )
                out.append(" commerce.pseudoData=").append(
                    Reflect.readField(commerce, "pseudoAdData") != null,
                )
                out.append(" commerce.style=").append(
                    Reflect.readField(commerce, "styleInfo") != null,
                )
            }
        }
        out.append(" adCidList=").append(Reflect.property(item, "getAdCidList", "adCidList"))
        return out.toString()
    }

    private fun intProperty(item: Any, getter: String, field: String): Int {
        val value = Reflect.property(item, getter, field)
        return if (value is Number) value.toInt() else -1
    }

    /**
     * Whether the item is an ad under the current switch; the ad-only list uses this.
     */
    @JvmStatic
    fun shouldRefuse(item: Any?): Boolean {
        if (item == null) return false
        if (!FeedFilterSettings.isAdsEnabled()) return false
        return AdsFilter.shouldRemove(item)
    }

    /** A list refused an ad at insertion, which is a path no page hook sees. */
    @JvmStatic
    fun logRefusedItem(item: Any?) {
        if (refusedItems++ >= MAX_ACTIONS) return
        Debug.print("feedfilter: list refused ad@" + handle(item) + Debug.by(6))
    }

    @JvmStatic
    fun isSurveyEnabled(): Boolean = FeedFilterSettings.isSurveyEnabled()

    @JvmStatic
    fun adsEnabled(): Boolean = FeedFilterSettings.isAdsEnabled()

    /**
     * Whether the cold-cache entry may keep a video on disk. The active views and likes ranges
     * refuse an out-of-range video before its bytes are written.
     */
    @JvmStatic
    fun shouldCacheLocally(item: Any?): Boolean {
        if (item == null) return true
        val views = setRange(FeedFilterSettings.minMaxViews())
        if (views != null && ViewCountFilter(views).shouldRemove(item)) {
            Debug.print("feedfilter: cache refused " + described("views", views) + "@" + handle(item) + Debug.by(4))
            return false
        }
        val likes = setRange(FeedFilterSettings.minMaxLikes())
        if (likes != null && LikeCountFilter(likes).shouldRemove(item)) {
            Debug.print("feedfilter: cache refused " + described("likes", likes) + "@" + handle(item) + Debug.by(4))
            return false
        }
        return true
    }

    /** Filters a Following feed page's item list in place, used on clone results. */
    @JvmStatic
    fun filterFollowingPage(page: Any?) {
        if (page == null) return
        filterFollowingList(itemsOf(page))
    }

    /** Removes hidden posts from the Following feed list in place. */
    @JvmStatic
    fun filterFollowingList(items: Any?) {
        if (items !is JavaList<*>) return
        val filters = active(false).filters
        if (filters.size == 0) return
        val before = JavaCompat.listSize(items)
        val removed = removeHiddenEntries(items, filters)
        Debug.print("feedfilter: following items=" + before + " removed=" + removed + Debug.by(4))
    }

    /** Removes hidden posts from the Friends feed response in place. */
    @JvmStatic
    fun filterFriendsPage(page: Any?) {
        if (page == null) return
        var raw = Reflect.readField(page, "friendFeedData")
        if (raw == null) raw = Reflect.property(page, "getFriendFeedData", "friendFeedData")
        if (raw !is JavaList<*>) return
        val filters = active(false).filters
        if (filters.size == 0) return
        val before = JavaCompat.listSize(raw)
        val removed = removeHiddenEntries(raw, filters)
        Debug.print("feedfilter: friends items=" + before + " removed=" + removed + Debug.by(4))
    }

    private fun removeHiddenEntries(items: Any, filters: List<IFilter>): Int {
        var removed = 0
        var index = JavaCompat.listSize(items) - 1
        while (index >= 0) {
            try {
                if (index < JavaCompat.listSize(items)) {
                    val entry = JavaCompat.listItem(items, index)
                    val aweme = Reflect.property(entry, "getAweme", "aweme")
                    if (hiddenByFilters(filters, aweme)) {
                        JavaCompat.removeAt(items, index)
                        removed++
                    }
                }
            } catch (_: IndexOutOfBoundsException) {
            }
            index--
        }
        return removed
    }

    /** Forces the splash ad flags off while Remove ads is on. */
    @JvmStatic
    fun adsBoolean(key: String?, appValue: Boolean): Boolean {
        if (key == null || !FeedFilterSettings.isAdsEnabled()) return appValue
        if (ENABLE_NORMAL_SPLASH_AD.equals(key) || ENABLE_NORMAL_SPLASH_AD_AB.equals(key)) {
            return false
        }
        return appValue
    }

    /** Forces profile_ad_experiment to 0 while Remove ads is on. */
    @JvmStatic
    fun adsInt(key: String?, appValue: Int): Int {
        if (key == null || !FeedFilterSettings.isAdsEnabled()) return appValue
        if (PROFILE_AD_EXPERIMENT.equals(key)) return 0
        return appValue
    }

    @JvmStatic
    fun shouldDropMidAd(): Boolean = shouldDropAd("mid-ad")

    @JvmStatic
    fun shouldDropProfileAd(): Boolean = shouldDropAd("profile-ad")

    @JvmStatic
    fun shouldDropSplashAd(): Boolean = shouldDropAd("splash-ad")

    private fun shouldDropAd(path: String): Boolean {
        if (!FeedFilterSettings.isAdsEnabled()) return false
        Debug.print("feedfilter: " + path + " blocked")
        return true
    }

    private fun hiddenByFilters(filters: List<IFilter>, item: Any?): Boolean {
        if (item == null) return false
        var index = 0
        while (index < filters.size) {
            if (filters.get(index).shouldRemove(item)) return true
            index++
        }
        return false
    }

    private fun handle(item: Any?): String {
        val author = Reflect.property(item, "getAuthor", "author")
        return if (author == null) "?" else JavaString.valueOf(
            Reflect.string(author, "getUniqueId", "uniqueId"),
        )
    }

    /**
     * Replaces a storage's live list with an AdFreeList built from it.
     */
    @JvmStatic
    fun wrapStorage(store: Any?) {
        if (store == null) return
        var wrapped = false
        val fields = Reflect.allFields(store.javaClass)
        var index = 0
        while (index < fields.size) {
            val field = fields.get(index)
            index++
            if (!ArrayList::class.java.isAssignableFrom(field.type)) continue
            try {
                field.isAccessible = true
                val value = field.get(store)
                if (value !is List<*> || value is AdFreeList) continue
                field.set(store, AdFreeList(value))
                wrapped = true
                Debug.print(
                    "feedfilter: storage list wrapped field=" + field.declaringClass.simpleName
                        + "." + field.name + " size=" + value.size,
                )
            } catch (_: Throwable) {
                // A field the runtime refuses to open is skipped; other hooks still run.
            }
        }
        if (!wrapped) {
            Debug.print("feedfilter: storage list not wrapped for " + store.javaClass.name)
        }
    }

    /**
     * Filters the list the feed panel is about to insert. The source tells the card filters what
     * the batch is; the item filters then remove ads and, when enabled, LIVE items. The returned
     * list is a copy, so the caller's immutable singleton is never mutated.
     */
    @JvmStatic
    fun filterInsertList(source: String?, items: List<*>?): List<*>? {
        if (items == null || items.size == 0) return items

        val survey = FeedFilterSettings.isSurveyEnabled()
            && source != null && containsText(source, "survey")
        val liveCard = FeedFilterSettings.isLiveEnabled()
            && source != null && containsText(source, "live_card")
        val dramaCard = FeedFilterSettings.isDramaEnabled()
            && source != null && containsText(lowerAscii(source), "drama")
        val shopCard = FeedFilterSettings.isShopEnabled()
            && source != null && containsText(lowerAscii(source), "shop")
        if (survey || liveCard || dramaCard || shopCard) {
            val dropped = if (survey) {
                "survey"
            } else if (liveCard) {
                "live_card"
            } else if (dramaCard) {
                "drama"
            } else {
                "shop_card"
            }
            val line = "insert source=" + source + " items=" + items.size +
                " kept=0 dropped=" + dropped
            FeedFilterStats.record(line, items.size)
            Debug.print("feedfilter: " + line + Debug.by(6))
            return ArrayList<Any?>(0)
        }

        val ads: IFilter? = if (FeedFilterSettings.isAdsEnabled()) AdsFilter else null
        val live: IFilter? = if (FeedFilterSettings.isLiveEnabled()) LiveFilter else null
        val drama: IFilter? = if (FeedFilterSettings.isDramaEnabled()) DramaFilter else null
        val shop: IFilter? = if (FeedFilterSettings.isShopEnabled()) ShopFilter else null
        if (ads == null && live == null && drama == null && shop == null) return items

        if (items.size == 1) {
            val only = items.get(0)
            if (only == null || ads == null || !ads.shouldRemove(only)) return items
        }

        var kept: ArrayList<Any?>? = null
        var reasons: ArrayList<String>? = null
        var i = 0
        while (i < items.size) {
            val item = items.get(i)
            val hit = if (item == null) null else matched(ads, live, drama, shop, item)
            if (hit != null) {
                if (kept == null) {
                    kept = ArrayList<Any?>(items.size)
                    kept.addAll(items.subList(0, i))
                    reasons = ArrayList<String>(MAX_REASONS)
                }
                if (reasons != null && reasons.size < MAX_REASONS) {
                    reasons.add(reason(hit, item))
                }
            } else if (kept != null) {
                kept.add(item)
            }
            i++
        }
        if (kept == null) return items

        val removed = items.size - kept.size
        val line = "insert source=" + source +
            " items=" + items.size +
            " kept=" + kept.size +
            " removed=" + removed +
            " dropped=" + reasons
        FeedFilterStats.record(line, removed)
        Debug.print("feedfilter: " + line + Debug.by(6))
        return kept
    }

    /** The first filter that matches this item, or null: ad first, then LIVE, drama, then Shop. */
    private fun matched(
        ads: IFilter?,
        live: IFilter?,
        drama: IFilter?,
        shop: IFilter?,
        item: Any,
    ): IFilter? {
        if (ads != null && ads.shouldRemove(item)) return ads
        if (live != null && live.shouldRemove(item)) return live
        if (drama != null && drama.shouldRemove(item)) return drama
        if (shop != null && shop.shouldRemove(item)) return shop
        return null
    }

    private fun filter(source: Any?, site: String, adsOnly: Boolean, keepSingle: Boolean) {
        if (source == null) {
            FeedFilterStats.record(site + " a null argument", 0)
            return
        }

        val items = itemsOf(source)
        if (items == null) {
            FeedFilterStats.record(site + " an argument with no item list", 0)
            return
        }

        val active = active(adsOnly)
        if (active.filters.size == 0) {
            FeedFilterStats.record(site + " a list of " + items.size + ", no filter on", 0)
            return
        }

        var preloadCount = -1
        var preloadCleared = false
        if (source !is List<*>) {
            val preload = Reflect.property(source, "getPreloadAds", "preloadAds")
            if (preload is List<*>) {
                preloadCount = preload.size
                if (active.adsFilter != null && preloadCount > 0) {
                    @Suppress("UNCHECKED_CAST")
                    val preloadList = preload as JavaList<Any?>
                    preloadList.clear()
                    preloadCleared = true
                }
            }
        }

        if (items.size == 0) {
            FeedFilterStats.record(site + " an empty list", 0)
            return
        }
        if (keepSingle && items.size == 1 && !isAd(active, items.get(0))) {
            FeedFilterStats.record(site + " a single-item batch, kept", 0)
            return
        }

        val before = items.size
        var removed = 0
        var unread = 0
        val hits = IntArray(active.filters.size)
        val reasons = ArrayList<String>(MAX_REASONS)
        val iterator = items.iterator()
        while (iterator.hasNext()) {
            val item = iterator.next()
            if (item == null) continue
            if (active.counts && Reflect.property(item, "getStatistics", "statistics") == null) {
                unread++
            }
            var i = 0
            while (i < active.filters.size) {
                val filter = active.filters.get(i)
                if (filter.shouldRemove(item)) {
                    hits[i]++
                    if (reasons.size < MAX_REASONS) reasons.add(reason(filter, item))
                    iterator.remove()
                    removed++
                    break
                }
                i++
            }
        }

        val line = site + " " + describe(
            items,
            before,
            removed,
            active,
            hits,
            unread,
            preloadCount,
            preloadCleared,
            reasons,
        )
        FeedFilterStats.record(line, removed)
        if (removed > 0) {
            if (actions++ < MAX_ACTIONS) Debug.print("feedfilter: " + line + Debug.by(6))
        } else if (idle++ < MAX_IDLE) {
            Debug.print("feedfilter: " + line + Debug.by(6))
        }
    }

    /**
     * The filters for this page, resolved once: the switches are read here and not per item, and a
     * count filter is only built when its range would hide something. adsOnly is the generic page
     * model's mode, shared with lists that are not the feed.
     */
    private fun active(adsOnly: Boolean): Active {
        val filters = ArrayList<IFilter>(6)
        val names = ArrayList<String>(6)
        var counts = false
        var adsFilter: IFilter? = null

        if (FeedFilterSettings.isAdsEnabled()) {
            adsFilter = AdsFilter
            filters.add(adsFilter)
            names.add("ads")
        }
        if (!adsOnly) {
            if (FeedFilterSettings.isLiveEnabled()) {
                filters.add(LiveFilter)
                names.add("live")
            }
            if (FeedFilterSettings.isDramaEnabled()) {
                filters.add(DramaFilter)
                names.add("drama")
            }
            if (FeedFilterSettings.isShopEnabled()) {
                filters.add(ShopFilter)
                names.add("shop")
            }
            val views = setRange(FeedFilterSettings.minMaxViews())
            if (views != null) {
                filters.add(ViewCountFilter(views))
                names.add(described("views", views))
                counts = true
            }
            val likes = setRange(FeedFilterSettings.minMaxLikes())
            if (likes != null) {
                filters.add(LikeCountFilter(likes))
                names.add(described("likes", likes))
                counts = true
            }
        }
        return Active(filters, names, counts, adsFilter)
    }

    /** Whether the one item is an ad, so the single-item guard does not keep a lone ad. */
    private fun isAd(active: Active, item: Any?): Boolean {
        val ads = active.adsFilter ?: return false
        return item != null && ads.shouldRemove(item)
    }

    /**
     * What a dropped item was, so it can be recognised on screen: the count that failed the bound and
     * the handle that posted it.
     */
    private fun reason(filter: IFilter, item: Any?): String {
        val reason = filter.reason(item)
        val author = Reflect.property(item, "getAuthor", "author") ?: return reason
        val handle = Reflect.string(author, "getUniqueId", "uniqueId")
        return if (handle == null) reason else reason + "@" + handle
    }

    /**
     * A count filter's name with the range it is enforcing, so a drop's reason and the bound that
     * caused it are in the same line.
     */
    private fun described(filter: String, range: LongArray): String =
        filter + "[" + bound(range[0]) + ".." + bound(range[1]) + "]"

    private fun bound(value: Long): String =
        if (value == Long.MAX_VALUE) "MAX" else JavaLong.toString(value)

    /** null for the whole range, which hides nothing; the filter is not built for it. */
    private fun setRange(range: LongArray): LongArray? =
        if (range[0] == 0L && range[1] == Long.MAX_VALUE) null else range

    private fun describe(
        items: JavaList<Any?>,
        before: Int,
        removed: Int,
        active: Active,
        hits: IntArray,
        unread: Int,
        preload: Int,
        preloadCleared: Boolean,
        reasons: List<String>,
    ): String {
        val line = StringBuilder("list=")
        line.append(Integer.toHexString(System.identityHashCode(items)))
        line.append(" items=").append(before)
        line.append(" removed=").append(removed)
        var i = 0
        while (i < active.filters.size) {
            line.append(' ').append(active.names.get(i)).append('=').append(hits[i])
            i++
        }
        if (active.counts) line.append(" unreadCounts=").append(unread)
        line.append(" preload=").append(preload)
        if (preloadCleared) line.append(" cleared")
        if (reasons.size != 0) line.append(" dropped=").append(reasons)
        val text: String? = line.toString()
        return text ?: ""
    }

    @Suppress("UNCHECKED_CAST")
    private fun itemsOf(value: Any?): JavaList<Any?>? {
        if (value is List<*>) return value as JavaList<Any?>
        val items = Reflect.property(value, "getItems", "items")
        return if (items is List<*>) items as JavaList<Any?> else null
    }

    private fun containsText(value: String, needle: String): Boolean {
        if (needle.length == 0) return true
        if (needle.length > value.length) return false
        var start = 0
        while (start <= value.length - needle.length) {
            var index = 0
            while (index < needle.length && value[start + index] == needle[index]) index++
            if (index == needle.length) return true
            start++
        }
        return false
    }

    private fun lowerAscii(value: String): String {
        val out = StringBuilder(value.length)
        var index = 0
        while (index < value.length) {
            val ch = value[index]
            out.append(if (ch >= 'A' && ch <= 'Z') (ch.code + 32).toChar() else ch)
            index++
        }
        val text: String? = out.toString()
        return text ?: value
    }

    private class Active(
        @JvmField val filters: List<IFilter>,
        @JvmField val names: List<String>,
        @JvmField val counts: Boolean,
        @JvmField val adsFilter: IFilter?,
    )
}

package app.onlynazril.extension.tiktok.settings

import android.content.Context

/**
 * The feed filter's own switches, kept apart from HandleSettings so a name, a region or a post time
 * cannot change what the feed contains, and a filter cannot change what a name shows.
 *
 * Ads and TikTok Shop posts have switches, both on by default. Survey cards, LIVE and drama have
 * their own, all off by default, so a feed change is opt-in. The two count filters do not have a
 * switch: the range is their switch, and that same range refuses out-of-range videos from the
 * local cold cache.
 *
 * A range is kept as the string the screen shows back. Anything that does not parse falls back to
 * the whole range: a filter that cannot read its own bound must not hide a video.
 */
object FeedFilterSettings {
    private const val KEY_ADS = "feed_filter_ads"
    private const val KEY_VIEWS_RANGE = "feed_filter_views_range"
    private const val KEY_LIKES_RANGE = "feed_filter_likes_range"
    private const val KEY_SURVEY = "feed_filter_survey"
    private const val KEY_LIVE = "feed_filter_live"
    private const val KEY_DRAMA = "feed_filter_drama"
    private const val KEY_SHOP = "feed_filter_shop"

    private const val ADS_DEFAULT = true
    private const val SHOP_DEFAULT = true
    private const val CARD_DEFAULT = false

    private fun noRange(): LongArray = longArrayOf(0L, Long.MAX_VALUE)

    @JvmStatic
    fun isAdsEnabled(ctx: Context?): Boolean =
        SettingsStore.boolean(ctx, KEY_ADS, ADS_DEFAULT)

    @JvmStatic
    fun isAdsEnabled(): Boolean = isAdsEnabled(HandleSettings.appContext())

    @JvmStatic
    fun setAdsEnabled(ctx: Context?, value: Boolean) {
        SettingsStore.putBoolean(ctx, KEY_ADS, value)
    }

    /** Survey cards, inserted into the feed as their own item. Off by default. */
    @JvmStatic
    fun isSurveyEnabled(ctx: Context?): Boolean =
        SettingsStore.boolean(ctx, KEY_SURVEY, CARD_DEFAULT)

    @JvmStatic
    fun isSurveyEnabled(): Boolean = isSurveyEnabled(HandleSettings.appContext())

    @JvmStatic
    fun setSurveyEnabled(ctx: Context?, value: Boolean) {
        SettingsStore.putBoolean(ctx, KEY_SURVEY, value)
    }

    /** LIVE videos, rooms and the LIVE entry card. Off by default. */
    @JvmStatic
    fun isLiveEnabled(ctx: Context?): Boolean =
        SettingsStore.boolean(ctx, KEY_LIVE, CARD_DEFAULT)

    @JvmStatic
    fun isLiveEnabled(): Boolean = isLiveEnabled(HandleSettings.appContext())

    @JvmStatic
    fun setLiveEnabled(ctx: Context?, value: Boolean) {
        SettingsStore.putBoolean(ctx, KEY_LIVE, value)
    }

    /** Mini-drama and series videos. Off by default. */
    @JvmStatic
    fun isDramaEnabled(ctx: Context?): Boolean =
        SettingsStore.boolean(ctx, KEY_DRAMA, CARD_DEFAULT)

    @JvmStatic
    fun isDramaEnabled(): Boolean = isDramaEnabled(HandleSettings.appContext())

    @JvmStatic
    fun setDramaEnabled(ctx: Context?, value: Boolean) {
        SettingsStore.putBoolean(ctx, KEY_DRAMA, value)
    }

    /** TikTok Shop posts carrying shop or product anchors. On by default with ads. */
    @JvmStatic
    fun isShopEnabled(ctx: Context?): Boolean =
        SettingsStore.boolean(ctx, KEY_SHOP, SHOP_DEFAULT)

    @JvmStatic
    fun isShopEnabled(): Boolean = isShopEnabled(HandleSettings.appContext())

    @JvmStatic
    fun setShopEnabled(ctx: Context?, value: Boolean) {
        SettingsStore.putBoolean(ctx, KEY_SHOP, value)
    }

    /** The play-count range the views filter keeps, or the whole range when none is set. */
    @JvmStatic
    fun minMaxViews(): LongArray = range(KEY_VIEWS_RANGE)

    /** The digg-count range the likes filter keeps, or the whole range when none is set. */
    @JvmStatic
    fun minMaxLikes(): LongArray = range(KEY_LIKES_RANGE)

    @JvmStatic
    fun setViewsRange(ctx: Context?, min: Long, max: Long) {
        SettingsStore.putString(ctx, KEY_VIEWS_RANGE, "$min-$max")
    }

    @JvmStatic
    fun setLikesRange(ctx: Context?, min: Long, max: Long) {
        SettingsStore.putString(ctx, KEY_LIKES_RANGE, "$min-$max")
    }

    private fun range(key: String): LongArray {
        val ctx = HandleSettings.appContext() ?: return noRange()
        return parse(SettingsStore.string(ctx, key))
    }

    /** `min-max`, both non-negative and min <= max. Anything else is the whole range. */
    private fun parse(value: String?): LongArray {
        if (value == null) return noRange()
        val dash = value.indexOf('-')
        if (dash <= 0 || dash >= value.length - 1) return noRange()
        for (index in value.indices) {
            if (index != dash && (value[index] < '0' || value[index] > '9')) {
                return noRange()
            }
        }
        try {
            val min = value.substring(0, dash).toLong()
            val max = value.substring(dash + 1).toLong()
            if (min < 0 || max < min) return noRange()
            return longArrayOf(min, max)
        } catch (_: NumberFormatException) {
            return noRange()
        }
    }
}

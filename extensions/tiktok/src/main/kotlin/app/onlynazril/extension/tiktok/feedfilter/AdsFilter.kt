@file:Suppress("PLATFORM_CLASS_MAPPED_TO_KOTLIN")

package app.onlynazril.extension.tiktok.feedfilter

import java.lang.Boolean as JavaBoolean

import app.onlynazril.extension.tiktok.internal.Reflect

/**
 * Ads.
 *
 * Five signals, because the app does not use one: isAd for a plain ad, isSoftAd for the milder
 * unit, isWithPromotionalMusic for a boosted song, a raw-ad payload that only an ad carries, and
 * the pseudo-ad payload stored under commerceVideoAuthInfo instead of awemeRawAd. Any of them is
 * enough, and each is read by name for the same reason as everywhere else in the extension: a
 * build that renames one costs that signal, not the filter.
 *
 * Stateless, so the process shares one instance.
 */
object AdsFilter : IFilter {
    override fun shouldRemove(item: Any?): Boolean {
        if (isTrue(Reflect.property(item, "isAd", "isAd"))
            || isTrue(Reflect.property(item, "isSoftAd", "isSoftAd"))
            || isTrue(Reflect.property(item, "isWithPromotionalMusic", "isWithPromotionalMusic"))
            || Reflect.property(item, "getAwemeRawAd", "awemeRawAd") != null
        ) {
            return true
        }
        val commerce = Reflect.property(
            item,
            "getCommerceVideoAuthInfo",
            "mCommerceVideoAuthInfo",
        )
        if (commerce == null) return false
        return isTrue(Reflect.property(commerce, "isPseudoAd", "isPseudoAd"))
            || Reflect.property(commerce, "getPseudoAdData", "pseudoAdData") != null
    }

    private fun isTrue(value: Any?): Boolean = JavaBoolean.TRUE.equals(value)

    override fun reason(item: Any?): String = "ad"
}

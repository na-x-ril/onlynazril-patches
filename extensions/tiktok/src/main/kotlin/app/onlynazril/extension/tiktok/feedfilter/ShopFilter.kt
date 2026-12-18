@file:Suppress("PLATFORM_CLASS_MAPPED_TO_KOTLIN")

package app.onlynazril.extension.tiktok.feedfilter

import app.onlynazril.extension.tiktok.internal.Reflect

/**
 * TikTok Shop posts: videos carrying a shop, product, showcase or shop-identity anchor.
 *
 * The anchor type values are the TYPE values of TikTok's anchor enum on 48.2.4: SHOP=3,
 * ANCHOR_SHOP_LINK=6, ANCHOR_SHOP_WINDOW=33, ANCHOR_SHOP_MIX=35, BA_PRODUCT_ANCHOR=76,
 * ANCHOR_SHOWCASE=89, SHOP_IDENTITY_ANCHOR=130 and POI_PRODUCT_ANCHOR=131. Both the modern
 * Anchor.anchorInfo and anchors and the legacy anchors list are checked, and a populated shopLinkStruct
 * is enough on its own.
 *
 * Stateless, so the process shares one instance.
 */
object ShopFilter : IFilter {
    private val SHOP_TYPES = intArrayOf(3, 6, 33, 35, 76, 89, 130, 131)

    override fun shouldRemove(item: Any?): Boolean {
        if (item == null) return false
        val anchor = Reflect.property(item, "getAnchor", "anchor")
        if (anchor != null) {
            if (Reflect.readField(anchor, "shopLinkStruct") != null) return true
            if (isShopAnchor(Reflect.property(anchor, "getAnchorInfo", "anchorInfo"))) {
                return true
            }
        }
        val anchors = Reflect.property(item, "getAnchors", "anchors")
        if (anchors is List<*>) {
            var index = 0
            while (index < anchors.size) {
                if (isShopAnchor(anchors.get(index))) return true
                index++
            }
        }
        val legacy = Reflect.property(item, "getAnchorInfo", "anchorInfo")
        if (legacy != null && matchesType(Reflect.property(legacy, "getType", "type"))) {
            return true
        }
        return false
    }

    private fun isShopAnchor(anchor: Any?): Boolean {
        if (anchor == null) return false
        return matchesType(Reflect.property(anchor, "getType", "type"))
    }

    private fun matchesType(value: Any?): Boolean {
        if (value !is Number) return false
        val type = value.toInt()
        var index = 0
        while (index < SHOP_TYPES.size) {
            if (SHOP_TYPES[index] == type) return true
            index++
        }
        return false
    }

    override fun reason(item: Any?): String = "shop"
}

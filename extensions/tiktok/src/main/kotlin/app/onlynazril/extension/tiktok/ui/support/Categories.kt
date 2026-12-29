@file:Suppress("PLATFORM_CLASS_MAPPED_TO_KOTLIN")

package app.onlynazril.extension.tiktok.ui.support

/** Category titles shared by the root page and the settings search index. */
internal const val CATEGORY_FEED = "Feed"
internal const val CATEGORY_CONTENT = "Content & appearance"
internal const val CATEGORY_PRIVACY = "Privacy"
internal const val CATEGORY_DOWNLOAD = "Download"
internal const val CATEGORY_MISC = "Misc"
internal const val CATEGORY_ABOUT = "About"

internal const val CATEGORY_ID_FEED = "feed"
internal const val CATEGORY_ID_CONTENT = "content"
internal const val CATEGORY_ID_PRIVACY = "privacy"
internal const val CATEGORY_ID_DOWNLOAD = "download"
internal const val CATEGORY_ID_MISC = "misc"
internal const val CATEGORY_ID_ABOUT = "about"

/** Stable id for routing, with a display title that may change without breaking keys. */
internal class CategoryInfo(val id: String, val title: String, val summary: String)

internal object Category {
    @JvmField val FEED = CategoryInfo(
        CATEGORY_ID_FEED,
        CATEGORY_FEED,
        "Handle, region, post time, feed filters and pause search.",
    )
    @JvmField val CONTENT = CategoryInfo(
        CATEGORY_ID_CONTENT,
        CATEGORY_CONTENT,
        "Comment copy, custom font and profile background.",
    )
    @JvmField val PRIVACY = CategoryInfo(
        CATEGORY_ID_PRIVACY,
        CATEGORY_PRIVACY,
        "The risk-control CAPTCHA puzzle.",
    )
    @JvmField val DOWNLOAD = CategoryInfo(
        CATEGORY_ID_DOWNLOAD,
        CATEGORY_DOWNLOAD,
        "Watermark, share sheets and quality.",
    )
    @JvmField val MISC = CategoryInfo(
        CATEGORY_ID_MISC,
        CATEGORY_MISC,
        "More tweaks, display refresh rate, feature flags and the settings backup.",
    )
    @JvmField val ABOUT = CategoryInfo(
        CATEGORY_ID_ABOUT,
        CATEGORY_ABOUT,
        "Build, diagnostics and restart.",
    )
    @JvmField val ALL: Array<CategoryInfo> = arrayOf(FEED, CONTENT, PRIVACY, DOWNLOAD, MISC, ABOUT)
}

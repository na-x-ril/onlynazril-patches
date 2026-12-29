@file:Suppress("PLATFORM_CLASS_MAPPED_TO_KOTLIN")

package app.onlynazril.extension.tiktok.ui.navigation

import app.onlynazril.extension.tiktok.ui.support.CategoryInfo

internal const val ROUTE_KEY_ROOT = "root"
internal const val ROUTE_KEY_SEARCH = "search"
internal const val ROUTE_KEY_FLAGS = "flags"
private const val CATEGORY_KEY_PREFIX = "category:"

/** A typed destination. Arguments live on the route type instead of an untyped string map. */
internal interface NavRoute {
    val key: String
}

internal class RootRoute : NavRoute {
    override val key: String = ROUTE_KEY_ROOT
}

internal class SearchRoute : NavRoute {
    override val key: String = ROUTE_KEY_SEARCH
}

internal class FlagsRoute : NavRoute {
    override val key: String = ROUTE_KEY_FLAGS
}

internal class CategoryRoute(
    val category: CategoryInfo,
    val highlight: String?,
) : NavRoute {
    // Category id is stable and unique, unlike a display title that can be translated or reused.
    override val key: String = CATEGORY_KEY_PREFIX + category.id
}

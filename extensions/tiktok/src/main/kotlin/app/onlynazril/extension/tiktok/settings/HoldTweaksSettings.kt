package app.onlynazril.extension.tiktok.settings

import android.content.Context

/** Which bottom-bar tab opens Tweaks on a long press. Defaults to Home. */
object HoldTweaksSettings {
    private const val KEY = "tweaks_hold_tab"

    const val HOME = 1
    const val PROFILE = 2

    @JvmField
    val TARGETS: IntArray = intArrayOf(HOME, PROFILE)

    @JvmStatic
    fun target(ctx: Context?): Int {
        val value = SettingsStore.int(ctx, KEY, HOME)
        return if (value in TARGETS) value else HOME
    }

    @JvmStatic
    fun setTarget(ctx: Context?, value: Int) {
        val stored = if (value in TARGETS) value else HOME
        SettingsStore.putInt(ctx, KEY, stored)
    }
}

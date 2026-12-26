package app.onlynazril.extension.tiktok.settings

import android.content.Context
import android.content.SharedPreferences

/** Which bottom-bar tab opens Tweaks on a long press. Defaults to Home. */
object HoldTweaksSettings {
    private const val PREFS = "tiktokHandle_prefs"
    private const val KEY = "tweaks_hold_tab"

    const val HOME = 1
    const val PROFILE = 2

    @JvmField
    val TARGETS: IntArray = intArrayOf(HOME, PROFILE)

    @JvmStatic
    fun target(ctx: Context?): Int {
        if (ctx == null) return HOME
        val value = prefs(ctx).getInt(KEY, HOME)
        var index = 0
        while (index < TARGETS.size) {
            if (TARGETS[index] == value) return value
            index++
        }
        return HOME
    }

    @JvmStatic
    fun setTarget(ctx: Context?, value: Int) {
        if (ctx == null) return
        var stored = HOME
        var index = 0
        while (index < TARGETS.size) {
            if (TARGETS[index] == value) {
                stored = value
                break
            }
            index++
        }
        prefs(ctx).edit().putInt(KEY, stored).apply()
    }

    private fun prefs(ctx: Context): SharedPreferences =
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}

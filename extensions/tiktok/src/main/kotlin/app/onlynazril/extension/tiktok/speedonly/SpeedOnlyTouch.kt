package app.onlynazril.extension.tiktok.speedonly

import android.view.MotionEvent
import android.view.View

import app.onlynazril.extension.tiktok.internal.AppContext
import app.onlynazril.extension.tiktok.settings.SpeedOnlySettings

/**
 * The feed cell's guard for a hold that starts on the like or comment button.
 *
 * TikTok's speed-up zone check refuses a down over either button. The patch turns that refusal
 * around and reports the point here, which marks the gesture as a button one. From then on the
 * button's own long press is silenced, and a release after the speed-up delay is turned into a
 * cancel: the running 2x stops and the button never clicks. A tap is shorter than that delay, so it
 * still likes or opens the comments.
 */
object SpeedOnlyTouch {
    /** TikTok schedules its own 2x on a long press at 300 ms. */
    private const val HOLD_MS = 250L

    /** Set by allowZone: the down is over the like or comment button. */
    @Volatile
    private var buttonZone = false

    @Volatile
    private var downAt = 0L

    /** The switch, cached from the gesture being handled: the zone check has no context. */
    @Volatile
    private var enabled: Boolean? = null

    /**
     * Called from the cell root's touch dispatch before anything else. True means the release was
     * consumed here.
     */
    @JvmStatic
    fun consume(root: View?, event: MotionEvent?): Boolean {
        if (root == null || event == null) return false
        var on: Boolean
        try {
            on = SpeedOnlySettings.isEnabled(root.context)
        } catch (_: Throwable) {
            // A damaged preferences file must not take a touch dispatch down with it.
            on = true
        }
        enabled = on
        if (!on) return false
        val action = event.actionMasked
        if (action == MotionEvent.ACTION_DOWN) {
            buttonZone = false
            downAt = event.eventTime
            return false
        }
        if (action == MotionEvent.ACTION_CANCEL) {
            buttonZone = false
            return false
        }
        if (action != MotionEvent.ACTION_UP) return false

        val hold = event.eventTime - downAt >= HOLD_MS
        val swallowed = buttonZone && hold
        buttonZone = false
        if (!swallowed) return false
        cancel(root, event)
        return true
    }

    /**
     * Asked by the speed-up zone check where it would refuse the like or comment button. With the
     * switch on the point becomes a speed-up zone and the gesture is marked, so the 2x starts
     * there; with it off the refusal stands and nothing changes.
     */
    @JvmStatic
    fun allowZone(): Boolean {
        var on = enabled
        if (on == null) {
            try {
                on = SpeedOnlySettings.isEnabled(AppContext.get())
            } catch (_: Throwable) {
                on = false
            }
            enabled = on
        }
        if (!on) return false
        buttonZone = true
        return true
    }

    /** Called by the button actions themselves: a long press must not fire during the hold. */
    @JvmStatic
    fun buttonZone(): Boolean = buttonZone

    /**
     * Hands the method a cancel so a running speed-up stops and the views under the finger clear
     * their press. The real release never reaches them.
     */
    private fun cancel(root: View, event: MotionEvent) {
        val cancel = MotionEvent.obtain(event)
        cancel.action = MotionEvent.ACTION_CANCEL
        try {
            root.dispatchTouchEvent(cancel)
        } catch (_: Throwable) {
            // A cell torn down mid-gesture has nothing left to cancel.
        } finally {
            cancel.recycle()
        }
    }
}

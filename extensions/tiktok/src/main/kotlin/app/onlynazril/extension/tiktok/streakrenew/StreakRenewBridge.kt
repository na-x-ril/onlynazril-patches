package app.onlynazril.extension.tiktok.streakrenew

import android.app.Activity
import android.content.Context

import app.onlynazril.extension.tiktok.internal.Debug
import app.onlynazril.extension.tiktok.internal.Reflect
import app.onlynazril.extension.tiktok.settings.HandleSettings
import app.onlynazril.extension.tiktok.settings.StreakRenewSettings
import app.onlynazril.extension.tiktok.settings.TikTokActivityHook

import java.time.ZoneId
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Bridges the streak surfaces into the daily auto-send.
 *
 * The alarm (`StreakScheduler`, manifest receiver) owns the actual firing. This bridge re-arms
 * the alarm on resume, catches up today's send off the main thread when the app opens after a
 * reboot or a missed alarm, and adds one local day to the displayed streak only after the host
 * confirmed at least one send.
 */
object StreakRenewBridge {

    private val catchUpRunning = AtomicBoolean(false)

    /** The raw streak value plus the pending day while today's send has been confirmed. */
    @JvmStatic
    fun effectiveStreak(rawStreak: Int): Int {
        if (rawStreak <= 0) return rawStreak
        val app = HandleSettings.appContext() ?: return rawStreak
        if (!StreakRenewSettings.isEnabled(app)) return rawStreak
        val today = StreakRenewSettings.epochDay(
            System.currentTimeMillis(),
            ZoneId.systemDefault(),
        )
        if (StreakRenewSettings.lastFiredDay(app) != today) return rawStreak
        return rawStreak + 1
    }

    /**
     * Runs where the render reads `StreakData.streak`.
     *
     * The branch above that read (null, ended, zero) still runs unpatched, so an ended streak
     * is never resurrected by the local day.
     */
    @JvmStatic
    fun onStreakRead(streakData: Any?): Int {
        if (streakData == null) return 0
        return try {
            val raw = readStreak(streakData) ?: 0
            if (!StreakRenewSettings.isEnabled()) raw else effectiveStreak(raw)
        } catch (failure: Throwable) {
            Debug.warn("streak renew: streak read failed", failure)
            0
        }
    }

    /**
     * Runs at every activity resume: re-arms the alarm and catches up today's send without
     * blocking the main thread. Sending is serialized by [sendToday], so a concurrent alarm
     * cannot deliver the same day twice.
     */
    @JvmStatic
    fun onActivityResume(activity: Activity?) {
        if (activity == null) return
        val app = activity.applicationContext
        try {
            if (StreakRenewSettings.isEnablePending(app) &&
                BackgroundPowerPrompt.isIgnoringRestrictions(app)
            ) {
                StreakRenewSettings.setEnabled(app, true)
                StreakRenewSettings.setEnablePending(app, false)
                scheduleCheck(app)
                TikTokActivityHook.refreshScreen()
            }
            if (!StreakRenewSettings.isEnabled(app)) return
        } catch (failure: Throwable) {
            Debug.warn("streak renew: resume settings check failed", failure)
            return
        }
        try {
            StreakScheduler.schedule(app)
        } catch (failure: Throwable) {
            Debug.warn("streak renew: resume scheduling failed", failure)
        }
        try {
            BackgroundPowerPrompt.maybePrompt(activity)
        } catch (failure: Throwable) {
            Debug.warn("streak renew: power prompt failed", failure)
        }
        try {
            requestCatchUp(app)
        } catch (failure: Throwable) {
            Debug.warn("streak renew: resume catch-up failed", failure)
        }
    }

    @JvmStatic
    fun scheduleCheck(context: Context?) {
        val app = context?.applicationContext ?: return
        try {
            if (StreakRenewSettings.isEnabled(app)) {
                val now = System.currentTimeMillis()
                val zone = ZoneId.systemDefault()
                val today = StreakRenewSettings.epochDay(now, zone)
                if (StreakRenewSettings.isDueToday(
                        now,
                        StreakRenewSettings.secondsOfDay(app),
                        zone,
                    )
                ) {
                    // A settings edit after today's picked time moves the next alarm to tomorrow.
                    // Suppress the resume catch-up so that edit cannot fire today's send.
                    StreakRenewSettings.setCatchUpBlockedDay(app, today)
                } else if (StreakRenewSettings.catchUpBlockedDay(app) == today) {
                    // Picking a later time today re-enables the normal missed-alarm catch-up.
                    StreakRenewSettings.setCatchUpBlockedDay(app, -1L)
                }
                StreakScheduler.schedule(app)
            } else {
                StreakScheduler.cancel(app)
            }
        } catch (failure: Throwable) {
            Debug.warn("streak renew: scheduling failed", failure)
        }
    }

    /**
     * Sends today's message once, when it is due and not yet marked fired.
     *
     * Returns the number of confirmed messages; a positive result marks the day fired. Callers
     * are the alarm receiver and the resume catch-up. The check-and-send runs under one lock,
     * so two triggers cannot both send.
     */
    @JvmStatic
    @Synchronized
    fun sendToday(context: Context?): Int {
        val app = context?.applicationContext ?: return 0
        if (!StreakRenewSettings.isEnabled(app)) return 0
        val now = System.currentTimeMillis()
        val zone = ZoneId.systemDefault()
        val today = StreakRenewSettings.epochDay(now, zone)
        if (StreakRenewSettings.lastFiredDay(app) == today) return 0
        if (!StreakRenewSettings.isDueToday(now, StreakRenewSettings.secondsOfDay(app), zone)) {
            return 0
        }
        val sent = StreakSender.sendDaily(app)
        if (sent <= 0) {
            Debug.warn("streak renew: send delivered nothing, will retry (sent=$sent)")
            return 0
        }
        StreakRenewSettings.setLastFiredDay(app, today)
        Debug.info("streak renew: sent and marked day $today (sent=$sent)")
        return sent
    }

    /**
     * Resume-only send for a missed alarm. Suppressed for a day whose streak settings were edited
     * after the picked time, so changing a setting cannot trigger an immediate send. The alarm
     * receiver calls [sendToday] directly and is not affected.
     */
    @JvmStatic
    @Synchronized
    fun catchUpToday(context: Context?): Int {
        val app = context?.applicationContext ?: return 0
        val now = System.currentTimeMillis()
        val today = StreakRenewSettings.epochDay(now, ZoneId.systemDefault())
        if (StreakRenewSettings.catchUpBlockedDay(app) == today) return 0
        return sendToday(app)
    }

    private fun requestCatchUp(context: Context) {
        if (!catchUpRunning.compareAndSet(false, true)) return
        val app = context.applicationContext
        Thread({
            try {
                if (StreakRenewSettings.isEnabled(app)) {
                    catchUpToday(app)
                }
            } catch (failure: Throwable) {
                Debug.warn("streak renew: catch-up failed", failure)
            } finally {
                catchUpRunning.set(false)
            }
        }, "streak-catchup").start()
    }

    private fun readStreak(streakData: Any): Int? {
        val value = Reflect.property(streakData, "getStreak", "streak")
        return (value as? Number)?.toInt()
    }
}

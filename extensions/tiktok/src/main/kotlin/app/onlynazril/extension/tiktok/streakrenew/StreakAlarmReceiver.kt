package app.onlynazril.extension.tiktok.streakrenew

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.PowerManager

import app.onlynazril.extension.tiktok.internal.Debug
import app.onlynazril.extension.tiktok.settings.StreakRenewSettings

import java.time.ZoneId

/**
 * Manifest-registered receiver for the daily streak alarm and for boot.
 *
 * The alarm wake-up arms the next day's alarm immediately, then runs the send on a worker
 * thread under `goAsync()` and a partial wake lock. A fresh process may not have the IM core
 * ready when the alarm lands, so delivery retries with a short delay; the app's resume catch-up
 * covers a day whose retries all missed.
 */
class StreakAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context?, intent: Intent?) {
        val app = context?.applicationContext ?: return
        try {
            if (!StreakRenewSettings.isEnabled(app)) return
            when (intent?.action) {
                StreakScheduler.ACTION_FIRE -> startFire(app)
                Intent.ACTION_BOOT_COMPLETED,
                Intent.ACTION_TIME_CHANGED,
                Intent.ACTION_TIMEZONE_CHANGED -> StreakScheduler.schedule(app)
            }
        } catch (failure: Throwable) {
            Debug.warn("streak renew: receiver failed", failure)
        }
    }

    private fun startFire(app: Context) {
        // The next day's alarm is armed before the send can fail or the process can die.
        StreakScheduler.schedule(app)
        val pending = goAsync()
        val maxAttempts = StreakRenewSettings.retryAttempts(app)
        val wakeLock = acquireWakeLock(app, maxAttempts)
        try {
            Thread({
                try {
                    deliver(app, maxAttempts)
                } catch (failure: Throwable) {
                    Debug.warn("streak renew: alarm send failed", failure)
                } finally {
                    releaseWakeLock(wakeLock)
                    pending.finish()
                }
            }, "streak-alarm").start()
        } catch (failure: Throwable) {
            releaseWakeLock(wakeLock)
            pending.finish()
            Debug.warn("streak renew: alarm thread failed", failure)
        }
    }

    private fun deliver(app: Context, maxAttempts: Int) {
        val zone = ZoneId.systemDefault()
        var attempt = 0
        while (attempt < maxAttempts) {
            if (!StreakRenewSettings.isEnabled(app)) return
            val now = System.currentTimeMillis()
            val today = StreakRenewSettings.epochDay(now, zone)
            if (StreakRenewSettings.lastFiredDay(app) == today) return
            if (!StreakRenewSettings.isDueToday(now, StreakRenewSettings.secondsOfDay(app), zone)) {
                return
            }
            val sent = StreakRenewBridge.sendToday(app)
            if (sent > 0) return
            attempt++
            if (attempt < maxAttempts) {
                try {
                    Thread.sleep(RETRY_DELAY_MS)
                } catch (_: InterruptedException) {
                    return
                }
            }
        }
        Debug.warn("streak renew: alarm delivered nothing (attempts=$attempt)")
    }

    private fun acquireWakeLock(app: Context, maxAttempts: Int): PowerManager.WakeLock? {
        return try {
            val power = app.getSystemService(Context.POWER_SERVICE) as? PowerManager
            val lock = power?.newWakeLock(
                PowerManager.PARTIAL_WAKE_LOCK,
                "streakrenew:daily",
            )
            val timeout = WAKE_LOCK_TIMEOUT_MS + maxAttempts * RETRY_DELAY_MS
            lock?.acquire(timeout)
            lock
        } catch (failure: Throwable) {
            Debug.warn("streak renew: wake lock unavailable", failure)
            null
        }
    }

    private fun releaseWakeLock(lock: PowerManager.WakeLock?) {
        try {
            if (lock?.isHeld == true) lock.release()
        } catch (_: Throwable) {
        }
    }

    private companion object {
        const val RETRY_DELAY_MS = 5_000L
        const val WAKE_LOCK_TIMEOUT_MS = 60_000L
    }
}

package app.onlynazril.extension.tiktok.streakrenew

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build

import app.onlynazril.extension.tiktok.internal.Debug
import app.onlynazril.extension.tiktok.settings.StreakRenewSettings

import java.time.ZoneId

/**
 * Arms the one daily exact alarm for the streak auto-send.
 *
 * The alarm receiver is registered in the patched manifest, so it fires with the app closed and
 * is re-armed after a reboot by the boot receiver. A powered-off device still sends nothing:
 * nothing runs while Android is off, and the missed day is picked up on the next boot or app open
 * only when today is still due. Exact alarms use the user-visible exact-alarm grant when
 * available; without it the scheduler falls back to an inexact idle alarm, because Android 14+
 * also rejects `setAlarmClock` without that grant.
 */
object StreakScheduler {
    const val ACTION_FIRE = "app.onlynazril.extension.tiktok.streakrenew.FIRE"
    const val ACTION_BOOT = "android.intent.action.BOOT_COMPLETED"

    private const val REQUEST_CODE = 4211

    @JvmStatic
    fun schedule(context: Context?) {
        val app = context?.applicationContext ?: return
        try {
            cancelAlarm(app)
            if (!StreakRenewSettings.isEnabled(app)) return
            val trigger = StreakRenewSettings.nextTriggerMillis(
                System.currentTimeMillis(),
                StreakRenewSettings.secondsOfDay(app),
                ZoneId.systemDefault(),
            )
            val alarm = app.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            val pending = fireIntent(app)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !alarm.canScheduleExactAlarms()) {
                alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, trigger, pending)
                Debug.warn(
                    "streak renew: exact grant denied, inexact alarm armed",
                    IllegalStateException("trigger=$trigger"),
                )
            } else {
                alarm.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, trigger, pending)
                Debug.warn(
                    "streak renew: exact alarm armed",
                    IllegalStateException("trigger=$trigger"),
                )
            }
        } catch (failure: Throwable) {
            Debug.warn("streak renew: scheduling failed", failure)
        }
    }

    @JvmStatic
    fun cancel(context: Context?) {
        val app = context?.applicationContext ?: return
        try {
            cancelAlarm(app)
        } catch (failure: Throwable) {
            Debug.warn("streak renew: cancel failed", failure)
        }
    }

    private fun cancelAlarm(app: Context) {
        val alarm = app.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        alarm.cancel(fireIntent(app))
    }

    private fun fireIntent(app: Context): PendingIntent {
        val intent = Intent(app, StreakAlarmReceiver::class.java).setAction(ACTION_FIRE)
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        return PendingIntent.getBroadcast(app, REQUEST_CODE, intent, flags)
    }
}

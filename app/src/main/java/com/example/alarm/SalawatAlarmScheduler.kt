package com.example.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.example.data.local.SalawatStore
import com.example.receiver.SalawatReceiver

object SalawatAlarmScheduler {
    private const val REQUEST_CODE = 6201
    private const val SNOOZE_REQUEST_CODE = 6203

    fun scheduleNext(context: Context) {
        val settings = SalawatStore.load(context)
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val pi = buildPendingIntent(context, REQUEST_CODE)
        am.cancel(pi)
        if (!settings.enabled) return

        val triggerAt = System.currentTimeMillis() + settings.intervalMinutes.coerceIn(15, 720) * 60_000L
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
            } else {
                am.set(AlarmManager.RTC_WAKEUP, triggerAt, pi)
            }
        }
    }

    fun scheduleSnooze(context: Context, minutes: Int = 10) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val pi = buildPendingIntent(context, SNOOZE_REQUEST_CODE)
        am.cancel(pi)
        val triggerAt = System.currentTimeMillis() + minutes.coerceIn(5, 60) * 60_000L
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
            } else {
                am.set(AlarmManager.RTC_WAKEUP, triggerAt, pi)
            }
        }
    }

    fun cancel(context: Context) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        am.cancel(buildPendingIntent(context, REQUEST_CODE))
        am.cancel(buildPendingIntent(context, SNOOZE_REQUEST_CODE))
    }

    private fun buildPendingIntent(context: Context, requestCode: Int): PendingIntent {
        val intent = Intent(context, SalawatReceiver::class.java).apply {
            action = SalawatReceiver.ACTION_SALAWAT_REMINDER
        }
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}

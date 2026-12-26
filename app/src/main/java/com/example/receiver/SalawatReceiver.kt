package com.example.receiver

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.alarm.PermissionsHelper
import com.example.alarm.SalawatAlarmScheduler
import com.example.data.local.SalawatAudioLibrary
import com.example.data.local.SalawatStore
import com.example.data.model.VerifiedSalawatLibrary
import com.example.service.AdhanPlaybackService
import com.example.service.QuranMediaEngine

class SalawatReceiver : BroadcastReceiver() {

    companion object {
        const val ACTION_SALAWAT_REMINDER = "com.example.action.SALAWAT_REMINDER"
        const val ACTION_SNOOZE_SALAWAT = "com.example.action.SNOOZE_SALAWAT"
        const val EXTRA_OPEN_SALAWAT = "extra_open_salawat_screen"
        private const val CHANNEL_ID = "darb_salawat_reminder_channel"
        private const val NOTIFICATION_ID = 6202
    }

    override fun onReceive(context: Context, intent: Intent?) {
        val appCtx = context.applicationContext

        if (intent?.action == ACTION_SNOOZE_SALAWAT) {
            SalawatAudioLibrary.stopPlayback(appCtx)
            val nm = appCtx.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            nm?.cancel(NOTIFICATION_ID)
            SalawatAlarmScheduler.scheduleSnooze(appCtx, 10)
            return
        }

        val settings = SalawatStore.load(appCtx)
        if (!settings.enabled) return

        if (SalawatStore.shouldSendNow(settings) && PermissionsHelper.isNotificationGranted(appCtx)) {
            val phrase = VerifiedSalawatLibrary.byId(settings.selectedPhraseId)
            val selectedTrack = SalawatAudioLibrary.pickNextTrack(appCtx)

            val trackLabel = if (selectedTrack != null) {
                "صوت: ${selectedTrack.displayName}"
            } else {
                phrase.sourceArabic
            }

            postNotification(appCtx, phrase.titleArabic, phrase.textArabic, trackLabel)
            SalawatStore.recordReminderSent(appCtx, phrase.titleArabic, trackLabel)

            // Play real imported audio only when Adhan and Quran players are NOT active (prevent overlapping playback)
            val isOtherAudioPlaying = AdhanPlaybackService.isActivelyPlayingOrLoading() ||
                QuranMediaEngine.surahPlayer.state.value.isPlaying
            if (selectedTrack != null && !isOtherAudioPlaying) {
                SalawatAudioLibrary.playTrack(appCtx, selectedTrack)
            }
        }

        // Rolling schedule for next interval
        SalawatAlarmScheduler.scheduleNext(appCtx)
    }

    private fun postNotification(context: Context, title: String, text: String, source: String) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "تذكير الصلاة على النبي ﷺ",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "إشعارات لطيفة لتذكيرك بالصلاة والسلام على رسول الله ﷺ"
            }
            nm.createNotificationChannel(channel)
        }

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_OPEN_SALAWAT, true)
        }
        val pi = PendingIntent.getActivity(
            context,
            NOTIFICATION_ID,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val snoozeIntent = Intent(context, SalawatReceiver::class.java).apply {
            action = ACTION_SNOOZE_SALAWAT
        }
        val snoozePi = PendingIntent.getBroadcast(
            context,
            NOTIFICATION_ID + 10,
            snoozeIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_mosque)
            .setColor(0xFFC8A04A.toInt())
            .setContentTitle("الصلاة على النبي ﷺ • $title")
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText("$text\n\n($source)"))
            .setContentIntent(pi)
            .addAction(0, "فتح ورد الصلاة ﷺ", pi)
            .addAction(0, "غفوة ١٠ دقائق", snoozePi)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()

        runCatching { nm.notify(NOTIFICATION_ID, notification) }
    }
}

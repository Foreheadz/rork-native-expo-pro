package com.rork.foreheadz.services

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import com.rork.foreheadz.MainActivity
import com.rork.foreheadz.R

/** Fires the noon Daily Challenge reminder and re-arms tomorrow's alarm. */
class DailyReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (!DailyChallengeService.state.value.remindersEnabled) return

        // Only ever post around noon. A stale alarm from an older build (or one the
        // system fired at an odd hour) just re-arms for the next noon silently.
        val hour = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
        if (hour !in 12..13) {
            DailyChallengeService.scheduleReminder(context)
            return
        }

        val manager = context.getSystemService(NotificationManager::class.java)
        if (manager == null) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return

        val contentIntent = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java)
                .putExtra(MainActivity.EXTRA_OPEN_DAILY, true)
                .addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_CLEAR_TOP or
                        Intent.FLAG_ACTIVITY_SINGLE_TOP,
                ),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, DailyChallengeService.CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("Today's Forehead is live")
            .setContentText("Foreheadz Daily Challenge — 5 seconds, one shot 🧠")
            .setAutoCancel(true)
            .setContentIntent(contentIntent)
            .build()
        manager.notify(DailyChallengeService.notificationId(), notification)

        DailyChallengeService.scheduleReminder(context)
    }
}

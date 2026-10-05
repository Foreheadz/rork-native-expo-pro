package com.rork.foreheadz.services

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.rork.foreheadz.MainActivity
import com.rork.foreheadz.R
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Calendar
import java.util.concurrent.TimeUnit

/**
 * The once-a-day "today's face is live" notification and its permission flow. Fires at
 * 9:00 AM local time via WorkManager, every day, and taps open the challenge.
 */
object DailyReminder {
    const val CHANNEL_ID = "daily_reminder"
    const val NOTIFICATION_ID = 1001
    const val WORK_NAME = "daily_reminder"
    const val FIRE_HOUR = 9
    const val OPEN_DAILY_EXTRA = "open_daily"

    fun init(context: Context) {
        createChannel(context)
        sync(context)
    }

    private fun createChannel(context: Context) {
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Daily Challenge",
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply { description = "A once-a-day reminder that today's face is live" }
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    /** True when the OS notification permission still needs to be requested. */
    fun needsPermission(context: Context): Boolean =
        Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED

    /** The bell: turns the 9 AM reminder on or off (call after permission is granted). */
    fun setEnabled(context: Context, on: Boolean) {
        DailyStore.setRemindersAsked()
        if (!on) {
            DailyStore.setRemindersEnabled(false)
            cancel(context)
            return
        }
        DailyStore.setRemindersEnabled(true)
        schedule(context)
    }

    /** Re-applies the saved preference at launch (idempotent). */
    fun sync(context: Context) {
        if (DailyStore.remindersEnabled.value && !needsPermission(context)) {
            schedule(context)
        } else {
            cancel(context)
        }
    }

    private fun schedule(context: Context) {
        val appContext = context.applicationContext
        val now = Calendar.getInstance()
        val next = (now.clone() as Calendar).apply {
            if (get(Calendar.HOUR_OF_DAY) >= FIRE_HOUR) add(Calendar.DAY_OF_YEAR, 1)
            set(Calendar.HOUR_OF_DAY, FIRE_HOUR)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val request = PeriodicWorkRequestBuilder<DailyReminderWorker>(1, TimeUnit.DAYS)
            .setInitialDelay(next.timeInMillis - now.timeInMillis, TimeUnit.MILLISECONDS)
            .build()
        WorkManager.getInstance(appContext)
            .enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.KEEP, request)
    }

    fun cancel(context: Context) {
        val appContext = context.applicationContext
        WorkManager.getInstance(appContext).cancelUniqueWork(WORK_NAME)
        NotificationManagerCompat.from(appContext).cancel(NOTIFICATION_ID)
    }
}

/** Posts the 9 AM reminder and hands the tap to MainActivity via the [DailyDeepLink]. */
class DailyReminderWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val context = applicationContext
        if (DailyReminder.needsPermission(context)) return Result.success()
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(DailyReminder.OPEN_DAILY_EXTRA, true)
        }
        val pending = PendingIntent.getActivity(
            context,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, DailyReminder.CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("Today's face is live")
            .setContentText("Seven seconds, one guess — can you name today's forehead?")
            .setContentIntent(pending)
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(context).notify(DailyReminder.NOTIFICATION_ID, notification)
        return Result.success()
    }
}

/** Routes the app into the Daily screen from outside the UI (notification taps). */
object DailyDeepLink {
    private val _pending = MutableStateFlow(0)

    /** Incremented once per notification tap; navigation consumes each value once. */
    val pending: StateFlow<Int> = _pending.asStateFlow()

    fun request() {
        _pending.value += 1
    }
}

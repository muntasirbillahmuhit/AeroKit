package com.example.aerokit.notifications

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.Ringtone
import android.media.RingtoneManager
import android.os.Build
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.aerokit.MainActivity
import com.example.aerokit.R
import com.example.aerokit.data.PrecisionTimerEngine
import com.example.aerokit.ui.navigation.Screen

object TimerAlarmNotifier {
    private const val TAG = "TimerAlarmNotifier"
    const val CHANNEL_ID = "aerokit_timer_alarms"
    const val NOTIFICATION_ID = 4101
    const val ACTION_TIMER_FINISHED = "com.example.aerokit.ACTION_TIMER_FINISHED"
    const val ACTION_DISMISS_ALARM = "com.example.aerokit.ACTION_DISMISS_ALARM"
    const val EXTRA_LABEL = "extra_timer_label"
    const val EXTRA_SOUND = "extra_timer_sound"
    const val EXTRA_VIBRATE = "extra_timer_vibrate"
    const val EXTRA_NOTIFY = "extra_timer_notify"

    @Volatile
    private var activeRingtone: Ringtone? = null

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            if (nm.getNotificationChannel(CHANNEL_ID) == null) {
                val alarmUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                    ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                val audioAttrs = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "Countdown Timer Alarms",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "Alerts when an AeroKit countdown timer completes."
                    enableVibration(true)
                    setSound(alarmUri, audioAttrs)
                }
                nm.createNotificationChannel(channel)
            }
        }
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun canScheduleExactAlarms(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return false
        return try {
            alarmManager.canScheduleExactAlarms()
        } catch (e: Exception) {
            Log.w(TAG, "Unable to query exact alarm permission", e)
            false
        }
    }

    fun scheduleBackupAlarm(
        context: Context,
        triggerAtElapsedRealtimeMs: Long,
        label: String,
        playSound: Boolean,
        vibrate: Boolean,
        showNotification: Boolean
    ) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val pi = createAlarmPendingIntent(
            context = context,
            label = label,
            playSound = playSound,
            vibrate = vibrate,
            showNotification = showNotification,
            flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        ) ?: return
        val triggerAt = triggerAtElapsedRealtimeMs.coerceAtLeast(SystemClock.elapsedRealtime() + 250L)

        try {
            if (canScheduleExactAlarms(context)) {
                alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.ELAPSED_REALTIME_WAKEUP,
                    triggerAt,
                    pi
                )
            } else {
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.ELAPSED_REALTIME_WAKEUP,
                    triggerAt,
                    pi
                )
            }
        } catch (e: SecurityException) {
            Log.w(TAG, "Exact alarm denied by system, falling back to inexact idle alarm", e)
            try {
                alarmManager.setAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, triggerAt, pi)
            } catch (fallbackEx: Exception) {
                Log.e(TAG, "Failed to schedule fallback timer alarm", fallbackEx)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to schedule timer alarm", e)
        }
    }

    fun cancelBackupAlarm(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val existingPi = createAlarmPendingIntent(
            context = context,
            label = "Countdown Timer",
            playSound = true,
            vibrate = true,
            showNotification = true,
            flags = PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        ) ?: return
        try {
            alarmManager.cancel(existingPi)
            existingPi.cancel()
        } catch (e: Exception) {
            Log.w(TAG, "Failed to cancel timer alarm", e)
        }
    }

    private fun createAlarmPendingIntent(
        context: Context,
        label: String,
        playSound: Boolean,
        vibrate: Boolean,
        showNotification: Boolean,
        flags: Int
    ): PendingIntent? {
        val intent = Intent(context, TimerAlarmReceiver::class.java).apply {
            action = ACTION_TIMER_FINISHED
            putExtra(EXTRA_LABEL, label)
            putExtra(EXTRA_SOUND, playSound)
            putExtra(EXTRA_VIBRATE, vibrate)
            putExtra(EXTRA_NOTIFY, showNotification)
        }
        return PendingIntent.getBroadcast(
            context,
            NOTIFICATION_ID,
            intent,
            flags
        )
    }

    fun triggerAlarm(
        context: Context,
        label: String,
        playSound: Boolean,
        vibrate: Boolean,
        showNotification: Boolean
    ) {
        if (playSound) {
            startAlarmTone(context)
        }
        if (vibrate) {
            vibrateBurst(context)
        }
        if (showNotification && hasNotificationPermission(context)) {
            postCompletionNotification(context, label)
        }
    }

    fun postCompletionNotification(context: Context, label: String) {
        ensureChannel(context)
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra("route", Screen.CountdownTimer.route)
        }
        val openPi = PendingIntent.getActivity(
            context,
            NOTIFICATION_ID + 1,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val dismissIntent = Intent(context, TimerAlarmReceiver::class.java).apply {
            action = ACTION_DISMISS_ALARM
        }
        val dismissPi = PendingIntent.getBroadcast(
            context,
            NOTIFICATION_ID + 2,
            dismissIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val displayTitle = if (label.isBlank()) "Countdown Timer Complete" else "$label Complete"
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(displayTitle)
            .setContentText("Your AeroKit timer has reached 00:00.")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setAutoCancel(true)
            .setContentIntent(openPi)
            .addAction(0, "Dismiss", dismissPi)
            .build()

        try {
            nm.notify(NOTIFICATION_ID, notification)
        } catch (e: SecurityException) {
            Log.w(TAG, "Notification permission missing when posting timer alert", e)
        }
    }

    fun stopAlarm(context: Context) {
        try {
            activeRingtone?.stop()
        } catch (e: Exception) {
            Log.w(TAG, "Failed to stop active alarm ringtone", e)
        }
        activeRingtone = null

        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        nm?.cancel(NOTIFICATION_ID)
    }

    private fun startAlarmTone(context: Context) {
        try {
            activeRingtone?.stop()
            val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                ?: return
            val ringtone = RingtoneManager.getRingtone(context.applicationContext, uri)
            if (ringtone != null) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    ringtone.isLooping = true
                }
                activeRingtone = ringtone
                ringtone.play()
            }
        } catch (e: Exception) {
            Log.w(TAG, "Unable to play timer alarm tone", e)
        }
    }

    @Suppress("DEPRECATION")
    private fun vibrateBurst(context: Context) {
        try {
            val pattern = longArrayOf(0, 350, 200, 350, 200, 450)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                vm?.defaultVibrator?.vibrate(VibrationEffect.createWaveform(pattern, -1))
            } else {
                val vibrator = context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    vibrator?.vibrate(VibrationEffect.createWaveform(pattern, -1))
                } else {
                    vibrator?.vibrate(pattern, -1)
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Unable to vibrate on timer completion", e)
        }
    }
}

class TimerAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            TimerAlarmNotifier.ACTION_TIMER_FINISHED -> {
                val label = intent.getStringExtra(TimerAlarmNotifier.EXTRA_LABEL) ?: "Countdown Timer"
                val sound = intent.getBooleanExtra(TimerAlarmNotifier.EXTRA_SOUND, true)
                val vibrate = intent.getBooleanExtra(TimerAlarmNotifier.EXTRA_VIBRATE, true)
                val notify = intent.getBooleanExtra(TimerAlarmNotifier.EXTRA_NOTIFY, true)
                PrecisionTimerEngine.markCountdownFinishedFromAlarm(context)
                TimerAlarmNotifier.triggerAlarm(context, label, sound, vibrate, notify)
            }
            TimerAlarmNotifier.ACTION_DISMISS_ALARM -> {
                PrecisionTimerEngine.dismissAlarm(context)
            }
        }
    }
}

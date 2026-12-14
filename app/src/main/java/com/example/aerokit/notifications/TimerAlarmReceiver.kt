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
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.aerokit.MainActivity
import com.example.aerokit.R
import com.example.aerokit.ui.navigation.Screen

object TimerAlarmNotifier {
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

    fun scheduleBackupAlarm(
        context: Context,
        triggerAtElapsedRealtimeMs: Long,
        label: String,
        playSound: Boolean,
        vibrate: Boolean,
        showNotification: Boolean
    ) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val pi = createAlarmPendingIntent(context, label, playSound, vibrate, showNotification)
        try {
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.ELAPSED_REALTIME_WAKEUP,
                triggerAtElapsedRealtimeMs.coerceAtLeast(SystemClock.elapsedRealtime() + 250L),
                pi
            )
        } catch (_: SecurityException) {
            // Fallback to standard non-exact alarm if system denies idle wakeup
            try {
                alarmManager.set(AlarmManager.ELAPSED_REALTIME_WAKEUP, triggerAtElapsedRealtimeMs, pi)
            } catch (_: Exception) {}
        } catch (_: Exception) {}
    }

    fun cancelBackupAlarm(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val pi = createAlarmPendingIntent(context, "Countdown Timer", true, true, true)
        try {
            alarmManager.cancel(pi)
        } catch (_: Exception) {}
    }

    private fun createAlarmPendingIntent(
        context: Context,
        label: String,
        playSound: Boolean,
        vibrate: Boolean,
        showNotification: Boolean
    ): PendingIntent {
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
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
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
        } catch (_: SecurityException) {}
    }

    fun stopAlarm(context: Context) {
        try {
            activeRingtone?.stop()
        } catch (_: Exception) {}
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
        } catch (_: Exception) {}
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
        } catch (_: Exception) {}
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
                TimerAlarmNotifier.triggerAlarm(context, label, sound, vibrate, notify)
            }
            TimerAlarmNotifier.ACTION_DISMISS_ALARM -> {
                TimerAlarmNotifier.stopAlarm(context)
            }
        }
    }
}

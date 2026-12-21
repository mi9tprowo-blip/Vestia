package com.example.notifications

import android.Manifest
import android.app.AlarmManager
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
import com.example.MainActivity
import com.example.R
import com.example.domain.AtelierCareEngine
import com.example.model.Garment
import java.util.Calendar

object VestiaNotificationManager {

    const val CHANNEL_DAILY_LOOK = "vestia_daily_look"
    const val CHANNEL_ATELIER_CARE = "vestia_atelier_care"

    const val EXTRA_TITLE = "extra_vestia_title"
    const val EXTRA_BODY = "extra_vestia_body"
    const val EXTRA_CHANNEL = "extra_vestia_channel"
    const val EXTRA_NOTIFICATION_ID = "extra_vestia_notif_id"

    private const val DAILY_LOOK_REQUEST_CODE = 4101
    private const val PREFS_NAME = "vestia_notification_prefs"
    private const val KEY_DAILY_ENABLED = "daily_enabled"
    private const val KEY_DAILY_HOUR = "daily_hour"
    private const val KEY_DAILY_MINUTE = "daily_minute"
    private const val KEY_DAILY_CITY = "daily_city"

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val dailyChannel = NotificationChannel(
                CHANNEL_DAILY_LOOK,
                "Look del Giorno",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Promemoria mattutino con abbinamento curato su meteo e armocromia."
            }
            val careChannel = NotificationChannel(
                CHANNEL_ATELIER_CARE,
                "Atelier Care — Riposo Fibre",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Avvisi al completamento del riposo di 24h o 48h per fibre nobili."
            }
            manager.createNotificationChannel(dailyChannel)
            manager.createNotificationChannel(careChannel)
        }
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun isValidChannel(channelId: String?): Boolean =
        channelId == CHANNEL_DAILY_LOOK || channelId == CHANNEL_ATELIER_CARE

    fun showNotificationNow(
        context: Context,
        channelId: String,
        title: String,
        body: String,
        notificationId: Int = ((System.currentTimeMillis() and 0x7FFFFFFF).toInt())
    ): Boolean {
        val safeChannel = if (isValidChannel(channelId)) channelId else CHANNEL_DAILY_LOOK
        ensureChannels(context)
        if (!hasNotificationPermission(context)) return false

        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, safeChannel)
            .setSmallIcon(R.drawable.ic_stat_vestia)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(contentPendingIntent)
            .build()

        NotificationManagerCompat.from(context).notify(notificationId, notification)
        return true
    }

    fun scheduleDailyLookReminder(
        context: Context,
        enabled: Boolean,
        hour: Int,
        minute: Int,
        city: String
    ) {
        val safeHour = hour.coerceIn(0, 23)
        val safeMinute = minute.coerceIn(0, 59)
        val safeCity = city.trim().ifBlank { "Milano" }

        // Persist schedule so BOOT_COMPLETED / app updates can reschedule reliably
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_DAILY_ENABLED, enabled)
            .putInt(KEY_DAILY_HOUR, safeHour)
            .putInt(KEY_DAILY_MINUTE, safeMinute)
            .putString(KEY_DAILY_CITY, safeCity)
            .apply()

        ensureChannels(context)
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, VestiaNotificationReceiver::class.java).apply {
            putExtra(EXTRA_TITLE, "Vestia — Look del Giorno")
            putExtra(
                EXTRA_BODY,
                "Il Suo abbinamento sartoriale per $safeCity è pronto nell'atelier digitale."
            )
            putExtra(EXTRA_CHANNEL, CHANNEL_DAILY_LOOK)
            putExtra(EXTRA_NOTIFICATION_ID, DAILY_LOOK_REQUEST_CODE)
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            DAILY_LOOK_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        alarmManager.cancel(pendingIntent)
        if (!enabled) return

        val triggerCalendar = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, safeHour)
            set(Calendar.MINUTE, safeMinute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= System.currentTimeMillis()) {
                add(Calendar.DAY_OF_YEAR, 1)
            }
        }

        // Non-exact repeating alarm: Play Policy compliant without SCHEDULE_EXACT_ALARM
        alarmManager.setInexactRepeating(
            AlarmManager.RTC_WAKEUP,
            triggerCalendar.timeInMillis,
            AlarmManager.INTERVAL_DAY,
            pendingIntent
        )
    }

    fun restoreDailyLookReminder(context: Context) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (!prefs.contains(KEY_DAILY_ENABLED)) return
        val enabled = prefs.getBoolean(KEY_DAILY_ENABLED, false)
        val hour = prefs.getInt(KEY_DAILY_HOUR, 8)
        val minute = prefs.getInt(KEY_DAILY_MINUTE, 0)
        val city = prefs.getString(KEY_DAILY_CITY, "Milano") ?: "Milano"
        scheduleDailyLookReminder(context, enabled, hour, minute, city)
    }

    fun fiberRestRequestCode(garmentId: String): Int {
        val positiveHash = garmentId.hashCode() and 0x7FFFFFFF
        return 5000 + (positiveHash % 500_000)
    }

    fun scheduleFiberRestAlert(
        context: Context,
        garment: Garment,
        enabled: Boolean
    ): Int {
        if (!enabled) return 0
        val restHours = AtelierCareEngine.requiredRestHours(garment.fabric)
        val triggerAtMillis = AtelierCareEngine.restEndsAtMillis(garment) ?: return 0

        ensureChannels(context)
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val requestCode = fiberRestRequestCode(garment.id)
        val intent = Intent(context, VestiaNotificationReceiver::class.java).apply {
            putExtra(EXTRA_TITLE, "Atelier Care — Capo Pronto")
            putExtra(
                EXTRA_BODY,
                "${garment.name} (${garment.fabric}) ha completato il riposo di ${restHours}h ed è pronto per essere indossato."
            )
            putExtra(EXTRA_CHANNEL, CHANNEL_ATELIER_CARE)
            putExtra(EXTRA_NOTIFICATION_ID, requestCode)
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        alarmManager.setAndAllowWhileIdle(
            AlarmManager.RTC_WAKEUP,
            triggerAtMillis,
            pendingIntent
        )
        return restHours
    }

    fun cancelFiberRestAlert(context: Context, garmentId: String) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val requestCode = fiberRestRequestCode(garmentId)
        val intent = Intent(context, VestiaNotificationReceiver::class.java)
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        ) ?: return
        alarmManager.cancel(pendingIntent)
        pendingIntent.cancel()
    }
}

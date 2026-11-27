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

    fun showNotificationNow(
        context: Context,
        channelId: String,
        title: String,
        body: String,
        notificationId: Int = (System.currentTimeMillis() % 100000).toInt()
    ): Boolean {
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

        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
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
        ensureChannels(context)
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, VestiaNotificationReceiver::class.java).apply {
            putExtra(EXTRA_TITLE, "Vestia — Look del Giorno")
            putExtra(
                EXTRA_BODY,
                "Il tuo abbinamento sartoriale per $city e pronto nell'atelier digitale."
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
            set(Calendar.HOUR_OF_DAY, hour.coerceIn(0, 23))
            set(Calendar.MINUTE, minute.coerceIn(0, 59))
            set(Calendar.SECOND, 0)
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
        val requestCode = 5000 + (garment.id.hashCode() and 0x0FFF)
        val intent = Intent(context, VestiaNotificationReceiver::class.java).apply {
            putExtra(EXTRA_TITLE, "Atelier Care — Capo Pronto")
            putExtra(
                EXTRA_BODY,
                "${garment.name} (${garment.fabric}) ha completato il riposo di ${restHours}h ed e pronto per essere indossato."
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
}

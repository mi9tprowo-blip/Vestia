package com.example.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class VestiaNotificationReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action
        if (action == Intent.ACTION_BOOT_COMPLETED || action == Intent.ACTION_MY_PACKAGE_REPLACED) {
            VestiaNotificationManager.restoreDailyLookReminder(context)
            return
        }

        val rawChannel = intent?.getStringExtra(VestiaNotificationManager.EXTRA_CHANNEL)
        if (rawChannel != null && !VestiaNotificationManager.isValidChannel(rawChannel)) {
            return
        }

        val title = intent?.getStringExtra(VestiaNotificationManager.EXTRA_TITLE)
            ?.takeIf { it.isNotBlank() }
            ?: "Vestia Atelier"
        val body = intent?.getStringExtra(VestiaNotificationManager.EXTRA_BODY)
            ?.takeIf { it.isNotBlank() }
            ?: "Il Suo guardaroba digitale è aggiornato."
        val channelId = rawChannel ?: VestiaNotificationManager.CHANNEL_DAILY_LOOK
        val notificationId = intent?.getIntExtra(
            VestiaNotificationManager.EXTRA_NOTIFICATION_ID,
            4101
        ) ?: 4101

        VestiaNotificationManager.showNotificationNow(
            context = context,
            channelId = channelId,
            title = title,
            body = body,
            notificationId = notificationId
        )
    }
}

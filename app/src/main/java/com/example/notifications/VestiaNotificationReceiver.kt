package com.example.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class VestiaNotificationReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val title = intent?.getStringExtra(VestiaNotificationManager.EXTRA_TITLE)
            ?: "Vestia Atelier"
        val body = intent?.getStringExtra(VestiaNotificationManager.EXTRA_BODY)
            ?: "Il tuo guardaroba digitale e aggiornato."
        val channelId = intent?.getStringExtra(VestiaNotificationManager.EXTRA_CHANNEL)
            ?: VestiaNotificationManager.CHANNEL_DAILY_LOOK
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

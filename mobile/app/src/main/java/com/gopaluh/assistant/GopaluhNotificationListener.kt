package com.gopaluh.assistant

import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification

class GopaluhNotificationListener : NotificationListenerService() {
    override fun onNotificationPosted(sbn: StatusBarNotification) {
        val extras = sbn.notification.extras
        val title = extras.getCharSequence("android.title")?.toString().orEmpty()
        val body = extras.getCharSequence("android.text")?.toString().orEmpty()
        if (title.isBlank() && body.isBlank()) return
        val prefs = getSharedPreferences("gopaluh_notifications", MODE_PRIVATE)
        val old = prefs.getString("items", "").orEmpty().lines().filter { it.isNotBlank() }
        val entry = "${System.currentTimeMillis()}|${sbn.packageName}|${title.take(120)}|${body.take(400)}"
        prefs.edit().putString("items", (listOf(entry) + old).take(30).joinToString("\n")).apply()
    }
}

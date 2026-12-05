package com.jagadeesh.dynamicisland

import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.content.Intent

class IslandNotificationListener : NotificationListenerService() {
    override fun onListenerConnected() {
        super.onListenerConnected()
        publishLatest(activeNotifications?.toList().orEmpty())
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        publishLatest(activeNotifications?.toList().orEmpty())
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification) {
        publishLatest(activeNotifications?.toList().orEmpty())
    }

    private fun publishLatest(items: List<StatusBarNotification>) {
        val selected = items.asReversed().firstOrNull { item ->
            val extras = item.notification.extras
            !item.isOngoing || extras.getCharSequence("android.title") != null
        }
        val extras = selected?.notification?.extras
        val title = extras?.getCharSequence("android.title")?.toString().orEmpty()
        val text = extras?.getCharSequence("android.text")?.toString().orEmpty()
        getSharedPreferences("island_nxt", MODE_PRIVATE).edit()
            .putString("notification_title", title)
            .putString("notification_text", text)
            .apply()
        sendBroadcast(Intent(IslandService.ACTION_REFRESH).setPackage(packageName))
    }
}
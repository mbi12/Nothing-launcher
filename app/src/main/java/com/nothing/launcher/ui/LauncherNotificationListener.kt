package com.nothing.launcher.ui

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification

/** Optional system binding used only to authorize MediaSession access for the music widget. */
class LauncherNotificationListener : NotificationListenerService() {
    override fun onListenerConnected() { MusicSessionStore.refresh(this) }
    override fun onListenerDisconnected() { MusicSessionStore.clear() }
    override fun onDestroy() { MusicSessionStore.clear(); super.onDestroy() }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (isMedia(sbn)) MusicSessionStore.refresh(this)
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        if (isMedia(sbn)) MusicSessionStore.refresh(this)
    }

    private fun isMedia(sbn: StatusBarNotification?): Boolean {
        val notification = sbn?.notification ?: return false
        return notification.category == Notification.CATEGORY_TRANSPORT ||
            notification.extras?.containsKey("android.mediaSession") == true
    }
}

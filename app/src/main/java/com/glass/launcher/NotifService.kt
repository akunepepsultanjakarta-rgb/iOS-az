package com.glass.launcher

import android.app.Notification
import android.graphics.drawable.Drawable
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification

/** Reads notification metadata only after Android's notification-listener permission is granted. */
class NotifService : NotificationListenerService() {

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        if (sbn.packageName == packageName) return

        val n = sbn.notification
        if (n.flags and Notification.FLAG_GROUP_SUMMARY != 0) return

        val extras = n.extras
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val text = (extras.getCharSequence(Notification.EXTRA_BIG_TEXT)
            ?: extras.getCharSequence(Notification.EXTRA_TEXT))?.toString().orEmpty()
        if (title.isBlank() && text.isBlank()) return

        val pm = packageManager
        var label = sbn.packageName
        var icon: Drawable? = null
        try {
            val ai = pm.getApplicationInfo(sbn.packageName, 0)
            label = pm.getApplicationLabel(ai).toString()
            icon = pm.getApplicationIcon(ai)
        } catch (_: Exception) {
        }
        if (icon == null) {
            icon = try { n.smallIcon?.loadDrawable(this) } catch (_: Exception) { null }
        }

        val styled = icon?.let {
            if (Prefs.get(this, "icon_style", true)) IconStyler.style(this, sbn.packageName, label, it, dpi(40))
            else Pair(label, it)
        }
        val displayName = styled?.first ?: label
        val displayIcon = styled?.second
        val displayTitle = title.ifBlank { displayName }

        // Ongoing media/call/navigation notifications belong in the Island,
        // but should not repeatedly pop as ordinary banners.
        if (Prefs.get(this, "banner") && !sbn.isOngoing) {
            GlassAccessibilityService.instance?.showBanner(displayName, displayIcon, displayTitle, text, n.contentIntent)
        }
        if (Prefs.get(this, "dynamic_island")) {
            GlassAccessibilityService.instance?.showIslandNotification(
                displayName, displayTitle, text, n.contentIntent, displayIcon, sbn.key, sbn.isOngoing
            )
        }
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification) {
        GlassAccessibilityService.instance?.clearIslandNotification(sbn.key)
    }
}

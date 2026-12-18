package app.airplay.media

import android.service.notification.NotificationListenerService

/** Exists only so the user can grant access to media sessions. It never looks at a notification. */
class MediaAccessService : NotificationListenerService()

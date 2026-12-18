package app.airplay.ui

import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings

fun Context.open(intent: Intent): Boolean = try {
    startActivity(intent)
    true
} catch (_: ActivityNotFoundException) {
    false
} catch (_: SecurityException) {
    false // Some manufacturers protect their own settings pages.
}

fun Context.openAppInfo() =
    open(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null)))

/** Opens AIRPLAY's own access page where Android has one, otherwise the list of all apps. */
fun Context.openNotificationAccess(component: ComponentName): Boolean {
    val own = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && open(
        Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS)
            .putExtra(Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME, component.flattenToString()),
    )
    return own || open(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
}

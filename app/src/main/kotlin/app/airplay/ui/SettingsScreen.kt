package app.airplay.ui

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.airplay.BuildConfig
import app.airplay.MainViewModel
import app.airplay.coreui.Section
import app.airplay.coreui.SettingRow
import app.airplay.data.AppTheme

@Composable
fun ColumnScope.SettingsScreen(model: MainViewModel, hasAudio: Boolean) {
    val context = LocalContext.current
    var notifications by remember { mutableStateOf(context.canNotify()) }
    var camera by remember { mutableStateOf(context.canUseCamera()) }
    var unrestricted by remember { mutableStateOf(context.ignoresBatteryLimits()) }
    // The user changes these in system settings and comes back.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        notifications = context.canNotify()
        camera = context.canUseCamera()
        unrestricted = context.ignoresBatteryLimits()
    }

    Text("Settings", style = MaterialTheme.typography.headlineMedium)

    Section("Theme") {
        val settings by model.settings.collectAsStateWithLifecycle()
        Row(Modifier.padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AppTheme.entries.forEach { theme ->
                FilterChip(
                    selected = settings.theme == theme,
                    onClick = { model.change { it.copy(theme = theme) } },
                    label = { Text(theme.label) },
                )
            }
        }
    }

    Section("Keep it running") {
        SettingRow(
            "Battery optimisation",
            if (unrestricted) "Off for AIRPLAY. Detection can keep running."
            else "Android may stop detection. Find AIRPLAY in the list and choose Don't optimise.",
        ) {
            TextButton(onClick = {
                context.open(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) || context.openAppInfo()
            }) { Text("Open") }
        }
        if (isXiaomi) {
            SettingRow("Autostart", "Xiaomi phones stop background apps unless Autostart is on.") {
                TextButton(onClick = { context.open(MIUI_AUTOSTART) || context.openAppInfo() }) { Text("Open") }
            }
            SettingRow("Battery saver", "In the app info, set Battery saver to No restrictions.") {
                TextButton(onClick = { context.openAppInfo() }) { Text("Open") }
            }
        }
    }

    Section("Permissions") {
        SettingRow(
            "Notifications",
            if (notifications) "Allowed. Shows that detection is on, with a button to turn it off."
            else "Not allowed. Detection still works, but you will not see that it is on.",
        ) {
            TextButton(onClick = {
                context.open(
                    Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                        .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName),
                ) || context.openAppInfo()
            }) { Text("Open") }
        }
    }

    Section("Camera") {
        SettingRow(
            "Camera for hand gestures",
            if (camera) "Allowed. Used only while hand gestures are on and the screen is on."
            else "Not allowed. Only hand gestures need it.",
        ) { TextButton(onClick = { context.openAppInfo() }) { Text("Open") } }
    }

    Section("Music files") {
        SettingRow(
            "Read audio files",
            if (hasAudio) "Allowed. The Library tab shows the music stored on this phone."
            else "Not allowed. Only the Library tab needs it.",
        ) { TextButton(onClick = { context.openAppInfo() }) { Text("Open") } }
    }

    Section("Media control") {
        val sessions by model.sessions.collectAsStateWithLifecycle()
        SettingRow(
            "Notification access",
            if (sessions.hasAccess) "Allowed. AIRPLAY can see and control the music app you choose."
            else "Not allowed. Gestures still work, but Android picks which app receives them.",
        ) {
            TextButton(onClick = { context.openNotificationAccess(model.accessComponent) }) { Text("Open") }
        }
    }

    Section("This phone") {
        model.hardware.all.forEach { SettingRow(it.label, it.detail) }
    }

    Section("Privacy") {
        SettingRow(
            "Nothing leaves your phone",
            "AIRPLAY has no internet permission. It reads the proximity or light sensor, and the accelerometer for a moment during a gesture. With notification access it also reads the song and app that are playing, and stores neither. Camera pictures are checked for a hand in memory and dropped at once. They are never saved.",
        )
    }

    Section("If gestures do not work") {
        SettingRow("Find the sensor", "It sits next to the earpiece, at the top of the screen. Cases and screen protectors can block it.")
        SettingRow("Nothing happens", "Start a song in your music app once, so Android knows where to send commands.")
        SettingRow("The circle never says Covered", "Open Gestures and run Calibrate in a lit room. It picks the sensor that works on this phone.")
        SettingRow("Covers are missed", "Try the Relaxed pace.")
    }

    Text(
        "Version ${BuildConfig.VERSION_NAME}",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

private val isXiaomi = listOf(Build.MANUFACTURER, Build.BRAND).any { it.lowercase() in setOf("xiaomi", "redmi", "poco") }

private val MIUI_AUTOSTART = Intent().setComponent(
    ComponentName("com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity"),
)

private fun Context.canNotify() = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
    ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

internal fun Context.canUseCamera() =
    ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED

private fun Context.ignoresBatteryLimits() =
    getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(packageName)

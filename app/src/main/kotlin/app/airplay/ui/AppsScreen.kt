package app.airplay.ui

import android.os.Build
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.airplay.MainViewModel
import app.airplay.coreui.Section
import app.airplay.coreui.SettingRow
import app.airplay.media.MediaCommand
import app.airplay.media.MediaSessionInfo

@Composable
fun ColumnScope.AppsScreen(model: MainViewModel) {
    val state by model.sessions.collectAsStateWithLifecycle()
    Text("Apps", style = MaterialTheme.typography.headlineMedium)
    val sessions = state.sessions
    if (sessions == null) AccessSetup(model) else AppPicker(model, sessions)
}

@Composable
private fun AccessSetup(model: MainViewModel) {
    val context = LocalContext.current
    Section("See and choose your music app") {
        SettingRow(
            "Why AIRPLAY asks for notification access",
            "Android shares what is playing only with apps that have it. It lets you see the song here and choose which app your gestures control.",
        )
        SettingRow(
            "What AIRPLAY does with it",
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                "It reads the song and app that are playing. It asks Android not to send it any notifications, and it has no internet permission."
            } else {
                "It reads the song and app that are playing. It ignores your notifications, and it has no internet permission."
            },
        )
        Button(
            onClick = { context.openNotificationAccess(model.accessComponent) },
            Modifier.padding(vertical = 10.dp),
        ) { Text("Open notification access") }
    }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        Section("If Android says Restricted setting") {
            SettingRow(
                "Android blocks this at first for apps installed from a file",
                "Try the switch once so Android shows the message. Then open the app info, tap the three dots at the top right, choose Allow restricted settings, and try the switch again.",
            )
            TextButton(onClick = { context.openAppInfo() }) { Text("Open app info") }
        }
    }
    Text(
        "Without access, gestures still work. Android sends them to the app that played last.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun AppPicker(model: MainViewModel, sessions: List<MediaSessionInfo>) {
    val settings by model.settings.collectAsStateWithLifecycle()
    val target by model.target.collectAsStateWithLifecycle()
    val pinned = settings.targetPackage
    fun choose(packageName: String?) = model.change { it.copy(targetPackage = packageName) }

    Section("Gestures control") {
        Choice(
            "Whatever is playing",
            if (pinned == null) target?.let { "Now: ${it.appName}" } ?: "Nothing is active" else null,
            pinned == null,
        ) { choose(null) }
        // An app can have several sessions, for example several browser tabs.
        sessions.distinctBy { it.packageName }.forEach { session ->
            Choice("Only ${session.appName}", session.status(), pinned == session.packageName) {
                choose(session.packageName)
            }
        }
        if (pinned != null && sessions.none { it.packageName == pinned }) {
            Choice("Only ${model.appName(pinned)}", "Not active. Open it and play a song.", true) { }
        }
    }
    if (sessions.isEmpty()) {
        Text(
            "Music apps appear here once they have started playing.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    target?.let { session ->
        Section("What ${session.appName} allows right now") {
            listOf(MediaCommand.PLAY_PAUSE, MediaCommand.NEXT, MediaCommand.PREVIOUS).forEach {
                SettingRow(
                    it.label,
                    when (session.supported?.contains(it)) {
                        true -> "Allowed"
                        false -> "Not allowed"
                        null -> "The app does not say. AIRPLAY will try."
                    },
                )
            }
        }
    }
}

@Composable
private fun Choice(title: String, detail: String?, selected: Boolean, onSelect: () -> Unit) =
    SettingRow(title, detail, Modifier.selectable(selected, role = Role.RadioButton, onClick = onSelect)) {
        RadioButton(selected, onClick = null)
    }

private fun MediaSessionInfo.status() =
    listOfNotNull(if (playing) "Playing" else "Paused", title).joinToString(": ")

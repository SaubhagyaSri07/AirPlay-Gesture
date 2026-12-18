package app.airplay.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.airplay.MainViewModel
import app.airplay.coreui.Section
import app.airplay.coreui.SensorRings
import app.airplay.coreui.SettingRow
import app.airplay.camera.HandGesture
import app.airplay.gesture.ProximityGesture

@Composable
fun ColumnScope.HomeScreen(
    model: MainViewModel,
    onToggle: (Boolean) -> Unit,
    openApps: () -> Unit,
    openPlayer: () -> Unit,
) {
    val status by model.status.collectAsStateWithLifecycle()
    val settings by model.settings.collectAsStateWithLifecycle()
    val available = model.hardware.canDetectCovers || model.hardware.frontCamera.present

    Column {
        Text("AIRPLAY", style = MaterialTheme.typography.headlineMedium)
        Text(
            "Your Music. Your Movement. Zero Touch.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }

    SensorRings(
        active = status.running,
        near = status.near || status.hand != null,
        modifier = Modifier.size(208.dp).align(Alignment.CenterHorizontally),
    ) {
        Text(
            when {
                !available -> "No sensor"
                !status.running -> "Off"
                status.tooDark -> "Too dark"
                status.near -> "Covered"
                status.hand != null -> "Hand seen"
                else -> "Ready"
            },
            style = MaterialTheme.typography.headlineMedium,
        )
    }

    Column(
        Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(
            status.error ?: status.cameraProblem ?: when {
                !available -> "This phone has no sensor that can notice your hand."
                status.tooDark -> "The light sensor needs some light to notice your hand."
                status.running -> status.log.firstOrNull()?.description
                    ?: "Lay the phone face up and pass your hand over the top edge."
                else -> "Turn on detection, then control any music app with your hand."
            },
            Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (status.running) {
            OutlinedButton(onClick = { onToggle(false) }) { Text("Turn off detection") }
        } else {
            Button(onClick = { onToggle(true) }, enabled = available) { Text("Turn on detection") }
        }
    }

    NowPlaying(model, openApps, openPlayer)

    Section("Your gestures") {
        if (settings.coverEnabled) ProximityGesture.entries.forEach { SettingRow(it.label, settings.commandFor(it).label) }
        if (settings.cameraEnabled) HandGesture.entries.forEach { SettingRow(it.label, settings.commandFor(it).label) }
    }
}

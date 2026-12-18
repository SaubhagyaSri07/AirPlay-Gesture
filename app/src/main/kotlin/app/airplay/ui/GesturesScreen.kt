package app.airplay.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.airplay.CalibrationState
import app.airplay.MainViewModel
import app.airplay.coreui.Section
import app.airplay.coreui.SettingRow
import app.airplay.coreui.SwitchRow
import app.airplay.data.GesturePace
import app.airplay.gesture.CalibrationResult
import app.airplay.gesture.ProximityGesture
import app.airplay.media.MediaCommand
import java.util.Locale
import kotlin.math.roundToLong

@Composable
fun ColumnScope.GesturesScreen(model: MainViewModel) {
    val settings by model.settings.collectAsStateWithLifecycle()
    val status by model.status.collectAsStateWithLifecycle()
    val calibration by model.calibration.collectAsStateWithLifecycle()
    DisposableEffect(Unit) { onDispose(model::cancelCalibration) }

    Text("Gestures", style = MaterialTheme.typography.headlineMedium)

    Section("What each gesture does") {
        ProximityGesture.entries.forEach { gesture ->
            ActionRow(gesture.label, settings.commandFor(gesture)) { command ->
                model.change { it.copy(actions = it.actions + (gesture to command)) }
            }
        }
    }

    Section("Timing") {
        SettingRow(
            "Pace",
            "How long to wait for another cover. One cover acts after ${seconds(settings.pace.windowMs)}.",
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GesturePace.entries.forEach { pace ->
                FilterChip(
                    selected = settings.pace == pace,
                    onClick = { model.change { it.copy(pace = pace) } },
                    label = { Text(pace.label) },
                )
            }
        }
        var cooldown by remember(settings.cooldownMs) { mutableFloatStateOf(settings.cooldownMs.toFloat()) }
        SettingRow("Pause between gestures", "Ignores covers for ${seconds(cooldown.roundToLong())} after a gesture.")
        Slider(
            value = cooldown,
            onValueChange = { cooldown = it },
            onValueChangeFinished = {
                val chosen = cooldown.roundToLong()
                model.change { it.copy(cooldownMs = chosen) }
            },
            valueRange = 300f..2_100f,
            steps = 8,
            modifier = Modifier.semantics { contentDescription = "Pause between gestures" },
        )
    }

    Section("Accidental triggers") {
        SwitchRow(
            "Only when lying face up",
            "Ignores gestures in a pocket or while the phone is moving.",
            settings.requireFaceUp,
            enabled = model.hardware.accelerometer.present,
        ) { on -> model.change { it.copy(requireFaceUp = on) } }
        SwitchRow("Vibrate on gesture", null, settings.vibrate) { on -> model.change { it.copy(vibrate = on) } }
    }

    Section("Calibration") {
        val running = calibration == CalibrationState.KeepClear || calibration == CalibrationState.Cover
        SettingRow(
            when (calibration) {
                CalibrationState.KeepClear -> "Keep your hand away"
                CalibrationState.Cover -> "Now cover the top edge and hold"
                else -> "Proximity sensor"
            },
            calibrationDetail(calibration, settings.thresholdCm),
        ) {
            TextButton(
                onClick = { if (running) model.cancelCalibration() else model.calibrate() },
                enabled = model.hardware.proximity.present,
            ) { Text(if (running) "Cancel" else "Calibrate") }
        }
        if (running) LinearProgressIndicator(Modifier.fillMaxWidth())
        if (!running && settings.thresholdCm != null) {
            TextButton(onClick = { model.change { it.copy(thresholdCm = null) }; model.cancelCalibration() }) {
                Text("Use the sensor's default")
            }
        }
    }

    Section("Live detection") {
        SettingRow(
            if (status.running) "Sensor reads ${status.distanceCm?.let(::cm) ?: "nothing yet"}" else "Detection is off",
            if (status.running && status.log.isEmpty()) "Recent gestures appear here." else null,
        )
        status.log.take(6).forEach { SettingRow(it.gesture.label, it.description) }
    }
}

@Composable
private fun ActionRow(title: String, selected: MediaCommand, onSelect: (MediaCommand) -> Unit) {
    var open by remember { mutableStateOf(false) }
    SettingRow(title) {
        Box {
            TextButton(onClick = { open = true }) { Text(selected.label) }
            DropdownMenu(open, onDismissRequest = { open = false }) {
                MediaCommand.entries.forEach {
                    DropdownMenuItem(text = { Text(it.label) }, onClick = { open = false; onSelect(it) })
                }
            }
        }
    }
}

private fun calibrationDetail(state: CalibrationState, thresholdCm: Float?): String? = when (state) {
    CalibrationState.KeepClear, CalibrationState.Cover -> null
    CalibrationState.Idle ->
        if (thresholdCm == null) "Using the sensor's default." else "A hand counts as near below ${cm(thresholdCm)}."
    is CalibrationState.Finished -> when (val result = state.result) {
        is CalibrationResult.Success ->
            "Done. Clear reads ${cm(result.farCm)}, covered reads ${cm(result.nearCm)}."
        CalibrationResult.NoDifference -> "The sensor did not notice your hand. Cover the area next to the earpiece and try again."
        CalibrationResult.NoReadings -> "The sensor sent no readings. Restart the phone and try again."
    }
}

private fun seconds(ms: Long) = String.format(Locale.getDefault(), "%.1f s", ms / 1000f)
private fun cm(value: Float) = String.format(Locale.getDefault(), "%.1f cm", value)

package app.airplay.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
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
import androidx.compose.ui.semantics.Role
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
import app.airplay.gesture.CoverSensor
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

    CameraSection(model, settings, status)

    Section("Cover gestures") {
        SwitchRow(
            "Cover the top of the phone",
            "Uses little battery and also works with the screen off.",
            settings.coverEnabled,
            enabled = model.hardware.canDetectCovers,
        ) { on -> model.change { it.copy(coverEnabled = on) } }
        ProximityGesture.entries.forEach { gesture ->
            ActionRow(gesture.label, settings.commandFor(gesture)) { command ->
                model.change { it.copy(actions = it.actions + (gesture to command)) }
            }
        }
    }

    Section("Cover timing") {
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

    Section("Sensor") {
        CoverSensor.entries.filter(model.hardware::has).forEach { sensor ->
            SettingRow(
                sensor.label,
                sensor.explanation,
                Modifier.selectable(settings.sensor == sensor, role = Role.RadioButton) {
                    model.change { it.copy(sensor = sensor) }
                },
            ) { RadioButton(settings.sensor == sensor, onClick = null) }
        }
        val running = calibration == CalibrationState.KeepClear || calibration == CalibrationState.Cover
        SettingRow(
            when (calibration) {
                CalibrationState.KeepClear -> "Keep your hand away"
                CalibrationState.Cover -> "Now cover the top edge and hold"
                else -> "Find the best sensor"
            },
            calibrationDetail(calibration),
        ) {
            TextButton(
                onClick = { if (running) model.cancelCalibration() else model.calibrate() },
                enabled = model.hardware.canDetectCovers,
            ) { Text(if (running) "Cancel" else "Calibrate") }
        }
        if (running) LinearProgressIndicator(Modifier.fillMaxWidth())
        if (!running && settings.sensor == CoverSensor.PROXIMITY && settings.thresholdCm != null) {
            TextButton(onClick = { model.change { it.copy(thresholdCm = null) }; model.cancelCalibration() }) {
                Text("Use the sensor's default")
            }
        }
    }

    Section("Live detection") {
        SettingRow(
            if (status.running) "Sensor reads ${status.reading?.let { reading(settings.sensor, it) } ?: "nothing yet"}" else "Detection is off",
            if (status.running && status.log.isEmpty()) "Recent gestures appear here." else null,
        )
        status.log.take(6).forEach { SettingRow(it.gesture.label, it.description) }
    }
}

@Composable
internal fun ActionRow(title: String, selected: MediaCommand, onSelect: (MediaCommand) -> Unit) {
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

private fun calibrationDetail(state: CalibrationState): String? = when (state) {
    CalibrationState.KeepClear, CalibrationState.Cover -> null
    CalibrationState.Idle -> "Tests both sensors with your hand and picks the one that works on this phone."
    is CalibrationState.Finished -> when (val result = state.result) {
        is CalibrationResult.Proximity ->
            "Using the proximity sensor. Clear reads ${cm(result.clear)}, covered reads ${cm(result.covered)}."
        is CalibrationResult.Light ->
            "Using the light sensor, because the proximity sensor did not notice your hand. Light fell from ${lux(result.clear)} to ${lux(result.covered)}."
        CalibrationResult.TooDark ->
            "The proximity sensor did not notice your hand, and it is too dark for the light sensor. Turn on a light and try again."
        CalibrationResult.NotNoticed ->
            "Neither sensor noticed your hand. Lay your palm over the top edge, next to the earpiece, and try again."
    }
}

private val CoverSensor.label get() = when (this) {
    CoverSensor.PROXIMITY -> "Proximity sensor"
    CoverSensor.LIGHT -> "Light sensor"
}

private val CoverSensor.explanation get() = when (this) {
    CoverSensor.PROXIMITY -> "Works in the dark. On some phones it only notices a head during a call."
    CoverSensor.LIGHT -> "Notices the shadow of your hand. Needs a lit room, and a passing shadow can trigger it."
}

private fun reading(sensor: CoverSensor, value: Float) =
    if (sensor == CoverSensor.PROXIMITY) cm(value) else lux(value)

private fun seconds(ms: Long) = String.format(Locale.getDefault(), "%.1f s", ms / 1000f)
private fun cm(value: Float) = String.format(Locale.getDefault(), "%.1f cm", value)
private fun lux(value: Float) = String.format(Locale.getDefault(), "%.0f lux", value)

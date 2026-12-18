package app.airplay.ui

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import app.airplay.GestureStatus
import app.airplay.MainViewModel
import app.airplay.camera.HandGesture
import app.airplay.camera.HandPose
import app.airplay.camera.HandSighting
import app.airplay.coreui.Section
import app.airplay.coreui.SettingRow
import app.airplay.coreui.SwitchRow
import app.airplay.data.CameraCare
import app.airplay.data.GestureSettings

@Composable
internal fun CameraSection(model: MainViewModel, settings: GestureSettings, status: GestureStatus) {
    val context = LocalContext.current
    var refused by rememberSaveable { mutableStateOf(false) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { allowed ->
        refused = !allowed
        if (allowed) model.change { it.copy(cameraEnabled = true) }
    }
    Section("Hand gestures") {
        SwitchRow(
            "Use the front camera",
            "Sees swipes, an open palm and a fist. Works while the screen is on, in any app, and uses much more battery. Pictures are never saved.",
            settings.cameraEnabled,
            enabled = model.hardware.frontCamera.present,
        ) { on ->
            if (on && !context.canUseCamera()) ask.launch(Manifest.permission.CAMERA)
            else model.change { it.copy(cameraEnabled = on) }
        }
        if (refused && !settings.cameraEnabled) {
            SettingRow("The camera is not allowed", "If Android no longer asks, allow it under Permissions in the app info.") {
                TextButton(onClick = { context.openAppInfo() }) { Text("Open") }
            }
        }
        if (!settings.cameraEnabled) return@Section

        HandView(
            status.hand,
            when {
                status.cameraProblem != null -> status.cameraProblem
                !status.running -> "Turn on detection on the Home tab to try it."
                !status.cameraOn -> "Starting the camera"
                status.hand == null -> "Hold your hand 20 to 40 cm above the phone"
                else -> null
            },
        )
        SettingRow("Recognition", "Careful avoids mistakes but needs clearer gestures and a longer hold.")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CameraCare.entries.forEach { care ->
                FilterChip(
                    selected = settings.cameraCare == care,
                    onClick = { model.change { it.copy(cameraCare = care) } },
                    label = { Text(care.label) },
                )
            }
        }
        HandGesture.entries.forEach { gesture ->
            ActionRow(gesture.label, settings.commandFor(gesture)) { command ->
                model.change { it.copy(handActions = it.handActions + (gesture to command)) }
            }
        }
        SettingRow("Tip", "Lay the phone flat. Pause briefly above it before you swipe or move up or down. Take your hand away between gestures.")
    }
}

/** Shows where the camera sees the hand, without showing the picture itself. */
@Composable
private fun HandView(hand: HandSighting?, message: String?) {
    val colors = MaterialTheme.colorScheme
    Column(
        Modifier.fillMaxWidth().padding(vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(Modifier.width(150.dp).aspectRatio(3f / 4f).clip(RoundedCornerShape(18.dp)).background(colors.background)) {
            if (hand != null) {
                Canvas(Modifier.matchParentSize()) {
                    val center = Offset(hand.x * size.width, hand.y * size.height)
                    val radius = 16.dp.toPx()
                    when (hand.pose) {
                        HandPose.PALM -> drawCircle(colors.primary, radius, center)
                        HandPose.FIST -> drawCircle(colors.primary, radius * 0.6f, center)
                        HandPose.OTHER -> drawCircle(colors.onSurfaceVariant, radius, center, style = Stroke(2.dp.toPx()))
                    }
                }
            }
        }
        Text(
            message ?: when (hand?.pose) {
                HandPose.PALM -> "Open palm"
                HandPose.FIST -> "Fist"
                else -> "Hand seen"
            },
            style = MaterialTheme.typography.bodyMedium,
            color = colors.onSurfaceVariant,
        )
    }
}

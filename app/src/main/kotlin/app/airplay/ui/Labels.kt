package app.airplay.ui

import app.airplay.GestureLogEntry
import app.airplay.MusicGesture
import app.airplay.camera.HandGesture
import app.airplay.data.AppTheme
import app.airplay.data.CameraCare
import app.airplay.data.GesturePace
import app.airplay.gesture.Posture
import app.airplay.gesture.ProximityGesture
import app.airplay.media.CommandOutcome
import app.airplay.media.CommandResult
import app.airplay.media.MediaCommand

val MusicGesture.label get() = when (this) {
    is MusicGesture.Cover -> gesture.label
    is MusicGesture.Hand -> gesture.label
}

val HandGesture.label get() = when (this) {
    HandGesture.OPEN_PALM -> "Open palm, held still"
    HandGesture.FIST -> "Closed fist, held still"
    HandGesture.SWIPE_RIGHT -> "Swipe right"
    HandGesture.SWIPE_LEFT -> "Swipe left"
    HandGesture.MOVE_UP -> "Move hand up"
    HandGesture.MOVE_DOWN -> "Move hand down"
}

val AppTheme.label get() = when (this) {
    AppTheme.DARK -> "Dark"
    AppTheme.LIGHT -> "Light"
    AppTheme.SAME_AS_PHONE -> "Same as phone"
}

val CameraCare.label get() = when (this) {
    CameraCare.EASY -> "Easy"
    CameraCare.BALANCED -> "Balanced"
    CameraCare.CAREFUL -> "Careful"
}

val ProximityGesture.label get() = when (this) {
    ProximityGesture.SINGLE -> "One cover"
    ProximityGesture.DOUBLE -> "Two quick covers"
    ProximityGesture.TRIPLE -> "Three quick covers"
}

val MediaCommand.label get() = when (this) {
    MediaCommand.PLAY_PAUSE -> "Play or pause"
    MediaCommand.NEXT -> "Next track"
    MediaCommand.PREVIOUS -> "Previous track"
    MediaCommand.VOLUME_UP -> "Volume up"
    MediaCommand.VOLUME_DOWN -> "Volume down"
    MediaCommand.MUTE -> "Mute or unmute"
    MediaCommand.NONE -> "Do nothing"
}

val GesturePace.label get() = when (this) {
    GesturePace.RELAXED -> "Relaxed"
    GesturePace.BALANCED -> "Balanced"
    GesturePace.QUICK -> "Quick"
}

val GestureLogEntry.description get() = when {
    rejectedFor == Posture.MOVING -> "Ignored: the phone was moving"
    rejectedFor != null -> "Ignored: the phone was not lying face up"
    else -> result?.describe(command) ?: command.label
}

fun CommandResult.describe(command: MediaCommand) = when (outcome) {
    CommandOutcome.FAILED -> "${command.label}: Android refused"
    CommandOutcome.UNSUPPORTED -> "${command.label} is not available in $appName right now."
    CommandOutcome.NO_RESPONSE -> "${command.label}: $appName did not respond"
    CommandOutcome.APP_NOT_ACTIVE -> "$appName is not active. Open it and play a song."
    else -> if (appName == null) command.label else "${command.label} in $appName"
}

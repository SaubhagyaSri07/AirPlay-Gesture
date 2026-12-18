package app.airplay.data

import app.airplay.camera.HandCameraConfig
import app.airplay.camera.HandGesture
import app.airplay.camera.HandMotionConfig
import app.airplay.gesture.CoverSensor
import app.airplay.gesture.CoverTiming
import app.airplay.gesture.DetectorConfig
import app.airplay.gesture.NearThreshold
import app.airplay.gesture.ProximityGesture
import app.airplay.media.MediaCommand

/** How long to wait for another cover. Longer is easier to perform, shorter reacts faster. */
enum class GesturePace(val windowMs: Long) { RELAXED(1_100), BALANCED(800), QUICK(600) }

enum class AppTheme { DARK, LIGHT, SAME_AS_PHONE }

/** How sure the camera must be, and how long a palm or fist must be held. */
enum class CameraCare(val minConfidence: Float, val holdMs: Long) {
    EASY(0.5f, 500), BALANCED(0.6f, 700), CAREFUL(0.7f, 1_000)
}

data class GestureSettings(
    /** Master switch: whether the user wants gesture detection running. */
    val enabled: Boolean = false,
    /** Cover gestures, with the proximity or light sensor. */
    val coverEnabled: Boolean = true,
    /** Hand gestures, with the front camera. */
    val cameraEnabled: Boolean = false,
    val cameraCare: CameraCare = CameraCare.BALANCED,
    val sensor: CoverSensor = CoverSensor.PROXIMITY,
    val pace: GesturePace = GesturePace.BALANCED,
    val cooldownMs: Long = 700,
    val requireFaceUp: Boolean = true,
    val vibrate: Boolean = true,
    val theme: AppTheme = AppTheme.DARK,
    /** Set by calibration of the proximity sensor. */
    val thresholdCm: Float? = null,
    /** Package of the app to control, or null to follow whatever is playing. */
    val targetPackage: String? = null,
    val actions: Map<ProximityGesture, MediaCommand> = DEFAULT_ACTIONS,
    val handActions: Map<HandGesture, MediaCommand> = DEFAULT_HAND_ACTIONS,
) {
    fun commandFor(gesture: ProximityGesture) = actions[gesture] ?: MediaCommand.NONE

    fun commandFor(gesture: HandGesture) = handActions[gesture] ?: MediaCommand.NONE

    fun cameraConfig() = HandCameraConfig(
        motion = HandMotionConfig(holdMs = cameraCare.holdMs),
        minConfidence = cameraCare.minConfidence,
    )

    fun detectorConfig() = DetectorConfig(
        sensor = sensor,
        timing = CoverTiming(windowMs = pace.windowMs, cooldownMs = cooldownMs),
        threshold = thresholdCm?.let(::NearThreshold),
        requireFaceUp = requireFaceUp,
    )

    companion object {
        val DEFAULT_HAND_ACTIONS = mapOf(
            HandGesture.OPEN_PALM to MediaCommand.PLAY_PAUSE,
            HandGesture.SWIPE_RIGHT to MediaCommand.NEXT,
            HandGesture.SWIPE_LEFT to MediaCommand.PREVIOUS,
            HandGesture.MOVE_UP to MediaCommand.VOLUME_UP,
            HandGesture.MOVE_DOWN to MediaCommand.VOLUME_DOWN,
            HandGesture.FIST to MediaCommand.MUTE,
        )
        val DEFAULT_ACTIONS = mapOf(
            ProximityGesture.SINGLE to MediaCommand.PLAY_PAUSE,
            ProximityGesture.DOUBLE to MediaCommand.NEXT,
            ProximityGesture.TRIPLE to MediaCommand.PREVIOUS,
        )
    }
}

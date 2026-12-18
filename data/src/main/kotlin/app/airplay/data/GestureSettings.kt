package app.airplay.data

import app.airplay.gesture.CoverSensor
import app.airplay.gesture.CoverTiming
import app.airplay.gesture.DetectorConfig
import app.airplay.gesture.NearThreshold
import app.airplay.gesture.ProximityGesture
import app.airplay.media.MediaCommand

/** How long to wait for another cover. Longer is easier to perform, shorter reacts faster. */
enum class GesturePace(val windowMs: Long) { RELAXED(1_100), BALANCED(800), QUICK(600) }

data class GestureSettings(
    /** Master switch: whether the user wants gesture detection running. */
    val enabled: Boolean = false,
    val sensor: CoverSensor = CoverSensor.PROXIMITY,
    val pace: GesturePace = GesturePace.BALANCED,
    val cooldownMs: Long = 700,
    val requireFaceUp: Boolean = true,
    val vibrate: Boolean = true,
    /** Set by calibration of the proximity sensor. */
    val thresholdCm: Float? = null,
    /** Package of the app to control, or null to follow whatever is playing. */
    val targetPackage: String? = null,
    val actions: Map<ProximityGesture, MediaCommand> = DEFAULT_ACTIONS,
) {
    fun commandFor(gesture: ProximityGesture) = actions[gesture] ?: MediaCommand.NONE

    fun detectorConfig() = DetectorConfig(
        sensor = sensor,
        timing = CoverTiming(windowMs = pace.windowMs, cooldownMs = cooldownMs),
        threshold = thresholdCm?.let(::NearThreshold),
        requireFaceUp = requireFaceUp,
    )

    companion object {
        val DEFAULT_ACTIONS = mapOf(
            ProximityGesture.SINGLE to MediaCommand.PLAY_PAUSE,
            ProximityGesture.DOUBLE to MediaCommand.NEXT,
            ProximityGesture.TRIPLE to MediaCommand.PREVIOUS,
        )
    }
}

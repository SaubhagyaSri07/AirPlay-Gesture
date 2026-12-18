package app.airplay.gesture

/** Near means a reading below [thresholdCm]. */
data class NearThreshold(val thresholdCm: Float) {
    fun isNear(distanceCm: Float) = distanceCm < thresholdCm

    companion object {
        /** Many sensors only report 0 and their maximum range; others report real distances. */
        fun default(maxRangeCm: Float) = NearThreshold(minOf(maxRangeCm, 5f))
    }
}

/** Readings collected while the sensor was clear and while a hand covered it. */
data class CalibrationSamples(val clear: List<Float>, val covered: List<Float>)

sealed interface CalibrationResult {
    /** The proximity sensor sees the hand. Distances in cm. */
    data class Proximity(val threshold: NearThreshold, val clear: Float, val covered: Float) : CalibrationResult

    /** Only the light sensor does. Values in lux. */
    data class Light(val clear: Float, val covered: Float) : CalibrationResult

    /** The proximity sensor missed the hand, and there was too little light to try the other one. */
    data object TooDark : CalibrationResult
    data object NotNoticed : CalibrationResult
}

object Calibrator {
    /** Prefers the proximity sensor, which also works in the dark. */
    fun calibrate(proximity: CalibrationSamples, light: CalibrationSamples): CalibrationResult {
        proximity.medians()?.let { (clear, covered) ->
            if (clear - covered >= MIN_GAP_CM) {
                return CalibrationResult.Proximity(NearThreshold((clear + covered) / 2), clear, covered)
            }
        }
        val (clear, covered) = light.medians() ?: return CalibrationResult.NotNoticed
        return when {
            clear < LightCoverClassifier.MIN_CLEAR_LUX -> CalibrationResult.TooDark
            covered < clear * LightCoverClassifier.COVER_RATIO -> CalibrationResult.Light(clear, covered)
            else -> CalibrationResult.NotNoticed
        }
    }

    private fun CalibrationSamples.medians() =
        if (clear.isEmpty() || covered.isEmpty()) null else median(clear) to median(covered)

    private fun median(values: List<Float>) = values.sorted()[values.size / 2]

    private const val MIN_GAP_CM = 0.5f
}

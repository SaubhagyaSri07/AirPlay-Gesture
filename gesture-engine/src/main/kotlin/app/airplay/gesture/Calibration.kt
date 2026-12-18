package app.airplay.gesture

/** Near means a reading below [thresholdCm]. */
data class NearThreshold(val thresholdCm: Float) {
    fun isNear(distanceCm: Float) = distanceCm < thresholdCm

    companion object {
        /** Many sensors only report 0 and their maximum range; others report real distances. */
        fun default(maxRangeCm: Float) = NearThreshold(minOf(maxRangeCm, 5f))
    }
}

sealed interface CalibrationResult {
    data class Success(val threshold: NearThreshold, val farCm: Float, val nearCm: Float) : CalibrationResult
    data object NoReadings : CalibrationResult
    data object NoDifference : CalibrationResult
}

object Calibrator {
    fun calibrate(far: List<Float>, near: List<Float>): CalibrationResult {
        if (far.isEmpty() || near.isEmpty()) return CalibrationResult.NoReadings
        val farCm = median(far)
        val nearCm = median(near)
        if (farCm - nearCm < MIN_GAP_CM) return CalibrationResult.NoDifference
        return CalibrationResult.Success(NearThreshold((farCm + nearCm) / 2), farCm, nearCm)
    }

    private fun median(values: List<Float>) = values.sorted()[values.size / 2]

    private const val MIN_GAP_CM = 0.5f
}

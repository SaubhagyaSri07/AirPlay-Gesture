package app.airplay.gesture

import kotlin.math.abs
import kotlin.math.sqrt

enum class Posture { FACE_UP_STILL, MOVING, NOT_FACE_UP, UNKNOWN }

/**
 * Judges whether the phone lay face up and still while a gesture was made.
 * Fed only during a gesture, so the accelerometer is off the rest of the time.
 */
class PostureGuard {
    private val z = ArrayList<Float>()
    private val magnitude = ArrayList<Float>()

    fun reset() {
        z.clear()
        magnitude.clear()
    }

    fun onAcceleration(x: Float, y: Float, zAxis: Float) {
        z += zAxis
        magnitude += sqrt(x * x + y * y + zAxis * zAxis)
    }

    fun posture(): Posture {
        if (z.size < MIN_SAMPLES) return Posture.UNKNOWN
        if (z.average() < FACE_UP_Z) return Posture.NOT_FACE_UP
        val mean = magnitude.average()
        val deviation = magnitude.sumOf { abs(it - mean) } / magnitude.size
        return if (deviation > MAX_DEVIATION) Posture.MOVING else Posture.FACE_UP_STILL
    }

    private companion object {
        const val MIN_SAMPLES = 3
        const val FACE_UP_Z = 7.5 // of 9.81 m/s2, roughly 40 degrees of tilt
        const val MAX_DEVIATION = 0.9
    }
}

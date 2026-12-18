package app.airplay.gesture

import kotlin.math.exp

/**
 * Finds covers in the readings of a light sensor, for phones whose proximity sensor cannot see
 * a hand. A cover is a sudden drop compared with the light just before it, so the room's
 * brightness does not matter as long as there is some.
 *
 * Deterministic and not thread safe. The sensor reports only changes, so each reading also says
 * that the previous one lasted until now.
 */
class LightCoverClassifier {
    private var clearLux = Float.NaN
    private var lastLux = 0f
    private var lastMs = 0L
    private var near = false
    private var nearSinceMs = 0L

    /** There is too little light for a hand to make a difference. */
    val tooDark get() = !near && clearLux < MIN_CLEAR_LUX

    /** Returns the near/far states to report, in order. Usually one. */
    fun onReading(lux: Float, nowMs: Long): List<Boolean> {
        if (clearLux.isNaN()) {
            clearLux = lux
            remember(lux, nowMs)
            return listOf(false)
        }
        val states = mutableListOf<Boolean>()
        if (near && nowMs - nearSinceMs > ROOM_CHANGED_MS) {
            // Too long for a hand: the light went down, or the phone is in a pocket.
            near = false
            clearLux = lastLux
            states += false
        } else if (!near) {
            // Follow slow changes such as dusk or a cloud.
            clearLux += (lastLux - clearLux) * (1 - exp(-(nowMs - lastMs) / FOLLOW_MS))
        }

        val covered = if (near) lux < clearLux * UNCOVER_RATIO else clearLux >= MIN_CLEAR_LUX && lux < clearLux * COVER_RATIO
        if (covered && !near) nearSinceMs = nowMs
        near = covered
        if (!near && lux > clearLux) clearLux = lux
        remember(lux, nowMs)
        states += near
        return states
    }

    private fun remember(lux: Float, nowMs: Long) {
        lastLux = lux
        lastMs = nowMs
    }

    companion object {
        const val MIN_CLEAR_LUX = 20f
        internal const val COVER_RATIO = 0.35f
        private const val UNCOVER_RATIO = 0.55f
        private const val FOLLOW_MS = 3_000f
        private const val ROOM_CHANGED_MS = 3_000L
    }
}

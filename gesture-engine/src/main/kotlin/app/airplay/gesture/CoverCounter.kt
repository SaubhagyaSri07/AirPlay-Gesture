package app.airplay.gesture

/** What a proximity sensor can honestly report: how many times it was covered, never a direction. */
enum class ProximityGesture(val covers: Int) {
    SINGLE(1), DOUBLE(2), TRIPLE(3);

    companion object {
        fun of(covers: Int) = entries.first { it.covers == covers }
    }
}

data class CoverTiming(
    /** How long to wait after an uncover for another cover. */
    val windowMs: Long = 800,
    /** Ignore covers that start this soon after a gesture fired. */
    val cooldownMs: Long = 700,
    /** Shorter covers are sensor noise. */
    val minCoverMs: Long = 30,
    /** Longer covers are a pocket, a face-down phone or a resting hand. */
    val maxCoverMs: Long = 1_200,
)

/**
 * Counts cover/uncover cycles. Deterministic: the caller supplies every timestamp and
 * calls [onTimeout] once [deadlineMs] has passed. Not thread safe.
 */
class CoverCounter(var timing: CoverTiming = CoverTiming()) {
    private var near: Boolean? = null
    private var coverStart: Long? = null
    private var covers = 0
    private var cooldownUntil = Long.MIN_VALUE

    /** When to call [onTimeout], or null if nothing is pending. */
    var deadlineMs: Long? = null
        private set

    fun onReading(isNear: Boolean, nowMs: Long): ProximityGesture? {
        // The caller's timer may run late, so settle an expired sequence first.
        val expired = onTimeout(nowMs)
        val previous = near
        near = isNear
        if (previous == null || previous == isNear) return expired

        if (isNear) {
            if (nowMs >= cooldownUntil) {
                coverStart = nowMs
                deadlineMs = null
            }
            return expired
        }

        val start = coverStart ?: return expired
        coverStart = null
        val duration = nowMs - start
        if (duration > timing.maxCoverMs) {
            covers = 0
            return expired
        }
        if (duration >= timing.minCoverMs) covers++
        if (covers == ProximityGesture.entries.size) return fire(nowMs)
        if (covers > 0) deadlineMs = nowMs + timing.windowMs
        return expired
    }

    fun onTimeout(nowMs: Long): ProximityGesture? {
        val deadline = deadlineMs ?: return null
        return if (nowMs >= deadline) fire(nowMs) else null
    }

    fun reset() {
        near = null
        coverStart = null
        covers = 0
        deadlineMs = null
        cooldownUntil = Long.MIN_VALUE
    }

    private fun fire(nowMs: Long): ProximityGesture {
        val gesture = ProximityGesture.of(covers)
        covers = 0
        deadlineMs = null
        cooldownUntil = nowMs + timing.cooldownMs
        return gesture
    }
}

package app.airplay.camera

import kotlin.math.abs
import kotlin.math.hypot

enum class HandGesture { OPEN_PALM, FIST, SWIPE_LEFT, SWIPE_RIGHT, MOVE_UP, MOVE_DOWN }

enum class HandPose { PALM, FIST, OTHER }

/**
 * The hand in one camera frame, as seen by someone looking at the screen: [x] grows to the right
 * and [y] towards the bottom of the phone, both from 0 to 1.
 */
data class HandSighting(val x: Float, val y: Float, val pose: HandPose)

/** Distances are shares of the camera picture. */
data class HandMotionConfig(
    /** How long a palm or fist must be held still. */
    val holdMs: Long = 700,
    /** Swipe length for a hand that first paused above the phone. */
    val swipeFromRest: Float = 0.26f,
    /** Swipe length for a hand that comes flying in. Longer, because arriving is also a movement. */
    val swipeThrough: Float = 0.5f,
    /** How far to raise or lower the hand for the first volume step, and for each one after it. */
    val volumeStart: Float = 0.16f,
    val volumeStep: Float = 0.08f,
    /** Ignores hands that appear this soon after a gesture, such as one returning from a swipe. */
    val cooldownMs: Long = 900,
)

/**
 * Turns hand positions over time into gestures. Only one gesture fires each time a hand appears,
 * so taking the hand away does nothing. Volume is the exception: it keeps changing while the hand
 * keeps moving the same way.
 *
 * Deterministic and not thread safe: the caller supplies every timestamp.
 */
class HandMotionRecognizer(var config: HandMotionConfig = HandMotionConfig()) {
    private class Point(val at: Long, val hand: HandSighting)

    private enum class Phase { WATCHING, CHANGING_VOLUME, DONE }

    private val track = ArrayDeque<Point>()
    private var phase = Phase.WATCHING
    /** Where the hand last rested. Null until it has been still once. */
    private var rest: Point? = null
    private var volumeDirection = 0
    private var volumeMark = 0f
    private var quietUntil = Long.MIN_VALUE

    fun reset() {
        endAppearance()
        quietUntil = Long.MIN_VALUE
    }

    /** Call for every frame, with null when no hand is visible. */
    fun onFrame(hand: HandSighting?, nowMs: Long): HandGesture? {
        if (hand == null) {
            val last = track.lastOrNull() ?: return null
            if (nowMs - last.at <= LOST_MS) return null // A fast hand blurs and vanishes for a few frames.
            val gesture = if (phase == Phase.WATCHING && rest == null) swipeOutOfPicture() else null
            endAppearance()
            return gesture?.also { quietUntil = nowMs + config.cooldownMs }
        }
        if (track.isEmpty() && nowMs < quietUntil) phase = Phase.DONE
        val point = Point(nowMs, hand)
        track += point
        while (nowMs - track.first().at > MEMORY_MS) track.removeFirst()

        return when (phase) {
            Phase.DONE -> null
            Phase.CHANGING_VOLUME -> nextVolumeStep(point)
            Phase.WATCHING -> {
                if (isStill(STILL_MS, nowMs)) rest = point
                (held(nowMs) ?: swipe(point) ?: startVolume(point))?.also { gesture ->
                    quietUntil = nowMs + config.cooldownMs
                    if (phase == Phase.WATCHING) phase = Phase.DONE
                }
            }
        }
    }

    private fun held(nowMs: Long): HandGesture? {
        if (!isStill(config.holdMs, nowMs)) return null
        val poses = track.filter { nowMs - it.at <= config.holdMs }.map { it.hand.pose }
        fun mostly(pose: HandPose) = poses.count { it == pose } >= poses.size * HOLD_AGREEMENT
        return when {
            mostly(HandPose.PALM) -> HandGesture.OPEN_PALM
            mostly(HandPose.FIST) -> HandGesture.FIST
            else -> null
        }
    }

    private fun swipe(now: Point): HandGesture? {
        val resting = rest
        if (resting != null) {
            if (now.at - resting.at > SWIPE_MS) return null
            return sideways(resting, now, config.swipeFromRest)
        }
        return track.firstNotNullOfOrNull { start ->
            if (now.at - start.at <= SWIPE_MS) sideways(start, now, config.swipeThrough) else null
        }
    }

    /** A quick pass may leave the picture before it is long enough, so leaving at the side counts too. */
    private fun swipeOutOfPicture(): HandGesture? {
        val end = track.last()
        val gesture = track.firstNotNullOfOrNull { start ->
            if (end.at - start.at <= SWIPE_MS) sideways(start, end, config.swipeThrough * 0.5f) else null
        }
        return gesture.takeIf {
            (it == HandGesture.SWIPE_RIGHT && end.hand.x > 1 - EDGE) || (it == HandGesture.SWIPE_LEFT && end.hand.x < EDGE)
        }
    }

    private fun sideways(from: Point, to: Point, distance: Float): HandGesture? {
        val dx = to.hand.x - from.hand.x
        val dy = to.hand.y - from.hand.y
        if (abs(dx) < distance || abs(dx) < abs(dy) * STRAIGHTNESS) return null
        return if (dx > 0) HandGesture.SWIPE_RIGHT else HandGesture.SWIPE_LEFT
    }

    /** Only from rest: an arm usually reaches over the phone from below, which looks like moving up. */
    private fun startVolume(now: Point): HandGesture? {
        val resting = rest ?: return null
        val dy = now.hand.y - resting.hand.y
        if (abs(dy) < config.volumeStart || abs(dy) < abs(now.hand.x - resting.hand.x) * STRAIGHTNESS) return null
        phase = Phase.CHANGING_VOLUME
        volumeDirection = if (dy < 0) -1 else 1
        volumeMark = now.hand.y
        return volumeGesture()
    }

    private fun nextVolumeStep(now: Point): HandGesture? {
        if ((now.hand.y - volumeMark) * volumeDirection < config.volumeStep) return null
        volumeMark += config.volumeStep * volumeDirection
        quietUntil = now.at + config.cooldownMs
        return volumeGesture()
    }

    private fun volumeGesture() = if (volumeDirection < 0) HandGesture.MOVE_UP else HandGesture.MOVE_DOWN

    /** True if the hand stayed in one place for the whole of the last [duration] ms. */
    private fun isStill(duration: Long, nowMs: Long): Boolean {
        // Start from the frame before the period began, so that slow cameras cover all of it.
        val first = track.indexOfLast { nowMs - it.at >= duration }
        if (first < 0) return false
        val here = track.last().hand
        val recent = track.subList(first, track.size)
        return recent.size >= MIN_STILL_FRAMES &&
            recent.all { hypot(it.hand.x - here.x, it.hand.y - here.y) < STILL_DISTANCE }
    }

    private fun endAppearance() {
        track.clear()
        rest = null
        phase = Phase.WATCHING
    }

    private companion object {
        const val LOST_MS = 250L
        const val MEMORY_MS = 1_500L
        const val SWIPE_MS = 800L
        const val STILL_MS = 150L
        const val STILL_DISTANCE = 0.05f
        const val MIN_STILL_FRAMES = 3
        const val HOLD_AGREEMENT = 0.75f
        const val STRAIGHTNESS = 1.6f
        const val EDGE = 0.3f
    }
}

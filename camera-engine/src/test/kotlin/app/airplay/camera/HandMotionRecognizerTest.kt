package app.airplay.camera

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HandMotionRecognizerTest {
    private val recognizer = HandMotionRecognizer()
    private val fired = mutableListOf<HandGesture>()
    private var now = 0L

    /** Moves the hand in a straight line at [fps] frames a second. */
    private fun move(
        fromX: Float, fromY: Float, toX: Float, toY: Float, ms: Long, pose: HandPose = HandPose.PALM, fps: Int = 15,
    ) {
        val frames = (ms * fps / 1_000).toInt().coerceAtLeast(1)
        repeat(frames) {
            val part = (it + 1f) / frames
            frame(HandSighting(fromX + (toX - fromX) * part, fromY + (toY - fromY) * part, pose), 1_000L / fps)
        }
    }

    private fun hold(x: Float, y: Float, ms: Long, pose: HandPose = HandPose.PALM) = move(x, y, x, y, ms, pose)
    private fun away(ms: Long = 1_500) = repeat((ms / 66).toInt()) { frame(null, 66) }
    private fun frame(hand: HandSighting?, after: Long) {
        now += after
        recognizer.onFrame(hand, now)?.let(fired::add)
    }

    private fun expect(vararg gestures: HandGesture) = assertEquals(gestures.toList(), fired)

    @Test fun `palm held still fires once, however long it stays`() {
        hold(0.5f, 0.5f, 4_000)
        away()
        expect(HandGesture.OPEN_PALM)
    }

    @Test fun `fist held still`() {
        hold(0.5f, 0.5f, 1_000, HandPose.FIST)
        expect(HandGesture.FIST)
    }

    @Test fun `another pose held still does nothing`() {
        hold(0.5f, 0.5f, 3_000, HandPose.OTHER)
        expect()
    }

    @Test fun `a palm shown only briefly does nothing`() {
        hold(0.5f, 0.5f, 400)
        away()
        expect()
    }

    @Test fun `swipes after a short pause`() {
        hold(0.35f, 0.5f, 330)
        move(0.35f, 0.5f, 0.8f, 0.5f, 350)
        away()
        hold(0.65f, 0.5f, 330)
        move(0.65f, 0.5f, 0.2f, 0.5f, 350)
        expect(HandGesture.SWIPE_RIGHT, HandGesture.SWIPE_LEFT)
    }

    @Test fun `swipe straight across without a pause`() {
        move(0.1f, 0.5f, 0.9f, 0.55f, 400)
        away()
        move(0.9f, 0.5f, 0.1f, 0.5f, 400)
        expect(HandGesture.SWIPE_RIGHT, HandGesture.SWIPE_LEFT)
    }

    @Test fun `fast swipe that is lost before the far side`() {
        move(0.35f, 0.5f, 0.75f, 0.5f, 200)
        away()
        expect(HandGesture.SWIPE_RIGHT)
    }

    @Test fun `hand returning after a swipe is ignored`() {
        move(0.1f, 0.5f, 0.9f, 0.5f, 400)
        away(400)
        move(0.9f, 0.5f, 0.1f, 0.5f, 400)
        away()
        expect(HandGesture.SWIPE_RIGHT)
    }

    @Test fun `arriving from the side and stopping is not a swipe`() {
        move(0.95f, 0.5f, 0.5f, 0.5f, 400)
        hold(0.5f, 0.5f, 1_000)
        expect(HandGesture.OPEN_PALM)
    }

    @Test fun `arriving from below is not volume up`() {
        move(0.5f, 1f, 0.5f, 0.45f, 400)
        away()
        expect()
    }

    @Test fun `taking the hand away after a palm does nothing`() {
        hold(0.5f, 0.5f, 900)
        move(0.5f, 0.5f, 1f, 0.5f, 300)
        away()
        expect(HandGesture.OPEN_PALM)
    }

    @Test fun `raising the hand keeps turning the volume up`() {
        hold(0.5f, 0.8f, 330)
        move(0.5f, 0.8f, 0.5f, 0.36f, 900)
        assertTrue("$fired", fired.size in 3..5 && fired.all { it == HandGesture.MOVE_UP })
    }

    @Test fun `lowering the hand turns the volume down, and going back up does not undo it`() {
        hold(0.5f, 0.3f, 330)
        move(0.5f, 0.3f, 0.5f, 0.55f, 600)
        val steps = fired.size
        move(0.5f, 0.55f, 0.5f, 0.2f, 600)
        assertTrue("$fired", steps >= 1 && fired.size == steps && fired.all { it == HandGesture.MOVE_DOWN })
    }

    @Test fun `small wobbles still count as still`() {
        repeat(20) { hold(0.5f + if (it % 2 == 0) 0.015f else -0.015f, 0.5f, 67) }
        expect(HandGesture.OPEN_PALM)
    }

    @Test fun `a few lost frames do not interrupt a hold`() {
        hold(0.5f, 0.5f, 400)
        away(140)
        hold(0.5f, 0.5f, 400)
        expect(HandGesture.OPEN_PALM)
    }

    @Test fun `works at a low frame rate`() {
        move(0.35f, 0.5f, 0.35f, 0.5f, 600, fps = 10)
        move(0.35f, 0.5f, 0.8f, 0.5f, 400, fps = 10)
        expect(HandGesture.SWIPE_RIGHT)
    }

    @Test fun `diagonal movements are ignored`() {
        hold(0.3f, 0.3f, 330)
        move(0.3f, 0.3f, 0.7f, 0.7f, 400)
        away()
        expect()
    }
}

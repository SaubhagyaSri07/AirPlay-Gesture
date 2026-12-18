package app.airplay.camera

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.RectF
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.FileNotFoundException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeNoException
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Moves photos of hands across camera-sized pictures and runs the real MediaPipe model on them.
 * The photos are not in the repository; see docs/TESTING.md.
 */
@RunWith(AndroidJUnit4::class)
class HandPipelineDeviceTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val detector = HandDetector(instrumentation.targetContext, 0.6f)
    private val recognizer = HandMotionRecognizer()
    private val fired = mutableListOf<HandGesture>()
    private var now = 0L

    @Test fun recognisesTheOpenHandWhereItIs() {
        val hand = detector.detect(picture(photo("open_hand.jpg"), 0.35f, 0.6f), 1)!!
        assertEquals(HandPose.PALM, hand.pose)
        assertEquals(0.35f, hand.x, 0.12f)
        assertEquals(0.6f, hand.y, 0.15f)
    }

    @Test fun seesNoHandInAnEmptyPicture() = assertNull(detector.detect(picture(null, 0f, 0f), 1))

    @Test fun openHandHeldStill() {
        show("open_hand.jpg", 0.5f to 0.5f, 0.5f to 0.5f, 1_000)
        assertEquals(listOf(HandGesture.OPEN_PALM), fired)
    }

    @Test fun fistHeldStill() {
        show("fist.jpg", 0.5f to 0.5f, 0.5f to 0.5f, 1_000)
        assertEquals(listOf(HandGesture.FIST), fired)
    }

    @Test fun swipeRight() {
        show("open_hand.jpg", 0.35f to 0.5f, 0.35f to 0.5f, 330)
        show("open_hand.jpg", 0.35f to 0.5f, 0.75f to 0.5f, 400)
        assertEquals(listOf(HandGesture.SWIPE_RIGHT), fired)
    }

    @Test fun swipeLeft() {
        show("open_hand.jpg", 0.7f to 0.5f, 0.7f to 0.5f, 330)
        show("open_hand.jpg", 0.7f to 0.5f, 0.3f to 0.5f, 400)
        assertEquals(listOf(HandGesture.SWIPE_LEFT), fired)
    }

    @Test fun raisingTheHand() {
        show("open_hand.jpg", 0.5f to 0.7f, 0.5f to 0.7f, 330)
        show("open_hand.jpg", 0.5f to 0.7f, 0.5f to 0.35f, 700)
        assertTrue("$fired", fired.isNotEmpty() && fired.all { it == HandGesture.MOVE_UP })
    }

    private fun show(name: String, from: Pair<Float, Float>, to: Pair<Float, Float>, ms: Long) {
        val hand = photo(name)
        val frames = (ms / FRAME_MS).toInt()
        repeat(frames) {
            val part = (it + 1f) / frames
            now += FRAME_MS
            val picture = picture(
                hand, from.first + (to.first - from.first) * part, from.second + (to.second - from.second) * part,
            )
            recognizer.onFrame(detector.detect(picture, now), now)?.let(fired::add)
        }
    }

    private fun photo(name: String): Bitmap = try {
        instrumentation.context.assets.open(name).use(BitmapFactory::decodeStream)
    } catch (e: FileNotFoundException) {
        assumeNoException("Test photos are missing", e)
        throw e
    }

    private fun picture(hand: Bitmap?, x: Float, y: Float): Bitmap {
        val picture = Bitmap.createBitmap(240, 320, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(picture).apply { drawColor(Color.rgb(235, 235, 235)) }
        hand?.let {
            val size = 120f
            val left = x * picture.width - size / 2
            val top = y * picture.height - size / 2
            canvas.drawBitmap(it, null, RectF(left, top, left + size, top + size), null)
        }
        return picture
    }

    private companion object {
        const val FRAME_MS = 66L
    }
}

package app.airplay.gesture

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LightCoverClassifierTest {
    private val light = LightCoverClassifier()

    /** Start and end of every cover. */
    private fun covers(readings: List<Pair<Long, Float>>) = buildList<Pair<Long, Long>> {
        var start: Long? = null
        readings.forEach { (time, lux) ->
            light.onReading(lux, time).forEach { near ->
                if (near && start == null) start = time
                if (!near) start?.let { add(it to time); start = null }
            }
        }
    }

    /** Runs readings through the same counter the app uses. */
    private fun gestures(readings: List<Pair<Long, Float>>): List<ProximityGesture> {
        val counter = CoverCounter()
        return buildList {
            readings.forEach { (time, lux) ->
                light.onReading(lux, time).forEach { near -> counter.onReading(near, time)?.let(::add) }
            }
            counter.deadlineMs?.let { counter.onTimeout(it)?.let(::add) }
        }
    }

    private fun wave(times: Int, bright: Float, dark: Float, start: Long = 5_000) =
        listOf(0L to bright) + (0 until times).flatMap {
            listOf(start + it * 800L to dark, start + it * 800L + 350 to bright)
        }

    @Test fun `covers are counted in bright and dim rooms`() = listOf(20_000f, 230f, 30f).forEach { bright ->
        (1..3).forEach { count ->
            val fresh = LightCoverClassifierTest()
            assertEquals(listOf(ProximityGesture.of(count)), fresh.gestures(wave(count, bright, bright * 0.15f)))
        }
    }

    @Test fun `a hand that only dims the light a little is not a cover`() =
        assertTrue(gestures(wave(3, 200f, 120f)).isEmpty())

    @Test fun `nothing happens in the dark`() {
        assertTrue(gestures(wave(2, 12f, 0f)).isEmpty())
        assertTrue(light.tooDark)
    }

    @Test fun `dusk is followed without a cover`() {
        val dusk = (0L..60).map { it * 1_000 to 200f - it * 3f }
        assertTrue(covers(dusk).isEmpty())
        assertFalse(light.tooDark)
    }

    @Test fun `a lamp that goes off is not a gesture, and covers work in the new light`() {
        val off = listOf(0L to 300f, 5_000L to 60f)
        val later = wave(2, 60f, 5f, start = 20_000).drop(1)
        assertEquals(listOf(ProximityGesture.DOUBLE), gestures(off + later))
    }

    @Test fun `a lamp that goes on is not a gesture`() =
        assertTrue(gestures(listOf(0L to 30f, 5_000L to 400f, 9_000L to 400f)).isEmpty())

    /**
     * Recorded on a Redmi Note 10 on 2026-12-19 while a hand covered it slowly. Its readings
     * flicker between 0 and 43 during a cover, which must not split it.
     */
    @Test fun `recorded covers stay in one piece`() {
        val recorded = listOf(
        0 to 8f, 608 to 0f, 2334 to 6f, 2741 to 12f, 2843 to 20f, 3450 to 235f,
        6393 to 0f, 8423 to 240f, 14511 to 15f, 14713 to 7f, 15323 to 0f, 15424 to 6f,
        15526 to 0f, 17963 to 7f, 18267 to 245f, 18469 to 239f, 19788 to 215f, 20601 to 125f,
        20703 to 131f, 21921 to 125f, 22428 to 87f, 22529 to 93f, 23038 to 73f, 24661 to 80f,
        24966 to 72f, 27300 to 77f, 28315 to 72f, 32271 to 66f, 33389 to 60f, 42419 to 139f,
        43637 to 0f, 44041 to 13f, 44449 to 43f, 45161 to 30f, 45262 to 36f, 45973 to 28f,
        46379 to 20f, 47192 to 282f, 47802 to 201f, 48208 to 210f, 49021 to 283f, 49428 to 250f,
        49529 to 244f, 49833 to 233f, 50443 to 228f, 51663 to 235f, 57250 to 240f, 74701 to 232f,
        76730 to 223f, 77136 to 0f, 78962 to 8f, 79470 to 222f, 81501 to 239f, 82108 to 245f,
        95302 to 37f, 95607 to 19f, 95810 to 0f, 96013 to 9f, 96419 to 0f, 96521 to 6f,
        96623 to 0f, 98855 to 6f, 99364 to 0f, 99463 to 9f, 99668 to 0f, 103118 to 9f,
        103218 to 0f, 111846 to 6f, 111948 to 15f, 112861 to 9f, 114382 to 237f, 114890 to 228f,
        115397 to 12f, 115805 to 6f, 116008 to 0f, 116921 to 8f, 117327 to 225f, 117833 to 219f,
        118646 to 24f, 118950 to 29f, 119661 to 37f, 120269 to 217f, 121588 to 222f,
        ).map { (time, lux) -> time.toLong() to lux }
        assertEquals(
            listOf(6_393L, 14_511L, 43_637L, 77_136L, 95_302L, 115_397L, 118_646L),
            covers(recorded).map { it.first },
        )
    }
}

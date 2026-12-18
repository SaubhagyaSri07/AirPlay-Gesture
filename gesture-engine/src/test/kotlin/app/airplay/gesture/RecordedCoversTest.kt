package app.airplay.gesture

import app.airplay.gesture.ProximityGesture.DOUBLE
import app.airplay.gesture.ProximityGesture.SINGLE
import app.airplay.gesture.ProximityGesture.TRIPLE
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Covers made by hand over a OnePlus Nord 5 on 2026-12-19. With a 600 ms window, three
 * sequences with gaps of 629 to 658 ms were split into wrong gestures.
 * The expected list is read from the rhythm of the covers, not from notes made at the time.
 */
class RecordedCoversTest {
    /** Start time to length, in ms. */
    private val covers = listOf(
        1000 to 900, 5817 to 842, 12541 to 2939, 20030 to 422, 23319 to 280,
        24233 to 555, 28429 to 281, 29269 to 423, 33331 to 347, 34237 to 422,
        35220 to 490, 37389 to 424, 38368 to 350, 39347 to 350, 42502 to 416,
        43576 to 394, 44528 to 632, 47753 to 488, 48592 to 486, 49433 to 698,
        51740 to 488, 52579 to 560, 53418 to 630, 57410 to 559, 65252 to 347,
        66021 to 347, 66860 to 348, 100892 to 692, 104598 to 487, 108032 to 208,
        108794 to 502, 111665 to 419, 112577 to 426, 113489 to 701, 115588 to 211,
        116281 to 501, 117192 to 499, 119158 to 346, 120068 to 416, 121043 to 493,
        122520 to 422, 123355 to 491, 124337 to 490,
    )

    @Test fun `default timing recognises the recorded gestures`() {
        val counter = CoverCounter().apply { onReading(false, 0) }
        val gestures = buildList {
            covers.forEach { (start, length) ->
                counter.deadlineMs?.takeIf { it <= start }?.let { counter.onTimeout(it)?.let(::add) }
                counter.onReading(true, start.toLong())?.let(::add)
                counter.onReading(false, start.toLong() + length)?.let(::add)
            }
            counter.deadlineMs?.let { counter.onTimeout(it)?.let(::add) }
        }
        assertEquals(
            listOf(
                SINGLE, SINGLE, SINGLE, DOUBLE, DOUBLE, TRIPLE, TRIPLE, TRIPLE, TRIPLE, TRIPLE, SINGLE, TRIPLE,
                // Screen off from here.
                SINGLE, SINGLE, DOUBLE, TRIPLE, TRIPLE, TRIPLE, TRIPLE,
            ),
            gestures,
        )
    }
}

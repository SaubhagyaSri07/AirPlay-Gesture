package app.airplay.gesture

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class CoverCounterTest {
    private val timing = CoverTiming(windowMs = 600, cooldownMs = 700, minCoverMs = 30, maxCoverMs = 1_200)
    private val counter = CoverCounter(timing).apply { onReading(false, 0) }

    private fun cover(start: Long, length: Long = 150): ProximityGesture? {
        val early = counter.onReading(true, start)
        return counter.onReading(false, start + length) ?: early
    }

    @Test fun `single cover fires only when the window closes`() {
        assertNull(cover(1_000))
        assertNull(counter.onTimeout(1_749))
        assertEquals(ProximityGesture.SINGLE, counter.onTimeout(1_750))
        assertNull(counter.onTimeout(5_000))
    }

    @Test fun `two covers are one double gesture`() {
        assertNull(cover(1_000))
        assertNull(cover(1_400))
        assertEquals(ProximityGesture.DOUBLE, counter.onTimeout(2_150))
    }

    @Test fun `third cover fires immediately`() {
        cover(1_000); cover(1_400)
        assertEquals(ProximityGesture.TRIPLE, cover(1_800))
        assertNull(counter.deadlineMs)
    }

    @Test fun `no timeout while a following cover is in progress`() {
        cover(1_000)
        counter.onReading(true, 1_700)
        assertNull(counter.deadlineMs)
        assertNull(counter.onReading(false, 2_500))
        assertEquals(ProximityGesture.DOUBLE, counter.onTimeout(3_100))
    }

    @Test fun `long cover such as a pocket is ignored and discards the sequence`() {
        cover(1_000)
        assertNull(cover(1_400, length = 1_201))
        assertNull(counter.deadlineMs)
    }

    @Test fun `noise shorter than the minimum is not a cover`() {
        assertNull(cover(1_000, length = 10))
        assertNull(counter.deadlineMs)
    }

    @Test fun `noise after a real cover still lets that cover fire`() {
        cover(1_000)
        cover(1_300, length = 10)
        assertNotNull(counter.deadlineMs)
        assertEquals(ProximityGesture.SINGLE, counter.onTimeout(1_910))
    }

    @Test fun `covers starting in the cooldown are ignored`() {
        cover(1_000); cover(1_400); cover(1_800)
        assertNull(cover(2_100))
        assertNull(counter.deadlineMs)
        cover(2_700)
        assertEquals(ProximityGesture.SINGLE, counter.onTimeout(3_450))
    }

    @Test fun `starting covered needs an uncover first`() {
        counter.reset()
        counter.onReading(true, 0)
        assertNull(counter.onReading(false, 200))
        assertNull(counter.deadlineMs)
    }

    @Test fun `late timer is settled by the next reading`() {
        cover(1_000)
        assertEquals(ProximityGesture.SINGLE, counter.onReading(true, 1_900))
        assertNull(counter.onReading(false, 2_000))
        assertNull(counter.deadlineMs)
    }

    @Test fun `repeated identical readings change nothing`() {
        counter.onReading(true, 1_000)
        counter.onReading(true, 1_050)
        counter.onReading(false, 1_100)
        counter.onReading(false, 1_200)
        assertEquals(1_700L, counter.deadlineMs)
    }
}

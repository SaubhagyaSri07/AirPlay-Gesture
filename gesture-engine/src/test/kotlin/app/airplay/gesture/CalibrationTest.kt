package app.airplay.gesture

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CalibrationTest {
    private val none = CalibrationSamples(emptyList(), emptyList())
    private fun samples(clear: Float, covered: Float) = CalibrationSamples(listOf(clear), listOf(covered))
    private fun threshold(result: CalibrationResult) = (result as CalibrationResult.Proximity).threshold.thresholdCm

    @Test fun `binary proximity sensor gets the midpoint`() =
        assertEquals(2.5f, threshold(Calibrator.calibrate(samples(5f, 0f), none)))

    @Test fun `one stray reading does not move the threshold`() = assertEquals(
        5f,
        threshold(Calibrator.calibrate(CalibrationSamples(listOf(8f, 8f, 0f), listOf(2f, 2f, 8f)), none)),
    )

    @Test fun `proximity wins when both sensors see the hand`() =
        assertTrue(Calibrator.calibrate(samples(5f, 0f), samples(200f, 0f)) is CalibrationResult.Proximity)

    @Test fun `light takes over when proximity never changes, as on a Redmi Note 10`() =
        assertEquals(CalibrationResult.Light(230f, 6f), Calibrator.calibrate(samples(5f, 5f), samples(230f, 6f)))

    @Test fun `light takes over when there is no proximity sensor`() =
        assertEquals(CalibrationResult.Light(230f, 6f), Calibrator.calibrate(none, samples(230f, 6f)))

    @Test fun `failures are told apart`() {
        assertEquals(CalibrationResult.TooDark, Calibrator.calibrate(samples(5f, 5f), samples(8f, 0f)))
        assertEquals(CalibrationResult.NotNoticed, Calibrator.calibrate(samples(5f, 5f), samples(230f, 180f)))
        assertEquals(CalibrationResult.NotNoticed, Calibrator.calibrate(none, none))
    }

    @Test fun `default threshold fits short and long range sensors`() {
        assertTrue(NearThreshold.default(1f).isNear(0f))
        assertFalse(NearThreshold.default(1f).isNear(1f))
        assertTrue(NearThreshold.default(100f).isNear(3f))
        assertFalse(NearThreshold.default(100f).isNear(5f))
    }
}

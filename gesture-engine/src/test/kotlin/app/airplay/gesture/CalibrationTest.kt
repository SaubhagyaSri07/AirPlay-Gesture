package app.airplay.gesture

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CalibrationTest {
    @Test fun `binary sensor gets the midpoint`() {
        val result = Calibrator.calibrate(listOf(5f, 5f), listOf(0f)) as CalibrationResult.Success
        assertEquals(2.5f, result.threshold.thresholdCm)
    }

    @Test fun `one stray reading does not move the threshold`() {
        val result = Calibrator.calibrate(listOf(8f, 8f, 0f), listOf(2f, 2f, 8f)) as CalibrationResult.Success
        assertEquals(5f, result.threshold.thresholdCm)
    }

    @Test fun `failed calibrations are reported`() {
        assertEquals(CalibrationResult.NoDifference, Calibrator.calibrate(listOf(5f), listOf(5f)))
        assertEquals(CalibrationResult.NoDifference, Calibrator.calibrate(listOf(0f), listOf(5f)))
        assertEquals(CalibrationResult.NoReadings, Calibrator.calibrate(emptyList(), listOf(0f)))
    }

    @Test fun `default threshold fits short and long range sensors`() {
        assertTrue(NearThreshold.default(1f).isNear(0f))
        assertFalse(NearThreshold.default(1f).isNear(1f))
        assertTrue(NearThreshold.default(100f).isNear(3f))
        assertFalse(NearThreshold.default(100f).isNear(5f))
    }
}

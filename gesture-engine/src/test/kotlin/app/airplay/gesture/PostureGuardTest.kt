package app.airplay.gesture

import org.junit.Assert.assertEquals
import org.junit.Test

class PostureGuardTest {
    private fun judge(vararg samples: Triple<Float, Float, Float>) =
        PostureGuard().apply { samples.forEach { (x, y, z) -> onAcceleration(x, y, z) } }.posture()

    @Test fun `flat on a table`() =
        assertEquals(Posture.FACE_UP_STILL, judge(*Array(6) { Triple(0.1f, 0f, 9.8f) }))

    @Test fun `upright in a pocket`() =
        assertEquals(Posture.NOT_FACE_UP, judge(*Array(6) { Triple(0f, 9.8f, 0.3f) }))

    @Test fun `face down`() =
        assertEquals(Posture.NOT_FACE_UP, judge(*Array(6) { Triple(0f, 0f, -9.8f) }))

    @Test fun `shaken while flat`() =
        assertEquals(Posture.MOVING, judge(*Array(8) { Triple(0f, 0f, if (it % 2 == 0) 7f else 13f) }))

    @Test fun `too few samples`() =
        assertEquals(Posture.UNKNOWN, judge(Triple(0f, 0f, 9.8f)))
}

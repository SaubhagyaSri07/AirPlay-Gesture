package app.airplay.music

import org.junit.Assert.assertEquals
import org.junit.Test

class PlayOrderTest {
    @Test fun `moving down and up`() {
        assertEquals(listOf("b", "c", "a"), listOf("a", "b", "c").moved(0, 2))
        assertEquals(listOf("c", "a", "b"), listOf("a", "b", "c").moved(2, 0))
    }

    @Test fun `shuffling starts with the current song and keeps every song once`() = repeat(20) {
        val order = shuffledFrom(current = 3, count = 8)
        assertEquals(3, order.first())
        assertEquals((0 until 8).toList(), order.sorted())
    }

    @Test fun `shuffling without a current song`() =
        assertEquals(emptyList<Int>(), shuffledFrom(current = 0, count = 0))
}

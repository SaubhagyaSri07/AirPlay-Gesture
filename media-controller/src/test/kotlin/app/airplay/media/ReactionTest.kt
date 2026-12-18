package app.airplay.media

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReactionTest {
    private val before = PlaybackSnapshot(playing = true, song = "a", positionMs = 60_000, atMs = 0)
    private val unchanged = before.copy(positionMs = 61_000, atMs = 1_000)

    @Test fun `playback that just carries on is not a reaction`() =
        MediaCommand.entries.filter { it.keyCode() != null }.forEach { assertFalse(reacted(it, before, unchanged)) }

    @Test fun `pausing is a reaction to play or pause only`() {
        val paused = before.copy(playing = false, positionMs = 60_100, atMs = 100)
        assertTrue(reacted(MediaCommand.PLAY_PAUSE, before, paused))
        assertFalse(reacted(MediaCommand.NEXT, before, paused))
    }

    @Test fun `a new song is a reaction to a skip`() =
        assertTrue(reacted(MediaCommand.NEXT, before, unchanged.copy(song = "b", positionMs = 0)))

    @Test fun `restarting the song is a reaction to previous`() =
        assertTrue(reacted(MediaCommand.PREVIOUS, before, unchanged.copy(positionMs = 100)))

    @Test fun `previous at the start of a song cannot be told apart, so it counts`() =
        assertTrue(reacted(MediaCommand.PREVIOUS, before.copy(positionMs = 500), unchanged.copy(positionMs = 600)))
}

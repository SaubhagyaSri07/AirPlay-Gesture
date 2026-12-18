package app.airplay.media

import android.media.session.PlaybackState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SessionRoutingTest {
    private fun session(name: String, playing: Boolean) = MediaSessionInfo(name, name, playing)
    private val paused = session("paused", false)
    private val playing = session("playing", true)

    @Test fun `automatic prefers the app that is playing`() =
        assertEquals(playing, chooseSession(listOf(paused, playing), null))

    @Test fun `automatic uses Android's order when nothing plays`() =
        assertEquals(paused, chooseSession(listOf(paused, session("other", false)), null))

    @Test fun `a pinned app wins over a playing one`() =
        assertEquals(paused, chooseSession(listOf(playing, paused), "paused"))

    @Test fun `a pinned app that is not active never falls back`() =
        assertNull(chooseSession(listOf(playing), "missing"))

    @Test fun `an empty player does not count, a paused song or an untitled stream does`() {
        assertFalse(paused.hasContent)
        assertTrue(paused.copy(title = "Song").hasContent)
        assertTrue(playing.hasContent)
    }

    @Test fun `no sessions`() = assertNull(chooseSession(emptyList(), null))

    @Test fun `play and pause depend on the current state`() {
        assertEquals(setOf(MediaCommand.PLAY_PAUSE), supportedCommands(PlaybackState.ACTION_PAUSE, true))
        assertEquals(emptySet<MediaCommand>(), supportedCommands(PlaybackState.ACTION_PLAY, true))
        assertEquals(setOf(MediaCommand.PLAY_PAUSE), supportedCommands(PlaybackState.ACTION_PLAY_PAUSE, false))
    }

    @Test fun `skips are read from the declared actions`() = assertEquals(
        setOf(MediaCommand.NEXT, MediaCommand.PREVIOUS),
        supportedCommands(PlaybackState.ACTION_SKIP_TO_NEXT or PlaybackState.ACTION_SKIP_TO_PREVIOUS, true),
    )

    @Test fun `an app that declares nothing is unknown, not incapable`() =
        assertNull(supportedCommands(0, true))

    @Test fun `position advances only while playing and stops at the end`() {
        val info = playing.copy(positionMs = 1_000, positionAtMs = 10_000, durationMs = 5_000)
        assertEquals(3_000L, info.positionNow(12_000))
        assertEquals(5_000L, info.positionNow(60_000))
        assertEquals(1_000L, info.copy(playing = false).positionNow(12_000))
    }
}

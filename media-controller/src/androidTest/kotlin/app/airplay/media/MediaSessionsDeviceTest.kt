package app.airplay.media

import android.content.Intent
import android.media.MediaMetadata
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.Handler
import android.os.Looper
import android.os.ParcelFileDescriptor
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Uses real Android media sessions, with notification access granted through the shell. */
@RunWith(AndroidJUnit4::class)
class MediaSessionsDeviceTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext
    private val sessions = MediaSessions(context)
    private val commander = MediaCommander(context, sessions)
    private val received = LinkedBlockingQueue<String>()
    @Volatile private var ignoreKeys = false
    @Volatile private var ignoreTransport = false
    private lateinit var session: MediaSession

    @Before fun setUp() {
        access(true)
        session = MediaSession(context, "test").apply {
            setCallback(FakePlayer(), Handler(Looper.getMainLooper()))
            isActive = true
        }
        publish("First song", PlaybackState.STATE_PLAYING, ALL)
    }

    @After fun tearDown() {
        session.release()
        access(false)
    }

    @Test fun readsWhatAnAppIsPlaying() {
        val info = sessions.state().sessions!!.first { it.packageName == context.packageName }
        assertEquals("First song", info.title)
        assertEquals("Test artist", info.artist)
        assertEquals(200_000L, info.durationMs)
        assertTrue(info.playing)
    }

    @Test fun controlsThePinnedSession() {
        send(MediaCommand.NEXT, "next")
        send(MediaCommand.PREVIOUS, "previous")
        send(MediaCommand.PLAY_PAUSE, "pause")
        send(MediaCommand.PLAY_PAUSE, "play")
    }

    @Test fun reportsUnsupportedCommandsAndSendsNothing() {
        publish("Advert", PlaybackState.STATE_PLAYING, PlaybackState.ACTION_PAUSE)
        assertEquals(CommandOutcome.UNSUPPORTED, run(MediaCommand.NEXT, context.packageName).outcome)
        assertEquals(null, received.poll(1, TimeUnit.SECONDS))
        send(MediaCommand.PLAY_PAUSE, "pause")
    }

    @Test fun neverSendsToAnotherAppWhenThePinnedOneIsMissing() {
        assertEquals(CommandOutcome.APP_NOT_ACTIVE, run(MediaCommand.NEXT, "not.installed").outcome)
        assertEquals(null, received.poll(1, TimeUnit.SECONDS))
    }

    @Test fun observesSongChanges(): Unit = runBlocking {
        withTimeout(5_000) {
            sessions.observe().first { state -> state.sessions!!.any { it.title == "First song" } }
        }
        Handler(Looper.getMainLooper()).postDelayed({ publish("Second song", PlaybackState.STATE_PLAYING, ALL) }, 500)
        withTimeout(5_000) {
            sessions.observe().first { state -> state.sessions!!.any { it.title == "Second song" } }
        }
    }

    @Test fun withoutAccessReportsItInsteadOfCrashing(): Unit = runBlocking {
        access(false)
        assertFalse(sessions.state().hasAccess)
        assertFalse(sessions.observe().first().hasAccess)
    }

    @Test fun ignoresAPlayerWithNothingLoaded() {
        val empty = MediaSession(context, "empty").apply { isActive = true }
        try {
            Thread.sleep(300)
            val own = sessions.state().sessions!!.filter { it.packageName == context.packageName }
            assertEquals(listOf("First song"), own.map { it.title })
        } finally {
            empty.release()
        }
    }

    @Test fun fallsBackWhenAnAppIgnoresMediaKeys() {
        ignoreKeys = true
        send(MediaCommand.PLAY_PAUSE, "pause")
        send(MediaCommand.PLAY_PAUSE, "play")
        assertTrue(received.isEmpty())
    }

    @Test fun reportsAnAppThatNeverReacts() {
        ignoreKeys = true
        ignoreTransport = true
        assertEquals(CommandOutcome.NO_RESPONSE, run(MediaCommand.PLAY_PAUSE, context.packageName).outcome)
    }

    /** Reacts like a real player, unless told to ignore one way of sending commands. */
    private inner class FakePlayer : MediaSession.Callback() {
        private var song = 1

        override fun onMediaButtonEvent(intent: Intent) = ignoreKeys || super.onMediaButtonEvent(intent)
        override fun onPlay() = react("play") { publish("First song", PlaybackState.STATE_PLAYING, ALL) }
        override fun onPause() = react("pause") { publish("First song", PlaybackState.STATE_PAUSED, ALL) }
        override fun onSkipToNext() = react("next") { publish("Song ${++song}", PlaybackState.STATE_PLAYING, ALL) }
        override fun onSkipToPrevious() =
            react("previous") { publish("Song ${--song}", PlaybackState.STATE_PLAYING, ALL) }

        private fun react(name: String, change: () -> Unit) {
            if (ignoreTransport) return
            received += name
            change()
        }
    }

    private fun run(command: MediaCommand, pinned: String) = runBlocking { commander.execute(command, pinned) }

    private fun send(command: MediaCommand, expected: String) {
        assertEquals(CommandOutcome.DONE, run(command, context.packageName).outcome)
        assertEquals(expected, received.poll(5, TimeUnit.SECONDS))
    }

    private fun publish(title: String, state: Int, actions: Long) {
        session.setMetadata(
            MediaMetadata.Builder()
                .putString(MediaMetadata.METADATA_KEY_TITLE, title)
                .putString(MediaMetadata.METADATA_KEY_ARTIST, "Test artist")
                .putLong(MediaMetadata.METADATA_KEY_DURATION, 200_000).build(),
        )
        session.setPlaybackState(PlaybackState.Builder().setActions(actions).setState(state, 0, 1f).build())
        Thread.sleep(200)
    }

    private fun access(allow: Boolean) {
        val verb = if (allow) "allow_listener" else "disallow_listener"
        val output = instrumentation.uiAutomation.executeShellCommand(
            "cmd notification $verb ${sessions.accessComponent.flattenToString()}",
        )
        ParcelFileDescriptor.AutoCloseInputStream(output).use { it.readBytes() }
        repeat(30) { if (sessions.state().hasAccess == allow) return; Thread.sleep(100) }
        error("Notification access did not change to $allow")
    }

    private companion object {
        const val ALL = PlaybackState.ACTION_PLAY or PlaybackState.ACTION_PAUSE or
            PlaybackState.ACTION_SKIP_TO_NEXT or PlaybackState.ACTION_SKIP_TO_PREVIOUS
    }
}

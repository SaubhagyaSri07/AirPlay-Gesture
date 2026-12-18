package app.airplay.media

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.Handler
import android.os.Looper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/** Sends real media keys through Android to a real media session that is playing silence. */
@RunWith(AndroidJUnit4::class)
class MediaCommanderDeviceTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val commander = MediaCommander(context, MediaSessions(context))

    private fun run(command: MediaCommand) = runBlocking { commander.execute(command) }

    @Test fun mediaKeysReachThePlayingSession() {
        val received = LinkedBlockingQueue<String>()
        val session = MediaSession(context, "test").apply {
            setCallback(object : MediaSession.Callback() {
                override fun onPlay() { received += "play" }
                override fun onPause() { received += "pause" }
                override fun onSkipToNext() { received += "next" }
                override fun onSkipToPrevious() { received += "previous" }
            }, Handler(Looper.getMainLooper()))
            setPlaybackState(
                PlaybackState.Builder()
                    .setActions(
                        PlaybackState.ACTION_PLAY or PlaybackState.ACTION_PAUSE or
                            PlaybackState.ACTION_PLAY_PAUSE or PlaybackState.ACTION_SKIP_TO_NEXT or
                            PlaybackState.ACTION_SKIP_TO_PREVIOUS,
                    )
                    .setState(PlaybackState.STATE_PLAYING, 0, 1f).build(),
            )
            isActive = true
        }
        val track = silence().apply { play() }
        try {
            Thread.sleep(1_000) // Android routes keys by which app played audio last.
            listOf(
                MediaCommand.NEXT to "next",
                MediaCommand.PREVIOUS to "previous",
                MediaCommand.PLAY_PAUSE to "pause",
            ).forEach { (command, expected) ->
                assertEquals(CommandOutcome.SENT, run(command).outcome)
                assertEquals(expected, received.poll(5, TimeUnit.SECONDS))
            }
        } finally {
            track.release()
            session.release()
        }
    }

    @Test fun volumeAndMuteChangeTheMusicStream() {
        val audio = context.getSystemService(AudioManager::class.java)
        val stream = AudioManager.STREAM_MUSIC
        val original = audio.getStreamVolume(stream)
        try {
            audio.setStreamVolume(stream, 5, 0)
            run(MediaCommand.VOLUME_UP)
            awaitEquals(6) { audio.getStreamVolume(stream) }
            run(MediaCommand.VOLUME_DOWN)
            awaitEquals(5) { audio.getStreamVolume(stream) }
            run(MediaCommand.MUTE)
            awaitEquals(true) { audio.isStreamMute(stream) }
            run(MediaCommand.MUTE)
            awaitEquals(false) { audio.isStreamMute(stream) }
        } finally {
            audio.setStreamVolume(stream, original, 0)
        }
    }

    private fun <T> awaitEquals(expected: T, actual: () -> T) {
        repeat(30) { if (actual() == expected) return; Thread.sleep(100) }
        assertEquals(expected, actual())
    }

    private fun silence(): AudioTrack {
        val rate = 44_100
        return AudioTrack.Builder()
            .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).build())
            .setAudioFormat(
                AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(rate).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build(),
            )
            .setTransferMode(AudioTrack.MODE_STATIC)
            .setBufferSizeInBytes(rate * 2)
            .build().apply {
                write(ShortArray(rate), 0, rate)
                setLoopPoints(0, rate, -1)
            }
    }
}

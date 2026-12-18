package app.airplay.music

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Plays real files through the real service. Needs three or more songs of at least
 * ten seconds in the media library; see docs/TESTING.md.
 */
@RunWith(AndroidJUnit4::class)
class PlaybackDeviceTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext
    private lateinit var songs: List<Song>
    private lateinit var player: PlayerConnection

    @Before fun setUp() {
        instrumentation.uiAutomation.grantRuntimePermission(context.packageName, "android.permission.READ_MEDIA_AUDIO")
        songs = SongScanner(context).query().filter { it.durationMs >= 10_000 }
        assumeTrue("Not enough songs on this device", songs.size >= 3)
        onMain { player = PlayerConnection(context) }
    }

    @After fun tearDown() {
        if (!::player.isInitialized) return
        onMain {
            player.clearQueue()
            player.setShuffle(false)
            player.setRepeat(RepeatMode.OFF)
            player.release()
        }
    }

    @Test fun playsAndPauses() {
        onMain { player.play(songs, 0) }
        await("playing") { it.playing && it.current?.songId == songs[0].id }
        await("duration") { it.durationMs >= 10_000 }
        val position = position()
        Thread.sleep(1_000)
        assertTrue("position moves", position() > position)
        onMain { player.togglePlay() }
        await("paused") { !it.playing }
    }

    @Test fun nextPreviousAndSeek() {
        onMain { player.play(songs, 0) }
        await("first") { it.playing }
        onMain { player.next() }
        await("second") { it.index == 1 }
        onMain { player.previous() }
        await("first again") { it.index == 0 && it.playing }
        onMain { player.seekTo(6_000) }
        Thread.sleep(500)
        assertTrue("seeked", position() >= 6_000)
        onMain { player.previous() } // More than three seconds in, so it restarts the song.
        Thread.sleep(500)
        assertEquals(0, player.state.value.index)
        assertTrue("restarted", position() < 3_000)
    }

    @Test fun queueEdits() {
        onMain { player.play(songs.take(2), 0) }
        await("two queued") { it.queue.size == 2 }
        onMain { player.playNext(songs[2]) }
        await("inserted next") { state -> state.queue.map { it.songId } == listOf(songs[0], songs[2], songs[1]).map { it.id } }
        onMain { player.removeFromQueue(player.state.value.queue[2]) }
        await("removed") { it.queue.size == 2 }
        onMain { player.jumpTo(player.state.value.queue[1]) }
        await("jumped") { it.index == 1 && it.playing }
    }

    @Test fun reordersTheQueue() {
        onMain { player.play(songs, 0) }
        await("queued") { it.queue.size == songs.size && it.playing }
        val expected = ids().moved(0, 2)
        onMain { player.move(0, 2) }
        await("moved, still on the same song") { s -> s.queue.map { it.songId } == expected && s.index == 2 && s.playing }
    }

    @Test fun shuffledQueueShowsWhatPlaysNext() {
        onMain { player.shuffle(songs) }
        await("starts at the top") { it.shuffle && it.queue.size == songs.size && it.index == 0 && it.playing }
        val expected = ids().moved(songs.size - 1, 1)
        onMain { player.move(songs.size - 1, 1) }
        await("moved up") { s -> s.queue.map { it.songId } == expected }
        onMain { player.next() }
        await("the moved song plays next") { it.index == 1 && it.current?.songId == expected[1] }
        onMain { player.playNext(songs[0]) }
        await("play next while shuffling") { it.queue.size == songs.size + 1 && it.queue[2].songId == songs[0].id }
        assertEquals("keys stay unique", songs.size + 1, player.state.value.queue.map { it.key }.distinct().size)
        onMain { player.setShuffle(false) }
        await("original order") { s -> s.queue.take(songs.size).map { it.songId } == songs.map { it.id } }
    }

    private fun ids() = player.state.value.queue.map { it.songId }

    @Test fun removesEveryCopyOfADeletedSong() {
        onMain { player.play(songs.take(2) + songs[0], 1) }
        await("queued") { it.queue.size == 3 }
        onMain { player.removeFromQueue(songs[0].id) }
        await("removed") { it.queue.size == 1 && it.current?.songId == songs[1].id }
    }

    @Test fun shuffleAndRepeatModes() {
        onMain { player.shuffle(songs) }
        await("shuffling") { it.shuffle && it.playing && it.queue.size == songs.size }
        RepeatMode.entries.reversed().forEach { mode ->
            onMain { player.setRepeat(mode) }
            await("repeat $mode") { it.repeat == mode }
        }
    }

    @Test fun missingFileIsSkipped() {
        val gone = songs[0].copy(id = Long.MAX_VALUE - 1, title = "Gone")
        onMain { player.play(listOf(gone, songs[1]), 0) }
        await("skipped to the next song") { it.index == 1 && it.playing }
    }

    @Test fun readsTagsAndArtwork() {
        val tagged = songs.filter { it.artist != "Unknown artist" && it.album != "Unknown album" }
        assumeTrue("No tagged songs on this device", tagged.isNotEmpty())
        val art = kotlinx.coroutines.runBlocking { tagged.firstNotNullOfOrNull { ArtworkLoader(context).load(it.id, 256) } }
        assertNotNull("artwork", art)
    }

    private fun onMain(action: () -> Unit) = instrumentation.runOnMainSync(action)

    private fun position(): Long {
        var value = 0L
        onMain { value = player.positionMs }
        return value
    }

    private fun await(what: String, condition: (PlayerState) -> Boolean) {
        repeat(80) { if (condition(player.state.value)) return; Thread.sleep(100) }
        throw AssertionError("Timed out waiting for: $what. State: ${player.state.value}")
    }
}

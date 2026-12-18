package app.airplay.music

import android.content.ComponentName
import android.content.Context
import android.os.Bundle
import androidx.annotation.OptIn
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaController
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionToken
import java.util.concurrent.ExecutionException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class RepeatMode { OFF, ALL, ONE }

data class QueueItem(
    /** Unique in the queue, even when a song is in it twice. */
    val key: String,
    val songId: Long,
    val title: String,
    val artist: String,
    /** The player's own index, which differs from the place in the queue while shuffling. */
    internal val playerIndex: Int,
)

data class PlayerState(
    /** In the order the songs will play. */
    val queue: List<QueueItem> = emptyList(),
    /** Place of the current song in [queue]. */
    val index: Int = 0,
    val playing: Boolean = false,
    val durationMs: Long = 0,
    val shuffle: Boolean = false,
    val repeat: RepeatMode = RepeatMode.OFF,
    val failed: Boolean = false,
) {
    val current get() = queue.getOrNull(index)
}

/** The app's remote control for [PlaybackService]. Use it on the main thread. */
class PlayerConnection(context: Context) {
    private val mutableState = MutableStateFlow(PlayerState())
    val state = mutableState.asStateFlow()

    private var controller: MediaController? = null
    private val waiting = mutableListOf<(MediaController) -> Unit>()
    private val future = MediaController.Builder(
        context, SessionToken(context, ComponentName(context, PlaybackService::class.java)),
    ).buildAsync()

    init {
        future.addListener({
            val connected = try {
                future.get()
            } catch (_: ExecutionException) {
                return@addListener
            } catch (_: java.util.concurrent.CancellationException) {
                return@addListener
            }
            controller = connected
            connected.addListener(object : Player.Listener {
                override fun onEvents(player: Player, events: Player.Events) =
                    publish(
                        player,
                        events.containsAny(Player.EVENT_TIMELINE_CHANGED, Player.EVENT_SHUFFLE_MODE_ENABLED_CHANGED),
                    )
            })
            publish(connected, queueChanged = true)
            waiting.forEach { it(connected) }
            waiting.clear()
        }, ContextCompat.getMainExecutor(context))
    }

    val positionMs get() = controller?.currentPosition ?: 0

    fun play(songs: List<Song>, startIndex: Int) = withPlayer {
        it.shuffleModeEnabled = false
        start(it, songs, startIndex)
    }

    fun shuffle(songs: List<Song>) = withPlayer {
        if (songs.isEmpty()) return@withPlayer
        it.shuffleModeEnabled = false
        start(it, songs, songs.indices.random())
        it.shuffleModeEnabled = true // Switching it on now shuffles starting from the chosen song.
    }

    private fun start(player: Player, songs: List<Song>, index: Int) {
        player.setMediaItems(songs.map { it.toMediaItem() }, index, 0)
        player.prepare()
        player.play()
    }

    @OptIn(UnstableApi::class)
    fun playNext(song: Song) = withPlayer {
        if (it.mediaItemCount == 0) start(it, listOf(song), 0)
        else it.send(QueueCommands.PLAY_NEXT) { putBundle(QueueCommands.ITEM, song.toMediaItem().toBundle()) }
    }

    fun addToQueue(song: Song) = withPlayer {
        if (it.mediaItemCount == 0) start(it, listOf(song), 0) else it.addMediaItem(song.toMediaItem())
    }

    fun removeFromQueue(item: QueueItem) = withPlayer { it.removeMediaItem(item.playerIndex) }

    /** Removes every copy, for example after the file was deleted. */
    fun removeFromQueue(songId: Long) = withPlayer {
        for (index in it.mediaItemCount - 1 downTo 0) {
            if (it.getMediaItemAt(index).mediaId == songId.toString()) it.removeMediaItem(index)
        }
    }

    /** Moves a song between places in [PlayerState.queue]. */
    fun move(from: Int, to: Int) = withPlayer {
        it.send(QueueCommands.MOVE) {
            putInt(QueueCommands.FROM, from)
            putInt(QueueCommands.TO, to)
        }
    }

    fun clearQueue() = withPlayer { it.clearMediaItems() }

    fun jumpTo(item: QueueItem) = withPlayer {
        it.seekToDefaultPosition(item.playerIndex)
        resume(it)
    }

    fun togglePlay() = withPlayer { if (it.isPlaying) it.pause() else resume(it) }

    private fun resume(player: Player) {
        if (player.playbackState == Player.STATE_IDLE) player.prepare()
        if (player.playbackState == Player.STATE_ENDED) player.seekToDefaultPosition()
        player.play()
    }

    fun next() = withPlayer { it.seekToNext() }
    fun previous() = withPlayer { it.seekToPrevious() }
    fun seekTo(ms: Long) = withPlayer { it.seekTo(ms) }
    fun setShuffle(on: Boolean) = withPlayer { it.shuffleModeEnabled = on }

    fun setRepeat(mode: RepeatMode) = withPlayer {
        it.repeatMode = when (mode) {
            RepeatMode.OFF -> Player.REPEAT_MODE_OFF
            RepeatMode.ALL -> Player.REPEAT_MODE_ALL
            RepeatMode.ONE -> Player.REPEAT_MODE_ONE
        }
    }

    /** Music keeps playing; only this remote control goes away. */
    fun release() {
        controller = null
        waiting.clear()
        MediaController.releaseFuture(future)
    }

    private fun withPlayer(action: (MediaController) -> Unit) {
        controller?.let(action) ?: run { waiting += action }
    }

    private fun publish(player: Player, queueChanged: Boolean) {
        val queue = if (queueChanged) {
            val copies = mutableMapOf<String, Int>()
            player.currentTimeline.playOrder(player.shuffleModeEnabled).map { index ->
                val item = player.getMediaItemAt(index)
                val copy = copies.merge(item.mediaId, 1, Int::plus)
                QueueItem(
                    key = "${item.mediaId}-$copy",
                    songId = item.mediaId.toLongOrNull() ?: -1,
                    title = item.mediaMetadata.title?.toString().orEmpty(),
                    artist = item.mediaMetadata.artist?.toString().orEmpty(),
                    playerIndex = index,
                )
            }
        } else {
            mutableState.value.queue
        }
        mutableState.value = PlayerState(
            queue = queue,
            index = queue.indexOfFirst { it.playerIndex == player.currentMediaItemIndex }.coerceAtLeast(0),
            playing = player.isPlaying,
            durationMs = player.duration.coerceAtLeast(0),
            shuffle = player.shuffleModeEnabled,
            repeat = when (player.repeatMode) {
                Player.REPEAT_MODE_ALL -> RepeatMode.ALL
                Player.REPEAT_MODE_ONE -> RepeatMode.ONE
                else -> RepeatMode.OFF
            },
            failed = player.playerError != null,
        )
    }
}

private fun MediaController.send(command: SessionCommand, args: Bundle.() -> Unit) {
    sendCustomCommand(command, Bundle().apply(args))
}

private fun Song.toMediaItem() = MediaItem.Builder()
    .setMediaId(id.toString())
    .setMediaMetadata(
        MediaMetadata.Builder().setTitle(title).setArtist(artist).setAlbumTitle(album).build(),
    )
    .build()

package app.airplay.music

import android.app.PendingIntent
import android.os.Bundle
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.ShuffleOrder
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionError
import androidx.media3.session.SessionResult
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import kotlin.random.Random

/**
 * Plays music in the background. Media3 adds the notification, the lock-screen controls and
 * Bluetooth buttons, and handles calls and unplugged headphones.
 */
@OptIn(UnstableApi::class)
class PlaybackService : MediaSessionService() {
    private var session: MediaSession? = null

    override fun onCreate() {
        super.onCreate()
        val music = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()
        val player = ExoPlayer.Builder(this)
            .setAudioAttributes(music, /* handleAudioFocus = */ true)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_LOCAL)
            .build()
        player.addListener(SkipUnplayable(player))
        player.addListener(ShuffleFromCurrent(player))
        val builder = MediaSession.Builder(this, player).setCallback(SessionCallback(player))
        packageManager.getLaunchIntentForPackage(packageName)?.let {
            builder.setSessionActivity(PendingIntent.getActivity(this, 0, it, PendingIntent.FLAG_IMMUTABLE))
        }
        session = builder.build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo) = session

    override fun onDestroy() {
        session?.run {
            player.release()
            release()
        }
        session = null
        super.onDestroy()
    }

    /** A deleted or damaged file should not stop the music. */
    private class SkipUnplayable(private val player: Player) : Player.Listener {
        override fun onPlayerError(error: PlaybackException) {
            if (!player.hasNextMediaItem() || player.repeatMode == Player.REPEAT_MODE_ONE) return
            player.seekToNextMediaItem()
            player.prepare()
        }
    }

    /** ExoPlayer's own order can put the current song last, which would end the queue early. */
    private class ShuffleFromCurrent(private val player: ExoPlayer) : Player.Listener {
        override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
            if (shuffleModeEnabled) {
                player.setPlayOrder(shuffledFrom(player.currentMediaItemIndex, player.mediaItemCount))
            }
        }
    }

    private inner class SessionCallback(private val player: ExoPlayer) : MediaSession.Callback {
        /** Only AIRPLAY itself may rearrange the queue. */
        override fun onConnect(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
        ): MediaSession.ConnectionResult {
            if (controller.packageName != packageName) return super.onConnect(session, controller)
            val commands = MediaSession.ConnectionResult.DEFAULT_SESSION_COMMANDS.buildUpon()
                .add(QueueCommands.MOVE).add(QueueCommands.PLAY_NEXT).build()
            return MediaSession.ConnectionResult.AcceptedResultBuilder(session)
                .setAvailableSessionCommands(commands).build()
        }

        override fun onCustomCommand(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
            customCommand: SessionCommand,
            args: Bundle,
        ): ListenableFuture<SessionResult> {
            val done = when (customCommand) {
                QueueCommands.MOVE -> move(args.getInt(QueueCommands.FROM), args.getInt(QueueCommands.TO))
                QueueCommands.PLAY_NEXT -> args.getBundle(QueueCommands.ITEM)
                    ?.let { resolve(MediaItem.fromBundle(it)) }?.let(::playNext) ?: false
                else -> return super.onCustomCommand(session, controller, customCommand, args)
            }
            return Futures.immediateFuture(
                SessionResult(if (done) SessionResult.RESULT_SUCCESS else SessionError.ERROR_BAD_VALUE),
            )
        }

        /** [from] and [to] are places in the play order. */
        private fun move(from: Int, to: Int): Boolean {
            val places = 0 until player.mediaItemCount
            if (from !in places || to !in places) return false
            if (player.shuffleModeEnabled) {
                player.setPlayOrder(player.currentTimeline.playOrder(shuffle = true).moved(from, to))
            } else {
                player.moveMediaItem(from, to)
            }
            return true
        }

        private fun playNext(item: MediaItem): Boolean {
            if (player.shuffleModeEnabled) {
                val order = player.currentTimeline.playOrder(shuffle = true)
                player.addMediaItem(item)
                val place = order.indexOf(player.currentMediaItemIndex) + 1
                player.setPlayOrder(order.take(place) + order.size + order.drop(place))
            } else {
                player.addMediaItem(player.currentMediaItemIndex + 1, item)
            }
            return true
        }

        override fun onAddMediaItems(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
            mediaItems: List<MediaItem>,
        ): ListenableFuture<List<MediaItem>> = Futures.immediateFuture(mediaItems.mapNotNull(::resolve))

        /** Accepts only ids from Android's media library, so no other app can make it open a file. */
        private fun resolve(item: MediaItem): MediaItem? =
            item.mediaId.toLongOrNull()?.let { item.buildUpon().setUri(songUri(it)).build() }
    }
}

@OptIn(UnstableApi::class)
private fun ExoPlayer.setPlayOrder(order: List<Int>) =
    setShuffleOrder(ShuffleOrder.DefaultShuffleOrder(order.toIntArray(), Random.nextLong()))

/** Queue changes that have to respect the shuffled order, which only the service can set. */
internal object QueueCommands {
    const val FROM = "from"
    const val TO = "to"
    const val ITEM = "item"
    val MOVE = SessionCommand("app.airplay.MOVE", Bundle.EMPTY)
    val PLAY_NEXT = SessionCommand("app.airplay.PLAY_NEXT", Bundle.EMPTY)
}

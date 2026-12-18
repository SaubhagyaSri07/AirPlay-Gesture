package app.airplay.media

import android.content.Context
import android.media.AudioManager
import android.media.MediaMetadata
import android.media.VolumeProvider
import android.media.session.MediaController
import android.media.session.MediaController.PlaybackInfo
import android.os.SystemClock
import android.util.Log
import android.view.KeyEvent
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

enum class MediaCommand { PLAY_PAUSE, NEXT, PREVIOUS, VOLUME_UP, VOLUME_DOWN, MUTE, NONE }

enum class CommandOutcome {
    /** Handed to Android, which chose the receiver, so there is no way to check it. */
    SENT,
    /** The app reacted, or Android changed the volume. */
    DONE,
    IGNORED,
    /** The app says it does not accept this command at the moment. */
    UNSUPPORTED,
    /** The app was told, but nothing changed. */
    NO_RESPONSE,
    /** The chosen app has no media session. */
    APP_NOT_ACTIVE,
    /** Android refused, for example while Do Not Disturb protects the volume. */
    FAILED,
}

internal fun MediaCommand.keyCode(): Int? = when (this) {
    MediaCommand.PLAY_PAUSE -> KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE
    MediaCommand.NEXT -> KeyEvent.KEYCODE_MEDIA_NEXT
    MediaCommand.PREVIOUS -> KeyEvent.KEYCODE_MEDIA_PREVIOUS
    else -> null
}

/** [appName] is null when Android chose the receiver. */
data class CommandResult(val outcome: CommandOutcome, val appName: String? = null)

/**
 * With notification access, controls the chosen app through its media session.
 * Without it, sends media keys the way a headset button does, and Android picks the app.
 */
class MediaCommander(context: Context, private val sessions: MediaSessions) {
    private val audio = context.getSystemService(AudioManager::class.java)

    /** One command at a time, so each reaction is matched to its own command. */
    private val turn = Mutex()
    private val knownRoutes = mutableMapOf<String, Route>()

    val isMusicActive get() = audio.isMusicActive

    /** [pinned] is the package the user chose, or null to follow whatever is playing. */
    suspend fun execute(command: MediaCommand, pinned: String? = null): CommandResult = turn.withLock {
        perform(command, pinned)
    }

    private suspend fun perform(command: MediaCommand, pinned: String?): CommandResult {
        if (command == MediaCommand.NONE) return CommandResult(CommandOutcome.IGNORED)
        val active = sessions.active()
        val chosen = active?.let { list ->
            chooseSession(list.map { it.info }, pinned)?.let { info -> list.first { it.info === info } }
        }
        val key = command.keyCode() ?: return adjustVolume(command, chosen)
        return when {
            chosen != null -> control(command, chosen)
            // Never send the command to an app the user did not choose.
            active != null && pinned != null ->
                CommandResult(CommandOutcome.APP_NOT_ACTIVE, sessions.appName(pinned))
            else -> {
                keyEvents(key).forEach(audio::dispatchMediaKeyEvent)
                CommandResult(CommandOutcome.SENT)
            }
        }
    }

    /**
     * Apps accept commands through different doors. Apple Music, for example, ignores transport
     * controls from other apps but obeys headset keys. So each route is tried until the app
     * reacts, and the one that worked is used from then on.
     */
    private suspend fun control(command: MediaCommand, session: ActiveSession): CommandResult {
        val name = session.info.appName
        if (session.info.supported?.contains(command) == false) {
            return CommandResult(CommandOutcome.UNSUPPORTED, name)
        }
        val packageName = session.info.packageName
        val routes = knownRoutes[packageName]?.let(::listOf) ?: Route.entries
        for (route in routes) {
            val before = snapshot(session.controller)
            if (!send(route, command, session)) continue
            if (awaitReaction(command, before, session.controller)) {
                Log.i(TAG, "$packageName: $command worked by $route")
                knownRoutes[packageName] = route
                return CommandResult(CommandOutcome.DONE, name)
            }
            Log.i(TAG, "$packageName: no reaction to $command by $route")
        }
        knownRoutes.remove(packageName) // Try every route again next time.
        return CommandResult(CommandOutcome.NO_RESPONSE, name)
    }

    /** False if [route] cannot be used for this session. */
    private fun send(route: Route, command: MediaCommand, session: ActiveSession): Boolean {
        val playing = isPlaying(session.controller.playbackState?.state)
        // Separate play and pause keys: sending one twice does no harm, unlike a toggle.
        val key = when (command) {
            MediaCommand.NEXT -> KeyEvent.KEYCODE_MEDIA_NEXT
            MediaCommand.PREVIOUS -> KeyEvent.KEYCODE_MEDIA_PREVIOUS
            else -> if (playing) KeyEvent.KEYCODE_MEDIA_PAUSE else KeyEvent.KEYCODE_MEDIA_PLAY
        }
        when (route) {
            Route.SESSION_KEY -> keyEvents(key).forEach(session.controller::dispatchMediaButtonEvent)
            Route.SYSTEM_KEY -> {
                if (!sessions.receivesSystemKeys(session.info.packageName)) return false
                keyEvents(key).forEach(audio::dispatchMediaKeyEvent)
            }
            Route.TRANSPORT -> with(session.controller.transportControls) {
                when (command) {
                    MediaCommand.NEXT -> skipToNext()
                    MediaCommand.PREVIOUS -> skipToPrevious()
                    else -> if (playing) pause() else play()
                }
            }
        }
        return true
    }

    private suspend fun awaitReaction(
        command: MediaCommand,
        before: PlaybackSnapshot,
        controller: MediaController,
    ): Boolean {
        repeat(REACTION_MS / POLL_MS) {
            delay(POLL_MS.toLong())
            if (reacted(command, before, snapshot(controller))) return true
        }
        return false
    }

    private fun snapshot(controller: MediaController): PlaybackSnapshot {
        val state = controller.playbackState
        val now = SystemClock.elapsedRealtime()
        val playing = isPlaying(state?.state)
        val moved = if (playing && state != null) {
            ((now - state.lastPositionUpdateTime) * state.playbackSpeed).toLong()
        } else {
            0
        }
        val metadata = controller.metadata
        return PlaybackSnapshot(
            playing = playing,
            song = metadata?.getString(MediaMetadata.METADATA_KEY_MEDIA_ID) to
                metadata?.getText(MediaMetadata.METADATA_KEY_TITLE)?.toString(),
            positionMs = (state?.position ?: 0) + moved,
            atMs = now,
        )
    }

    private fun adjustVolume(command: MediaCommand, session: ActiveSession?): CommandResult {
        val direction = when (command) {
            MediaCommand.VOLUME_UP -> AudioManager.ADJUST_RAISE
            MediaCommand.VOLUME_DOWN -> AudioManager.ADJUST_LOWER
            else -> AudioManager.ADJUST_TOGGLE_MUTE
        }
        // Music playing on another device, such as a speaker, has its own volume.
        val playback = session?.controller?.playbackInfo
        if (session != null && playback?.playbackType == PlaybackInfo.PLAYBACK_TYPE_REMOTE) {
            if (playback.volumeControl == VolumeProvider.VOLUME_CONTROL_FIXED) {
                return CommandResult(CommandOutcome.UNSUPPORTED, session.info.appName)
            }
            session.controller.adjustVolume(direction, AudioManager.FLAG_SHOW_UI)
            return CommandResult(CommandOutcome.SENT, session.info.appName)
        }
        return try {
            audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, direction, AudioManager.FLAG_SHOW_UI)
            CommandResult(CommandOutcome.DONE)
        } catch (_: SecurityException) {
            CommandResult(CommandOutcome.FAILED)
        }
    }

    private fun keyEvents(code: Int): List<KeyEvent> {
        val now = SystemClock.uptimeMillis()
        return listOf(KeyEvent.ACTION_DOWN, KeyEvent.ACTION_UP).map { KeyEvent(now, now, it, code, 0) }
    }

    /** In the order they are tried. */
    private enum class Route { SESSION_KEY, SYSTEM_KEY, TRANSPORT }

    private companion object {
        const val TAG = "AirplayMedia"
        const val REACTION_MS = 1_200
        const val POLL_MS = 60
    }
}

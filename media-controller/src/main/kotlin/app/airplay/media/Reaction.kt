package app.airplay.media

import kotlin.math.abs

internal data class PlaybackSnapshot(
    val playing: Boolean,
    val song: Any?,
    val positionMs: Long,
    /** Elapsed-realtime clock. */
    val atMs: Long,
)

/** Whether playback changed the way [command] should change it. */
internal fun reacted(command: MediaCommand, before: PlaybackSnapshot, after: PlaybackSnapshot): Boolean {
    if (command == MediaCommand.PLAY_PAUSE) return before.playing != after.playing
    if (before.song != after.song) return true
    // Restarting a song that has barely begun looks the same as doing nothing.
    if (command == MediaCommand.PREVIOUS && before.positionMs < JUMP_MS) return true
    val expected = before.positionMs + if (before.playing) after.atMs - before.atMs else 0
    return abs(after.positionMs - expected) > JUMP_MS
}

private const val JUMP_MS = 2_000L

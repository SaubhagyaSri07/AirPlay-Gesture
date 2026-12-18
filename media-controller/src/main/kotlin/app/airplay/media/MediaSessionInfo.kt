package app.airplay.media

import android.graphics.Bitmap
import android.media.session.PlaybackState

/** What one app is playing right now. */
data class MediaSessionInfo(
    val packageName: String,
    val appName: String,
    val playing: Boolean,
    val title: String? = null,
    val artist: String? = null,
    val artwork: Bitmap? = null,
    val durationMs: Long? = null,
    /** Position when it was last reported, at [positionAtMs] on the elapsed-realtime clock. */
    val positionMs: Long = 0,
    val positionAtMs: Long = 0,
    val speed: Float = 1f,
    /** Transport commands the app accepts, or null if it does not say. */
    val supported: Set<MediaCommand>? = null,
) {
    /**
     * False for a player that is merely open with nothing loaded, such as AIRPLAY's own.
     * Commands must not go there instead of to a paused song in another app.
     */
    val hasContent get() = playing || title != null

    fun positionNow(elapsedRealtimeMs: Long): Long {
        val moved = if (playing) ((elapsedRealtimeMs - positionAtMs) * speed).toLong() else 0
        return (positionMs + moved).coerceIn(0, durationMs ?: Long.MAX_VALUE)
    }
}

/**
 * The session gestures should control: the [pinned] app if there is one, otherwise whatever is
 * playing, otherwise the first in [sessions], which Android sorts by priority.
 */
fun chooseSession(sessions: List<MediaSessionInfo>, pinned: String?): MediaSessionInfo? {
    val candidates = if (pinned == null) sessions else sessions.filter { it.packageName == pinned }
    return candidates.firstOrNull { it.playing } ?: candidates.firstOrNull()
}

internal fun isPlaying(state: Int?) = when (state) {
    PlaybackState.STATE_PLAYING, PlaybackState.STATE_BUFFERING,
    PlaybackState.STATE_FAST_FORWARDING, PlaybackState.STATE_REWINDING,
    PlaybackState.STATE_SKIPPING_TO_NEXT, PlaybackState.STATE_SKIPPING_TO_PREVIOUS,
    PlaybackState.STATE_SKIPPING_TO_QUEUE_ITEM,
    -> true
    else -> false
}

/** Reads the actions an app declares. Zero means it declared nothing, not that it accepts nothing. */
internal fun supportedCommands(actions: Long, playing: Boolean): Set<MediaCommand>? {
    if (actions == 0L) return null
    val toggle = PlaybackState.ACTION_PLAY_PAUSE or
        if (playing) PlaybackState.ACTION_PAUSE else PlaybackState.ACTION_PLAY
    return buildSet {
        if (actions and toggle != 0L) add(MediaCommand.PLAY_PAUSE)
        if (actions and PlaybackState.ACTION_SKIP_TO_NEXT != 0L) add(MediaCommand.NEXT)
        if (actions and PlaybackState.ACTION_SKIP_TO_PREVIOUS != 0L) add(MediaCommand.PREVIOUS)
    }
}

package app.airplay.media

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Build
import android.os.Handler
import android.os.Looper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.flowOn

/** Null [sessions] means the user has not granted notification access. */
data class MediaSessionsState(val sessions: List<MediaSessionInfo>?) {
    val hasAccess get() = sessions != null
}

internal class ActiveSession(val controller: MediaController, val info: MediaSessionInfo)

/** Finds the media sessions of other apps. */
class MediaSessions(private val context: Context) {
    private val manager = context.getSystemService(MediaSessionManager::class.java)
    private val appNames = mutableMapOf<String, String>()

    val accessComponent = ComponentName(context, MediaAccessService::class.java)

    fun state() = MediaSessionsState(active()?.map { it.info })

    /** Live updates while collected. Emits once and completes when access is missing. */
    fun observe(): Flow<MediaSessionsState> = callbackFlow {
        val handler = Handler(Looper.getMainLooper())
        var controllers = emptyList<MediaController>()

        val callback = object : MediaController.Callback() {
            override fun onPlaybackStateChanged(state: PlaybackState?) { trySend(state()) }
            override fun onMetadataChanged(metadata: MediaMetadata?) { trySend(state()) }
        }
        val sessionsChanged = MediaSessionManager.OnActiveSessionsChangedListener { latest ->
            controllers.forEach { it.unregisterCallback(callback) }
            controllers = latest.orEmpty()
            controllers.forEach { it.registerCallback(callback, handler) }
            trySend(state())
        }
        val initial = controllers()
        if (initial == null) {
            trySend(MediaSessionsState(null))
            close()
        } else {
            manager.addOnActiveSessionsChangedListener(sessionsChanged, accessComponent, handler)
            sessionsChanged.onActiveSessionsChanged(initial)
        }
        awaitClose {
            manager.removeOnActiveSessionsChangedListener(sessionsChanged)
            controllers.forEach { it.unregisterCallback(callback) }
        }
    }.conflate().flowOn(Dispatchers.Main.immediate)

    /**
     * Whether a headset key would reach [packageName]. Without Android 13's way to ask,
     * only a lone session is certain.
     */
    internal fun receivesSystemKeys(packageName: String): Boolean = try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            manager.mediaKeyEventSessionPackageName == packageName
        } else {
            controllers()?.singleOrNull()?.packageName == packageName
        }
    } catch (_: SecurityException) {
        false
    }

    internal fun active(): List<ActiveSession>? =
        controllers()?.map { ActiveSession(it, describe(it)) }?.filter { it.info.hasContent }

    private fun controllers(): List<MediaController>? = try {
        manager.getActiveSessions(accessComponent)
    } catch (_: SecurityException) {
        null
    }

    fun appName(packageName: String): String = synchronized(appNames) {
        appNames.getOrPut(packageName) {
            try {
                val packages = context.packageManager
                packages.getApplicationLabel(packages.getApplicationInfo(packageName, 0)).toString()
            } catch (_: PackageManager.NameNotFoundException) {
                packageName
            }
        }
    }

    private fun describe(controller: MediaController): MediaSessionInfo {
        val metadata = controller.metadata
        val state = controller.playbackState
        val playing = isPlaying(state?.state)
        fun text(vararg keys: String) =
            keys.firstNotNullOfOrNull { metadata?.getText(it)?.toString()?.takeIf(String::isNotBlank) }
        return MediaSessionInfo(
            packageName = controller.packageName,
            appName = appName(controller.packageName),
            playing = playing,
            title = text(MediaMetadata.METADATA_KEY_TITLE, MediaMetadata.METADATA_KEY_DISPLAY_TITLE),
            artist = text(
                MediaMetadata.METADATA_KEY_ARTIST,
                MediaMetadata.METADATA_KEY_ALBUM_ARTIST,
                MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE,
            ),
            artwork = listOf(
                MediaMetadata.METADATA_KEY_ALBUM_ART,
                MediaMetadata.METADATA_KEY_ART,
                MediaMetadata.METADATA_KEY_DISPLAY_ICON,
            ).firstNotNullOfOrNull { metadata?.getBitmap(it) },
            durationMs = metadata?.getLong(MediaMetadata.METADATA_KEY_DURATION)?.takeIf { it > 0 },
            positionMs = state?.position?.coerceAtLeast(0) ?: 0,
            positionAtMs = state?.lastPositionUpdateTime ?: 0,
            speed = state?.playbackSpeed ?: 1f,
            supported = state?.let { supportedCommands(it.actions, playing) },
        )
    }
}

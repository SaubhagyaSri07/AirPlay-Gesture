package app.airplay.music

import android.content.Context
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore.Audio.Media
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map

/** Reads the songs Android has already indexed, including the tags inside the files. */
class SongScanner(private val context: Context) {

    /** All songs, again whenever files are added or removed. Needs permission to read audio. */
    fun songs(): Flow<List<Song>> = callbackFlow {
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) { trySend(Unit) }
        }
        context.contentResolver.registerContentObserver(Media.EXTERNAL_CONTENT_URI, true, observer)
        trySend(Unit)
        awaitClose { context.contentResolver.unregisterContentObserver(observer) }
    }.conflate().map {
        // Copying an album causes a burst of changes; while this runs they collapse into one.
        query().also { delay(300) }
    }.flowOn(Dispatchers.IO)

    internal fun query(): List<Song> {
        val columns = arrayOf(
            Media._ID, Media.TITLE, Media.ARTIST, Media.ALBUM, Media.ALBUM_ID, Media.TRACK, Media.DURATION,
        )
        val cursor = context.contentResolver.query(
            Media.EXTERNAL_CONTENT_URI, columns, "${Media.IS_MUSIC} != 0", null, "${Media.TITLE} COLLATE NOCASE",
        ) ?: return emptyList()
        return cursor.use {
            buildList {
                while (it.moveToNext()) {
                    add(
                        Song(
                            id = it.getLong(0),
                            title = it.getString(1).known("Unknown song"),
                            artist = it.getString(2).known("Unknown artist"),
                            album = it.getString(3).known("Unknown album"),
                            albumId = it.getLong(4),
                            track = it.getInt(5),
                            durationMs = it.getLong(6),
                        ),
                    )
                }
            }
        }
    }

    /** Android writes "<unknown>" when a file has no tag. */
    private fun String?.known(fallback: String) =
        if (isNullOrBlank() || this == "<unknown>") fallback else this
}

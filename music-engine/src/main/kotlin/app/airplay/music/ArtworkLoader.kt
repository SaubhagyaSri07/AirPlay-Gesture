package app.airplay.music

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.os.Build
import android.util.LruCache
import android.util.Size
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Loads the artwork stored with a song, keeping recent covers in memory. */
class ArtworkLoader(private val context: Context) {
    private class Cover(val bitmap: Bitmap?)

    private val cache = object : LruCache<Pair<Long, Int>, Cover>(24 * 1024) {
        override fun sizeOf(key: Pair<Long, Int>, value: Cover) = (value.bitmap?.byteCount ?: 0) / 1024 + 1
    }

    fun cached(songId: Long, sizePx: Int): Bitmap? = cache[songId to sizePx]?.bitmap

    suspend fun load(songId: Long, sizePx: Int): Bitmap? {
        cache[songId to sizePx]?.let { return it.bitmap }
        return withContext(Dispatchers.IO) { read(songId, sizePx) }.also { cache.put(songId to sizePx, Cover(it)) }
    }

    private fun read(songId: Long, sizePx: Int): Bitmap? = try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            context.contentResolver.loadThumbnail(songUri(songId), Size(sizePx, sizePx), null)
        } else {
            embedded(songId, sizePx)
        }
    } catch (_: IOException) {
        null // The file has no artwork, or is gone.
    } catch (_: RuntimeException) {
        null // Thrown by MediaMetadataRetriever for damaged files.
    }

    private fun embedded(songId: Long, sizePx: Int): Bitmap? {
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, songUri(songId))
            val bytes = retriever.embeddedPicture ?: return null
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            val options = BitmapFactory.Options().apply {
                inSampleSize = maxOf(1, minOf(bounds.outWidth, bounds.outHeight) / sizePx)
            }
            return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
        } finally {
            retriever.release()
        }
    }
}

package app.airplay.music

import android.content.Context
import android.content.IntentSender
import android.os.Build
import android.provider.MediaStore
import androidx.annotation.ChecksSdkIntAtLeast
import androidx.annotation.RequiresApi

/** Deletes music files through Android's own confirmation, which names the app and the file. */
object SongDeletion {
    @get:ChecksSdkIntAtLeast(api = Build.VERSION_CODES.R)
    val supported get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R

    @RequiresApi(Build.VERSION_CODES.R)
    fun request(context: Context, songId: Long): IntentSender =
        MediaStore.createDeleteRequest(context.contentResolver, listOf(songUri(songId))).intentSender
}

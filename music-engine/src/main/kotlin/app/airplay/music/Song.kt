package app.airplay.music

import android.content.ContentUris
import android.net.Uri
import android.provider.MediaStore

data class Song(
    /** Android's media library id. */
    val id: Long,
    val title: String,
    val artist: String,
    val album: String,
    val albumId: Long,
    val track: Int,
    val durationMs: Long,
)

data class Album(val id: Long, val title: String, val artist: String, val songs: List<Song>)

data class Artist(val name: String, val songs: List<Song>)

internal fun songUri(id: Long): Uri =
    ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id)

fun List<Song>.albums(): List<Album> = groupBy { it.albumId }.map { (id, songs) ->
    Album(
        id = id,
        title = songs.first().album,
        artist = songs.map { it.artist }.distinct().singleOrNull() ?: "Various artists",
        songs = songs.sortedWith(compareBy({ it.track }, { it.title.lowercase() })),
    )
}.sortedBy { it.title.lowercase() }

fun List<Song>.artists(): List<Artist> = groupBy { it.artist }
    .map { (name, songs) -> Artist(name, songs.sortedWith(compareBy({ it.album.lowercase() }, { it.track }))) }
    .sortedBy { it.name.lowercase() }

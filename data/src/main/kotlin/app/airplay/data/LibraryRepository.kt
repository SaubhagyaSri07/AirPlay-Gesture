package app.airplay.data

import android.content.Context
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

data class Playlist(val id: Long, val name: String, val songIds: List<Long>)

/** Playlists and favourites. The songs themselves stay in Android's media library. */
class LibraryRepository internal constructor(private val dao: LibraryDao) {
    constructor(context: Context) : this(LibraryDatabase.open(context).library())

    val playlists: Flow<List<Playlist>> = combine(dao.playlists(), dao.playlistSongs()) { playlists, songs ->
        val byPlaylist = songs.groupBy({ it.playlistId }, { it.songId })
        playlists.map { Playlist(it.id, it.name, byPlaylist[it.id].orEmpty()) }
    }

    /** Most recent first. */
    val favourites: Flow<List<Long>> = dao.favourites()

    suspend fun createPlaylist(name: String): Long = dao.insert(PlaylistRow(name = name))
    suspend fun renamePlaylist(id: Long, name: String) = dao.rename(id, name)
    suspend fun deletePlaylist(id: Long) = dao.deletePlaylist(id)
    suspend fun addToPlaylist(playlistId: Long, songId: Long) = dao.addToPlaylist(playlistId, songId)
    suspend fun removeFromPlaylist(playlistId: Long, songId: Long) = dao.removeFromPlaylist(playlistId, songId)

    /** Call after the song's file was deleted. */
    suspend fun forget(songId: Long) = dao.forget(songId)

    suspend fun setFavourite(songId: Long, favourite: Boolean) =
        if (favourite) dao.insert(FavouriteRow(songId, System.currentTimeMillis())) else dao.removeFavourite(songId)
}

package app.airplay

import android.Manifest
import android.app.Application
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.airplay.data.LibraryRepository
import app.airplay.music.Album
import app.airplay.music.Artist
import app.airplay.music.ArtworkLoader
import app.airplay.music.PlayerConnection
import app.airplay.music.Song
import app.airplay.music.SongScanner
import app.airplay.music.albums
import app.airplay.music.artists
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class Library(
    val songs: List<Song>,
    val albums: List<Album>,
    val artists: List<Artist>,
) {
    private val byId = songs.associateBy { it.id }

    /** Skips songs whose files have been deleted. */
    fun find(ids: List<Long>) = ids.mapNotNull(byId::get)
}

class LibraryViewModel(application: Application) : AndroidViewModel(application) {
    private val store: LibraryRepository = (application as AirplayApp).library
    val player = PlayerConnection(application)
    val artwork = ArtworkLoader(application)

    private val allowed = MutableStateFlow(canRead())
    val hasPermission = allowed.asStateFlow()

    /** Null until the first scan finishes. */
    @OptIn(ExperimentalCoroutinesApi::class)
    val library = allowed
        .flatMapLatest { if (it) SongScanner(application).songs() else emptyFlow() }
        .map { Library(it, it.albums(), it.artists()) }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val playlists = store.playlists.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val favourites = store.favourites.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun checkPermission() {
        allowed.value = canRead()
    }

    fun setFavourite(songId: Long, on: Boolean) = edit { setFavourite(songId, on) }
    fun addToPlaylist(playlistId: Long, songId: Long) = edit { addToPlaylist(playlistId, songId) }
    fun removeFromPlaylist(playlistId: Long, songId: Long) = edit { removeFromPlaylist(playlistId, songId) }
    fun renamePlaylist(id: Long, name: String) = edit { renamePlaylist(id, name.trim()) }
    fun deletePlaylist(id: Long) = edit { deletePlaylist(id) }
    fun createPlaylist(name: String, firstSong: Long?) = edit {
        val id = createPlaylist(name.trim())
        if (firstSong != null) addToPlaylist(id, firstSong)
    }

    /** Call once Android has deleted the file. */
    fun onDeleted(songId: Long) {
        player.removeFromQueue(songId)
        edit { forget(songId) }
    }

    private fun edit(change: suspend LibraryRepository.() -> Unit) {
        viewModelScope.launch { store.change() }
    }

    private fun canRead() =
        ContextCompat.checkSelfPermission(getApplication(), AUDIO_PERMISSION) == PackageManager.PERMISSION_GRANTED

    override fun onCleared() = player.release()

    companion object {
        val AUDIO_PERMISSION = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_AUDIO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }
    }
}

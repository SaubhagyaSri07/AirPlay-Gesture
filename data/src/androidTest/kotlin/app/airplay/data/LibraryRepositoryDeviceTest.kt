package app.airplay.data

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LibraryRepositoryDeviceTest {
    private val database = LibraryDatabase.inMemory(InstrumentationRegistry.getInstrumentation().targetContext)
    private val library = LibraryRepository(database.library())

    @After fun close() = database.close()

    @Test fun playlistKeepsOrderAndIgnoresDuplicates(): Unit = runBlocking {
        val id = library.createPlaylist("Road trip")
        listOf(30L, 10L, 20L, 10L).forEach { library.addToPlaylist(id, it) }
        assertEquals(listOf(Playlist(id, "Road trip", listOf(30, 10, 20))), library.playlists.first())
        library.removeFromPlaylist(id, 10)
        library.addToPlaylist(id, 10)
        assertEquals(listOf(30L, 20L, 10L), library.playlists.first().single().songIds)
    }

    @Test fun renameAndDeletePlaylist(): Unit = runBlocking {
        val first = library.createPlaylist("b")
        val second = library.createPlaylist("A")
        library.addToPlaylist(first, 1)
        library.renamePlaylist(second, "c")
        assertEquals(listOf("b", "c"), library.playlists.first().map { it.name })
        library.deletePlaylist(first)
        assertEquals(listOf(second), library.playlists.first().map { it.id })
        assertTrue(database.library().playlistSongs().first().isEmpty())
    }

    @Test fun aDeletedSongLeavesPlaylistsAndFavourites(): Unit = runBlocking {
        val id = library.createPlaylist("Mix")
        library.addToPlaylist(id, 1)
        library.addToPlaylist(id, 2)
        library.setFavourite(1, true)
        library.forget(1)
        assertEquals(listOf(2L), library.playlists.first().single().songIds)
        assertTrue(library.favourites.first().isEmpty())
    }

    @Test fun favouritesAreNewestFirst(): Unit = runBlocking {
        library.setFavourite(1, true)
        delay(5)
        library.setFavourite(2, true)
        assertEquals(listOf(2L, 1L), library.favourites.first())
        library.setFavourite(2, false)
        assertEquals(listOf(1L), library.favourites.first())
    }
}

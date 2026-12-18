package app.airplay.music

import org.junit.Assert.assertEquals
import org.junit.Test

class LibraryGroupingTest {
    private fun song(id: Long, title: String, artist: String, album: String, albumId: Long, track: Int = 0) =
        Song(id, title, artist, album, albumId, track, 1_000)

    @Test fun `albums are sorted by name and songs by track`() {
        val albums = listOf(
            song(1, "Second", "Ana", "zebra", 1, 2),
            song(2, "First", "Ana", "zebra", 1, 1),
            song(3, "Solo", "Ben", "Apple", 2),
        ).albums()
        assertEquals(listOf("Apple", "zebra"), albums.map { it.title })
        assertEquals(listOf("First", "Second"), albums[1].songs.map { it.title })
    }

    @Test fun `albums with the same name stay separate`() =
        assertEquals(2, listOf(song(1, "a", "x", "Hits", 1), song(2, "b", "y", "Hits", 2)).albums().size)

    @Test fun `an album with several artists says so`() =
        assertEquals("Various artists", listOf(song(1, "a", "x", "Mix", 1), song(2, "b", "y", "Mix", 1)).albums().single().artist)

    @Test fun `artists collect songs from all their albums`() {
        val artists = listOf(song(1, "a", "x", "B", 1), song(2, "b", "x", "A", 2), song(3, "c", "W", "C", 3)).artists()
        assertEquals(listOf("W", "x"), artists.map { it.name })
        assertEquals(listOf("A", "B"), artists[1].songs.map { it.album })
    }
}

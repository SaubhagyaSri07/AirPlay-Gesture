package app.airplay.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "playlists")
internal data class PlaylistRow(@PrimaryKey(autoGenerate = true) val id: Long = 0, val name: String)

@Entity(
    tableName = "playlist_songs",
    primaryKeys = ["playlistId", "songId"],
    foreignKeys = [
        ForeignKey(
            entity = PlaylistRow::class,
            parentColumns = ["id"],
            childColumns = ["playlistId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
internal data class PlaylistSongRow(val playlistId: Long, val songId: Long, val position: Int)

@Entity(tableName = "favourites")
internal data class FavouriteRow(@PrimaryKey val songId: Long, val addedAt: Long)

@Dao
internal abstract class LibraryDao {
    @Query("SELECT * FROM playlists ORDER BY name COLLATE NOCASE")
    abstract fun playlists(): Flow<List<PlaylistRow>>

    @Query("SELECT * FROM playlist_songs ORDER BY position")
    abstract fun playlistSongs(): Flow<List<PlaylistSongRow>>

    @Query("SELECT songId FROM favourites ORDER BY addedAt DESC")
    abstract fun favourites(): Flow<List<Long>>

    @Insert
    abstract suspend fun insert(playlist: PlaylistRow): Long

    @Query("UPDATE playlists SET name = :name WHERE id = :id")
    abstract suspend fun rename(id: Long, name: String)

    @Query("DELETE FROM playlists WHERE id = :id")
    abstract suspend fun deletePlaylist(id: Long)

    @Query("SELECT COALESCE(MAX(position), -1) + 1 FROM playlist_songs WHERE playlistId = :playlistId")
    protected abstract suspend fun nextPosition(playlistId: Long): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    protected abstract suspend fun insert(song: PlaylistSongRow)

    @Transaction
    open suspend fun addToPlaylist(playlistId: Long, songId: Long) =
        insert(PlaylistSongRow(playlistId, songId, nextPosition(playlistId)))

    @Query("DELETE FROM playlist_songs WHERE playlistId = :playlistId AND songId = :songId")
    abstract suspend fun removeFromPlaylist(playlistId: Long, songId: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun insert(favourite: FavouriteRow)

    @Query("DELETE FROM favourites WHERE songId = :songId")
    abstract suspend fun removeFavourite(songId: Long)

    @Query("DELETE FROM playlist_songs WHERE songId = :songId")
    protected abstract suspend fun removeFromAllPlaylists(songId: Long)

    @Transaction
    open suspend fun forget(songId: Long) {
        removeFromAllPlaylists(songId)
        removeFavourite(songId)
    }
}

@Database(entities = [PlaylistRow::class, PlaylistSongRow::class, FavouriteRow::class], version = 1)
internal abstract class LibraryDatabase : RoomDatabase() {
    abstract fun library(): LibraryDao

    companion object {
        fun open(context: Context) =
            Room.databaseBuilder(context, LibraryDatabase::class.java, "library.db").build()

        fun inMemory(context: Context) =
            Room.inMemoryDatabaseBuilder(context, LibraryDatabase::class.java).build()
    }
}

package app.airplay.ui

import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.airplay.Library
import app.airplay.LibraryViewModel
import app.airplay.coreui.AddColor
import app.airplay.coreui.DeleteColor
import app.airplay.coreui.R
import app.airplay.coreui.SwipeAction
import app.airplay.coreui.SwipeRow
import app.airplay.data.Playlist
import app.airplay.music.Song
import app.airplay.music.SongDeletion

private enum class Shelf(val label: String) {
    SONGS("Songs"), ALBUMS("Albums"), ARTISTS("Artists"), PLAYLISTS("Playlists")
}

/** Key of the favourites page, which sits among the playlists. Playlist ids are numbers. */
private const val FAVOURITES = "favourites"

private class SongPage(
    val title: String,
    val subtitle: String,
    val songs: List<Song>,
    val playlist: Playlist? = null,
)

/** What a song list lets you do with a song, by swiping or from its menu. */
private class SongActions(
    val openRow: Long?,
    val setOpenRow: (Long?) -> Unit,
    val addToPlaylist: (Song) -> Unit,
    /** Null where Android cannot delete files for an app. */
    val deleteFile: ((Song) -> Unit)?,
    /** Set in playlists and favourites, where the trash button must not touch the file. */
    val removeFromHere: ((Song) -> Unit)? = null,
    val inPlaylist: Boolean = false,
)

@Composable
fun LibraryScreen(model: LibraryViewModel, modifier: Modifier = Modifier) {
    val allowed by model.hasPermission.collectAsStateWithLifecycle()
    if (allowed) Shelves(model, modifier) else AudioPermission(model, modifier)
}

@Composable
private fun AudioPermission(model: LibraryViewModel, modifier: Modifier) {
    val context = LocalContext.current
    var refused by rememberSaveable { mutableStateOf(false) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        refused = !it
        model.checkPermission()
    }
    Column(
        modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text("Library", style = MaterialTheme.typography.headlineMedium)
        Text(
            "To play the music stored on this phone, AIRPLAY needs to read your audio files. They never leave the phone.",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Button(onClick = { ask.launch(LibraryViewModel.AUDIO_PERMISSION) }) { Text("Allow music access") }
        if (refused) {
            Text(
                "Access was not given. If Android no longer asks, allow Music and audio under Permissions in the app info.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            TextButton(onClick = { context.openAppInfo() }) { Text("Open app info") }
        }
    }
}

@Composable
private fun Shelves(model: LibraryViewModel, modifier: Modifier) {
    val loaded by model.library.collectAsStateWithLifecycle()
    val playlists by model.playlists.collectAsStateWithLifecycle()
    val favourites by model.favourites.collectAsStateWithLifecycle()
    var shelf by rememberSaveable { mutableStateOf(Shelf.SONGS) }
    /** Album id, artist name or playlist id of the open detail page. */
    var open by rememberSaveable { mutableStateOf<String?>(null) }
    var naming by remember { mutableStateOf(false) }
    var openRow by remember { mutableStateOf<Long?>(null) }
    var choosing by remember { mutableStateOf<Song?>(null) }
    BackHandler(open != null) { open = null }

    val list = rememberLazyListState()
    LaunchedEffect(list.isScrollInProgress, shelf, open) { openRow = null }

    val context = LocalContext.current
    var deleting by rememberSaveable { mutableStateOf<Long?>(null) }
    val confirmDelete = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) {
        if (it.resultCode == Activity.RESULT_OK) deleting?.let(model::onDeleted)
        deleting = null
    }
    val deleteFile: ((Song) -> Unit)? = if (SongDeletion.supported) {
        { song ->
            deleting = song.id
            confirmDelete.launch(IntentSenderRequest.Builder(SongDeletion.request(context, song.id)).build())
        }
    } else {
        null
    }

    val library = loaded
    if (library == null) {
        Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        return
    }
    val playlist = playlists.find { shelf == Shelf.PLAYLISTS && it.id.toString() == open }
    val page: SongPage? = open?.let { key ->
        when (shelf) {
            Shelf.ALBUMS -> library.albums.find { it.id.toString() == key }?.let { SongPage(it.title, it.artist, it.songs) }
            Shelf.ARTISTS -> library.artists.find { it.name == key }?.let { SongPage(it.name, songCount(it.songs.size), it.songs) }
            else -> if (key == FAVOURITES) {
                library.find(favourites).let { SongPage("Favourites", songCount(it.size), it) }
            } else {
                playlist?.let { saved ->
                    library.find(saved.songIds).let { SongPage(saved.name, songCount(it.size), it, saved) }
                }
            }
        }
    }

    val removeFromHere: ((Song) -> Unit)? = when {
        playlist != null -> { song -> model.removeFromPlaylist(playlist.id, song.id) }
        open == FAVOURITES -> { song -> model.setFavourite(song.id, false) }
        else -> null
    }
    val actions = SongActions(openRow, { openRow = it }, { choosing = it }, deleteFile, removeFromHere, playlist != null)

    LazyColumn(modifier.fillMaxSize(), list, contentPadding = PaddingValues(vertical = 24.dp)) {
        if (page != null) {
            item {
                DetailHeader(page.title, page.subtitle, onBack = { open = null }) {
                    if (playlist != null) PlaylistMenu(model, playlist, onDeleted = { open = null })
                }
            }
            songs(
                model, page.songs, actions,
                if (open == FAVOURITES) "No favourites yet. Tap the heart in the player, or use the menu next to a song."
                else "This playlist is empty. Swipe a song left to add it here.",
            )
            return@LazyColumn
        }
        item {
            Text(
                "Library",
                Modifier.padding(horizontal = 20.dp),
                style = MaterialTheme.typography.headlineMedium,
            )
            Row(
                Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Shelf.entries.forEach {
                    FilterChip(it == shelf, onClick = { shelf = it; open = null }, label = { Text(it.label) })
                }
            }
        }
        when (shelf) {
            Shelf.SONGS -> songs(
                model, library.songs, actions,
                "No music found. Copy songs to the Music folder on this phone and they will appear here.",
            )
            Shelf.ALBUMS -> items(library.albums, key = { it.id }) { album ->
                LibraryRow(album.title, "${album.artist}, ${songCount(album.songs.size)}", onClick = { open = album.id.toString() }) {
                    SongArtwork(model.artwork, album.songs.first().id, Modifier.size(52.dp))
                }
            }
            Shelf.ARTISTS -> items(library.artists, key = { it.name }) { artist ->
                LibraryRow(artist.name, songCount(artist.songs.size), onClick = { open = artist.name }) {
                    SongArtwork(model.artwork, artist.songs.first().id, Modifier.size(52.dp), corner = 26.dp)
                }
            }
            Shelf.PLAYLISTS -> {
                item {
                    TextButton(onClick = { naming = true }, Modifier.padding(horizontal = 12.dp)) {
                        Icon(painterResource(R.drawable.ic_add), null)
                        Text("New playlist", Modifier.padding(start = 8.dp))
                    }
                }
                item(key = FAVOURITES) {
                    LibraryRow("Favourites", songCount(library.find(favourites).size), onClick = { open = FAVOURITES }) {
                        Box(
                            Modifier.size(52.dp).clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(painterResource(R.drawable.ic_heart_filled), null, tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
                items(playlists, key = { it.id }) { list ->
                    val found = library.find(list.songIds)
                    LibraryRow(list.name, songCount(found.size), onClick = { open = list.id.toString() }) {
                        SongArtwork(model.artwork, found.firstOrNull()?.id, Modifier.size(52.dp))
                    }
                }
            }
        }
    }
    choosing?.let { PlaylistChooser(model, it, onDismiss = { choosing = null }) }
    if (naming) NameDialog("New playlist", "", onDismiss = { naming = false }) { model.createPlaylist(it, null) }
}

private fun LazyListScope.songs(model: LibraryViewModel, songs: List<Song>, actions: SongActions, ifEmpty: String) {
    if (songs.isEmpty()) {
        item {
            Text(
                ifEmpty,
                Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        return
    }
    item {
        Row(
            Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Button(onClick = { model.player.play(songs, 0) }) { Text("Play all") }
            FilledTonalButton(onClick = { model.player.shuffle(songs) }) { Text("Shuffle") }
        }
    }
    itemsIndexed(songs, key = { _, song -> song.id }) { index, song ->
        SwipeRow(
            open = actions.openRow == song.id,
            onOpenChange = { actions.setOpenRow(if (it) song.id else null) },
            actions = listOfNotNull(
                SwipeAction("Playlist", R.drawable.ic_playlist_add, AddColor) { actions.addToPlaylist(song) },
                actions.removeFromHere?.let { remove ->
                    SwipeAction("Remove", R.drawable.ic_trash, DeleteColor) { remove(song) }
                } ?: actions.deleteFile?.let { delete ->
                    SwipeAction("Delete", R.drawable.ic_trash, DeleteColor) { delete(song) }
                },
            ),
            modifier = Modifier.animateItem(),
        ) { rowModifier ->
            LibraryRow(
                song.title,
                song.artist,
                onClick = { model.player.play(songs, index) },
                modifier = rowModifier,
                trailing = { SongMenu(model, song, actions) },
            ) { SongArtwork(model.artwork, song.id, Modifier.size(52.dp)) }
        }
    }
}

@Composable
private fun DetailHeader(title: String, subtitle: String, onBack: () -> Unit, action: @Composable () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack) { Icon(painterResource(R.drawable.ic_back), "Back") }
        Column(Modifier.weight(1f).padding(start = 4.dp)) {
            Text(title, style = MaterialTheme.typography.titleLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        action()
    }
}

@Composable
private fun LibraryRow(
    title: String,
    detail: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    trailing: @Composable () -> Unit = {},
    leading: @Composable () -> Unit,
) {
    Row(
        modifier.fillMaxWidth().clickable(onClick = onClick).padding(start = 20.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        leading()
        Column(Modifier.weight(1f)) {
            Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                detail,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        trailing()
    }
}

@Composable
private fun SongMenu(model: LibraryViewModel, song: Song, actions: SongActions) {
    val favourites by model.favourites.collectAsStateWithLifecycle()
    var open by remember { mutableStateOf(false) }
    val favourite = song.id in favourites
    Box {
        IconButton(onClick = { open = true }) {
            Icon(painterResource(R.drawable.ic_more), "More options for ${song.title}")
        }
        DropdownMenu(open, onDismissRequest = { open = false }) {
            @Composable
            fun option(label: String, action: () -> Unit) =
                DropdownMenuItem(text = { Text(label) }, onClick = { open = false; action() })
            option("Play next") { model.player.playNext(song) }
            option("Add to queue") { model.player.addToQueue(song) }
            option("Add to playlist") { actions.addToPlaylist(song) }
            option(if (favourite) "Remove from favourites" else "Add to favourites") {
                model.setFavourite(song.id, !favourite)
            }
            if (actions.removeFromHere != null && actions.inPlaylist) {
                option("Remove from this playlist") { actions.removeFromHere(song) }
            }
            if (actions.deleteFile != null) option("Delete from phone") { actions.deleteFile(song) }
        }
    }
}

@Composable
private fun PlaylistChooser(model: LibraryViewModel, song: Song, onDismiss: () -> Unit) {
    val playlists by model.playlists.collectAsStateWithLifecycle()
    var naming by remember { mutableStateOf(false) }
    if (naming) {
        NameDialog("New playlist", "", onDismiss) { model.createPlaylist(it, song.id) }
        return
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add to playlist") },
        text = {
            LazyColumn {
                items(playlists, key = { it.id }) { list ->
                    val added = song.id in list.songIds
                    TextButton(
                        onClick = { model.addToPlaylist(list.id, song.id); onDismiss() },
                        enabled = !added,
                    ) { Text(if (added) "${list.name} (already added)" else list.name) }
                }
                item { TextButton(onClick = { naming = true }) { Text("New playlist") } }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun PlaylistMenu(model: LibraryViewModel, playlist: Playlist, onDeleted: () -> Unit) {
    var open by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }) { Icon(painterResource(R.drawable.ic_more), "Playlist options") }
        DropdownMenu(open, onDismissRequest = { open = false }) {
            DropdownMenuItem(text = { Text("Rename") }, onClick = { open = false; renaming = true })
            DropdownMenuItem(text = { Text("Delete playlist") }, onClick = { open = false; deleting = true })
        }
    }
    if (renaming) {
        NameDialog("Rename playlist", playlist.name, onDismiss = { renaming = false }) { model.renamePlaylist(playlist.id, it) }
    }
    if (deleting) {
        AlertDialog(
            onDismissRequest = { deleting = false },
            title = { Text("Delete ${playlist.name}?") },
            text = { Text("The songs stay on your phone.") },
            confirmButton = {
                TextButton(onClick = { deleting = false; onDeleted(); model.deletePlaylist(playlist.id) }) { Text("Delete playlist") }
            },
            dismissButton = { TextButton(onClick = { deleting = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun NameDialog(title: String, initial: String, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var name by rememberSaveable { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { OutlinedTextField(name, onValueChange = { name = it }, label = { Text("Name") }, singleLine = true) },
        confirmButton = {
            TextButton(onClick = { onSave(name); onDismiss() }, enabled = name.isNotBlank()) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

private fun songCount(count: Int) = if (count == 1) "1 song" else "$count songs"

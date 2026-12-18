package app.airplay.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.airplay.LibraryViewModel
import app.airplay.coreui.R
import app.airplay.music.PlayerState
import app.airplay.music.QueueItem
import app.airplay.music.RepeatMode
import kotlinx.coroutines.delay

/** The built-in player's current song, shown above the tabs. */
@Composable
fun MiniPlayer(model: LibraryViewModel, onOpen: () -> Unit) {
    val state by model.player.state.collectAsStateWithLifecycle()
    val song = state.current ?: return
    Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
        Row(
            Modifier.fillMaxWidth().clickable(onClickLabel = "Open player", onClick = onOpen)
                .padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SongArtwork(model.artwork, song.songId, Modifier.size(44.dp))
            SongText(song, Modifier.weight(1f))
            PlayPause(state) { model.player.togglePlay() }
            IconButton(onClick = model.player::next) { Icon(painterResource(R.drawable.ic_next), "Next track") }
        }
    }
}

@Composable
fun PlayerScreen(model: LibraryViewModel, onClose: () -> Unit) {
    val state by model.player.state.collectAsStateWithLifecycle()
    val favourites by model.favourites.collectAsStateWithLifecycle()
    BackHandler(onBack = onClose)
    val song = state.current
    // The queue can empty while this is open.
    LaunchedEffect(song == null) { if (song == null) onClose() }

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        LazyColumn(
            Modifier.systemBarsPadding(),
            contentPadding = PaddingValues(bottom = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            item {
                Row(Modifier.fillMaxWidth().padding(8.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    IconButton(onClick = onClose) { Icon(painterResource(R.drawable.ic_down), "Close player") }
                    if (song != null) {
                        val favourite = song.songId in favourites
                        IconButton(onClick = { model.setFavourite(song.songId, !favourite) }) {
                            Icon(
                                painterResource(if (favourite) R.drawable.ic_heart_filled else R.drawable.ic_heart),
                                if (favourite) "Remove from favourites" else "Add to favourites",
                                tint = if (favourite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            }
            item {
                Column(
                    Modifier.padding(horizontal = 28.dp).widthIn(max = 420.dp),
                    verticalArrangement = Arrangement.spacedBy(20.dp),
                ) {
                    SongArtwork(
                        model.artwork, song?.songId, Modifier.fillMaxWidth().aspectRatio(1f), sizePx = 900, corner = 24.dp,
                    )
                    Column {
                        Text(
                            song?.title.orEmpty(),
                            style = MaterialTheme.typography.headlineSmall,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(song?.artist.orEmpty(), color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                    }
                    if (state.failed) {
                        Text("This song could not be played.", color = MaterialTheme.colorScheme.error)
                    }
                    SeekBar(model, state)
                    Controls(model, state)
                }
            }
            item {
                Text(
                    "Queue",
                    Modifier.fillMaxWidth().padding(start = 28.dp, top = 32.dp, bottom = 8.dp),
                    style = MaterialTheme.typography.titleMedium,
                )
            }
            itemsIndexed(state.queue) { index, item ->
                val current = index == state.index
                Row(
                    Modifier.fillMaxWidth()
                        .background(if (current) MaterialTheme.colorScheme.surfaceContainer else MaterialTheme.colorScheme.background)
                        .clickable { model.player.jumpTo(index) }
                        .padding(start = 28.dp, end = 12.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SongText(item, Modifier.weight(1f), highlight = current)
                    IconButton(onClick = { model.player.removeFromQueue(index) }) {
                        Icon(painterResource(R.drawable.ic_close), "Remove ${item.title} from queue")
                    }
                }
            }
        }
    }
}

@Composable
private fun SongText(song: QueueItem, modifier: Modifier, highlight: Boolean = false) = Column(modifier) {
    Text(
        song.title,
        color = if (highlight) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
    Text(
        song.artist,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
private fun SeekBar(model: LibraryViewModel, state: PlayerState) {
    var position by remember { mutableLongStateOf(model.player.positionMs) }
    var dragging by remember { mutableStateOf(false) }
    var dragged by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(state) {
        while (true) {
            position = model.player.positionMs
            delay(500)
        }
    }
    val duration = state.durationMs.coerceAtLeast(1)
    val shown = if (dragging) (dragged * duration).toLong() else position.coerceIn(0, duration)
    Column {
        Slider(
            value = if (dragging) dragged else shown / duration.toFloat(),
            onValueChange = { dragging = true; dragged = it },
            onValueChangeFinished = {
                position = (dragged * duration).toLong()
                model.player.seekTo(position)
                dragging = false
            },
            modifier = Modifier.semantics { contentDescription = "Position in song" },
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            listOf(shown, state.durationMs).forEach {
                Text(
                    clock(it),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun Controls(model: LibraryViewModel, state: PlayerState) {
    val player = model.player
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = { player.setShuffle(!state.shuffle) }) {
            ToggleIcon(R.drawable.ic_shuffle, if (state.shuffle) "Turn shuffle off" else "Turn shuffle on", state.shuffle)
        }
        IconButton(onClick = player::previous) { Icon(painterResource(R.drawable.ic_previous), "Previous track") }
        FilledIconButton(onClick = player::togglePlay, Modifier.size(68.dp)) { PlayPauseIcon(state) }
        IconButton(onClick = player::next) { Icon(painterResource(R.drawable.ic_next), "Next track") }
        IconButton(
            onClick = {
                player.setRepeat(
                    when (state.repeat) {
                        RepeatMode.OFF -> RepeatMode.ALL
                        RepeatMode.ALL -> RepeatMode.ONE
                        RepeatMode.ONE -> RepeatMode.OFF
                    },
                )
            },
        ) {
            ToggleIcon(
                if (state.repeat == RepeatMode.ONE) R.drawable.ic_repeat_one else R.drawable.ic_repeat,
                when (state.repeat) {
                    RepeatMode.OFF -> "Repeat is off"
                    RepeatMode.ALL -> "Repeating the queue"
                    RepeatMode.ONE -> "Repeating this song"
                },
                state.repeat != RepeatMode.OFF,
            )
        }
    }
}

@Composable
private fun ToggleIcon(icon: Int, description: String, on: Boolean) = Icon(
    painterResource(icon),
    description,
    tint = if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
)

@Composable
private fun PlayPause(state: PlayerState, onClick: () -> Unit) = IconButton(onClick = onClick) { PlayPauseIcon(state) }

@Composable
private fun PlayPauseIcon(state: PlayerState) =
    if (state.playing) Icon(painterResource(R.drawable.ic_pause), "Pause")
    else Icon(painterResource(R.drawable.ic_play), "Play")

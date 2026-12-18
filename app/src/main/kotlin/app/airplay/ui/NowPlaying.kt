package app.airplay.ui

import android.os.SystemClock
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.airplay.MainViewModel
import app.airplay.coreui.R
import app.airplay.coreui.Section
import app.airplay.coreui.SettingRow
import app.airplay.media.CommandOutcome
import app.airplay.media.MediaCommand
import app.airplay.media.MediaSessionInfo
import kotlinx.coroutines.delay

@Composable
fun NowPlaying(model: MainViewModel, openApps: () -> Unit, openPlayer: () -> Unit) {
    val ownPackage = LocalContext.current.packageName
    val state by model.sessions.collectAsStateWithLifecycle()
    val settings by model.settings.collectAsStateWithLifecycle()
    val target by model.target.collectAsStateWithLifecycle()
    val musicActive by model.musicActive.collectAsStateWithLifecycle()
    val buttonResult by model.buttonResult.collectAsStateWithLifecycle()
    val session = target
    val pinned = settings.targetPackage

    Section("Now playing") {
        when {
            session != null -> {
                val openOwn = Modifier.clickable(onClickLabel = "Open player", onClick = openPlayer)
                SongRow(session, if (session.packageName == ownPackage) openOwn else Modifier)
                Progress(session)
            }
            !state.hasAccess -> SettingRow(
                if (musicActive) "Music is playing" else "Nothing is playing",
                "Give AIRPLAY access to see the song and choose the app.",
            ) { TextButton(onClick = openApps) { Text("Set up") } }
            pinned != null -> SettingRow(
                "${model.appName(pinned)} is not active",
                "Open it and play a song, or choose another app.",
            ) { TextButton(onClick = openApps) { Text("Choose") } }
            else -> SettingRow("Nothing is playing", "Start a song in any music app.")
        }
        Row(
            Modifier.fillMaxWidth().padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            fun enabled(command: MediaCommand) = session?.supported?.contains(command) ?: true
            val playing = session?.playing ?: (pinned == null && musicActive)
            IconButton(onClick = { model.run(MediaCommand.PREVIOUS) }, enabled = enabled(MediaCommand.PREVIOUS)) {
                Icon(painterResource(R.drawable.ic_previous), "Previous track")
            }
            FilledIconButton(
                onClick = { model.run(MediaCommand.PLAY_PAUSE) },
                modifier = Modifier.size(56.dp),
                enabled = enabled(MediaCommand.PLAY_PAUSE),
            ) {
                if (playing) Icon(painterResource(R.drawable.ic_pause), "Pause")
                else Icon(painterResource(R.drawable.ic_play), "Play")
            }
            IconButton(onClick = { model.run(MediaCommand.NEXT) }, enabled = enabled(MediaCommand.NEXT)) {
                Icon(painterResource(R.drawable.ic_next), "Next track")
            }
        }
        buttonResult?.let { (command, result) ->
            if (result.outcome in PROBLEMS) {
                Text(
                    result.describe(command),
                    Modifier.padding(bottom = 8.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }
    }
}

@Composable
private fun SongRow(session: MediaSessionInfo, modifier: Modifier) {
    Row(
        modifier.fillMaxWidth().padding(vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Artwork(session, Modifier.size(84.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                session.title ?: "Unknown song",
                style = MaterialTheme.typography.titleMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            session.artist?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                session.appName,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

@Composable
fun Artwork(session: MediaSessionInfo, modifier: Modifier = Modifier) {
    val shape = Modifier.clip(RoundedCornerShape(14.dp))
    val art = session.artwork
    if (art != null) {
        Image(art.asImageBitmap(), null, modifier.then(shape), contentScale = ContentScale.Crop)
    } else {
        Box(
            modifier.then(shape).background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center,
        ) { Icon(painterResource(R.drawable.ic_note), null, tint = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}

@Composable
private fun Progress(session: MediaSessionInfo) {
    val duration = session.durationMs ?: return
    val position by produceState(session.positionNow(SystemClock.elapsedRealtime()), session) {
        while (true) {
            value = session.positionNow(SystemClock.elapsedRealtime())
            if (!session.playing) break
            delay(500)
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        LinearProgressIndicator(progress = { position / duration.toFloat() }, Modifier.fillMaxWidth())
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            listOf(position, duration).forEach {
                Text(
                    clock(it),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

private val PROBLEMS =
    setOf(CommandOutcome.UNSUPPORTED, CommandOutcome.APP_NOT_ACTIVE, CommandOutcome.NO_RESPONSE, CommandOutcome.FAILED)

internal fun clock(ms: Long): String {
    val seconds = ms / 1000
    val tail = "%02d:%02d".format(seconds / 60 % 60, seconds % 60)
    return if (seconds >= 3600) "${seconds / 3600}:$tail" else tail.removePrefix("0")
}

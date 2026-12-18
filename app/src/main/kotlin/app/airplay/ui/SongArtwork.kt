package app.airplay.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.airplay.coreui.R
import app.airplay.music.ArtworkLoader

@Composable
fun SongArtwork(loader: ArtworkLoader, songId: Long?, modifier: Modifier, sizePx: Int = 160, corner: Dp = 10.dp) {
    val art by produceState(songId?.let { loader.cached(it, sizePx) }, songId) {
        value = songId?.let { loader.load(it, sizePx) }
    }
    val shaped = modifier.clip(RoundedCornerShape(corner))
    val bitmap = art
    if (bitmap != null) {
        Image(bitmap.asImageBitmap(), null, shaped, contentScale = ContentScale.Crop)
    } else {
        Box(shaped.background(MaterialTheme.colorScheme.surfaceVariant), contentAlignment = Alignment.Center) {
            Icon(painterResource(R.drawable.ic_note), null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

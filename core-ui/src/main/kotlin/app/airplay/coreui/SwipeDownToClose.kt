package app.airplay.coreui

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * A full-screen page that follows the finger down and closes when let go. [content] must fill the
 * page with a scrolling list: it scrolls first, and pulls the page once it is at the top.
 */
@Composable
fun SwipeDownToClose(open: Boolean, onClose: () -> Unit, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val close by rememberUpdatedState(onClose)
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val page = remember { PageOffset(scope, flingSpeed = with(density) { 600.dp.toPx() }) { close() } }
    // The page can be opened again before its closing animation has ended.
    LaunchedEffect(open) { if (open) page.reset() }
    Box(
        modifier
            .onSizeChanged { page.height = it.height.toFloat() }
            .offset { IntOffset(0, page.value.roundToInt()) }
            .graphicsLayer {
                clip = page.value > 0f
                shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
            }
            .nestedScroll(page),
    ) { content() }
}

private class PageOffset(
    private val scope: CoroutineScope,
    private val flingSpeed: Float,
    private val onClose: () -> Unit,
) : NestedScrollConnection {
    var height = 0f
    var value by mutableFloatStateOf(0f)
        private set

    /** The movement after the finger lets go. Once the page is closing, nothing stops it. */
    private var settling: Job? = null
    private var closing = false

    fun reset() {
        settling?.cancel()
        closing = false
        value = 0f
    }

    /** Moving back up returns the page before the list scrolls. */
    override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
        if (closing) return available
        if (available.y >= 0 || value == 0f) return Offset.Zero
        return pull(available.y)
    }

    /** Only the finger pulls the page; a list that is still coasting to its top does not. */
    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset =
        if (available.y > 0 && source == NestedScrollSource.UserInput) pull(available.y) else Offset.Zero

    override suspend fun onPreFling(available: Velocity): Velocity {
        if (closing) return available
        if (value == 0f) return Velocity.Zero
        closing = available.y > flingSpeed || (value > height * CLOSE_AT && available.y > -flingSpeed)
        val target = if (closing) height else 0f
        // In the page's own scope: a new touch cancels a fling, which would leave the page halfway.
        settling = scope.launch {
            Animatable(value).animateTo(target, initialVelocity = available.y) {
                this@PageOffset.value = this.value.coerceAtLeast(0f)
            }
            if (closing) onClose()
        }
        return available
    }

    private fun pull(delta: Float): Offset {
        settling?.cancel()
        val before = value
        value = (value + delta).coerceAtLeast(0f)
        return Offset(0f, value - before)
    }

    private companion object {
        /** Share of the page's height after which letting go closes it. */
        const val CLOSE_AT = 0.12f
    }
}

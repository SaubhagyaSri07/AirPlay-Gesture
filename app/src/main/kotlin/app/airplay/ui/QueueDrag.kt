package app.airplay.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListItemInfo
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import app.airplay.coreui.DeleteColor
import app.airplay.coreui.R
import app.airplay.coreui.SwipeAction
import app.airplay.coreui.SwipeRow
import app.airplay.music.QueueItem

@Composable
internal fun rememberQueueDrag(
    list: LazyListState,
    queue: List<QueueItem>,
    onMove: (from: Int, to: Int) -> Unit,
): QueueDrag {
    val drag = remember(list) { QueueDrag(list, onMove) }
    drag.sync(queue)
    LaunchedEffect(drag.draggedKey) {
        while (drag.draggedKey != null) {
            withFrameNanos { }
            drag.scrollNearEdges()
        }
    }
    return drag
}

/** Keeps the queue's order on screen while a row is being dragged, and reports the move at the end. */
internal class QueueDrag(private val list: LazyListState, private val onMove: (Int, Int) -> Unit) {
    var rows by mutableStateOf(emptyList<QueueItem>())
        private set
    var draggedKey by mutableStateOf<String?>(null)
        private set

    /** Distance between the finger's row and the place the list gives it. */
    var offset by mutableFloatStateOf(0f)
        private set
    /** How far the finger is from where it started. [offset] shrinks whenever rows swap. */
    private var travelled = 0f
    private var queue = emptyList<QueueItem>()

    fun isDragging(key: String) = key == draggedKey

    fun sync(latest: List<QueueItem>) {
        if (latest === queue) return
        queue = latest
        // A song that was removed elsewhere can no longer be dragged.
        if (latest.none { it.key == draggedKey }) draggedKey = null
        if (draggedKey == null) rows = latest
    }

    fun start(key: String) {
        offset = 0f
        travelled = 0f
        draggedKey = key
    }

    fun dragBy(delta: Float) {
        offset += delta
        travelled += delta
        swapWithRowBelowFinger()
    }

    fun end() {
        val key = draggedKey ?: return
        draggedKey = null
        offset = 0f
        val from = queue.indexOfFirst { it.key == key }
        val to = rows.indexOfFirst { it.key == key }
        if (rows.size != queue.size) rows = queue else if (from != to) onMove(from, to)
    }

    fun cancel() {
        draggedKey = null
        offset = 0f
        rows = queue
    }

    fun step(key: String, by: Int): Boolean {
        val from = queue.indexOfFirst { it.key == key }
        if (from < 0 || from + by !in queue.indices) return false
        onMove(from, from + by)
        return true
    }

    private fun dragged(): LazyListItemInfo? {
        val row = list.layoutInfo.visibleItemsInfo.find { it.key == draggedKey } ?: return null
        // After a swap, wait until the list has laid the row out in its new place.
        val place = rows.indexOfFirst { it.key == draggedKey }
        return row.takeIf { it.index == list.layoutInfo.totalItemsCount - rows.size + place }
    }

    private fun swapWithRowBelowFinger() {
        val row = dragged() ?: return
        val middle = row.offset + offset + row.size / 2
        val header = list.layoutInfo.totalItemsCount - rows.size
        val other = list.layoutInfo.visibleItemsInfo.find {
            it.index >= header && it.key != draggedKey && middle >= it.offset && middle < it.offset + it.size
        } ?: return
        // The list follows its first visible row, which must not be one that moves.
        if (list.firstVisibleItemIndex == row.index || list.firstVisibleItemIndex == other.index) {
            list.requestScrollToItem(list.firstVisibleItemIndex, list.firstVisibleItemScrollOffset)
        }
        rows = rows.toMutableList().apply { add(other.index - header, removeAt(row.index - header)) }
        offset += row.offset - other.offset
    }

    suspend fun scrollNearEdges() {
        val row = dragged() ?: return
        val top = row.offset + offset
        val view = list.layoutInfo
        val edge = row.size
        val speed = when {
            top < view.viewportStartOffset + edge && travelled < 0 -> -row.size / 6f
            top + row.size > view.viewportEndOffset - edge && travelled > 0 -> row.size / 6f
            else -> return
        }
        // Do not scroll up past the queue into the player.
        val firstRow = view.totalItemsCount - rows.size
        if (speed < 0 && row.index == firstRow) return
        offset += list.scrollBy(speed)
        swapWithRowBelowFinger()
    }
}

@Composable
internal fun QueueRow(
    item: QueueItem,
    current: Boolean,
    drag: QueueDrag,
    swiped: Boolean,
    onSwipe: (Boolean) -> Unit,
    onPlay: () -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val dragging = drag.isDragging(item.key)
    val haptics = LocalHapticFeedback.current
    val colors = MaterialTheme.colorScheme
    SwipeRow(
        open = swiped,
        onOpenChange = onSwipe,
        actions = listOf(SwipeAction("Remove", R.drawable.ic_trash, DeleteColor, onRemove)),
        modifier = modifier.zIndex(if (dragging) 1f else 0f).graphicsLayer {
            translationY = if (dragging) drag.offset else 0f
            shadowElevation = if (dragging) 12.dp.toPx() else 0f
        },
        background = when {
            dragging -> colors.surfaceContainerHighest
            current -> colors.surfaceContainer
            else -> colors.background
        },
    ) { rowModifier ->
        Row(
            rowModifier.fillMaxWidth().clickable(onClick = onPlay)
                .padding(start = 28.dp, end = 12.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SongText(item, Modifier.weight(1f), highlight = current)
            Box(
                Modifier.size(48.dp)
                    .semantics {
                        customActions = listOf(
                            CustomAccessibilityAction("Move up") { drag.step(item.key, -1) },
                            CustomAccessibilityAction("Move down") { drag.step(item.key, 1) },
                        )
                    }
                    .pointerInput(item.key) {
                        detectVerticalDragGestures(
                            onDragStart = {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                onSwipe(false)
                                drag.start(item.key)
                            },
                            onDragEnd = drag::end,
                            onDragCancel = drag::cancel,
                        ) { change, amount ->
                            change.consume()
                            drag.dragBy(amount)
                        }
                    },
                contentAlignment = Alignment.Center,
            ) { Icon(painterResource(R.drawable.ic_drag), "Reorder ${item.title}", tint = colors.onSurfaceVariant) }
        }
    }
}

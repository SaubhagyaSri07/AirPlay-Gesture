package app.airplay.coreui

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

class SwipeAction(val label: String, val icon: Int, val color: Color, val onClick: () -> Unit)

private val ActionWidth = 80.dp

/**
 * A list row that slides left to reveal [actions]. The list owns [open], so that only one row
 * is open at a time. [content] must put the modifier it receives on its clickable element, which
 * offers the same actions to screen readers.
 */
@Composable
fun SwipeRow(
    open: Boolean,
    onOpenChange: (Boolean) -> Unit,
    actions: List<SwipeAction>,
    modifier: Modifier = Modifier,
    background: Color = MaterialTheme.colorScheme.background,
    content: @Composable (Modifier) -> Unit,
) {
    val width = with(LocalDensity.current) { (ActionWidth * actions.size).toPx() }
    val offset = remember { Animatable(0f) }
    val moved by remember { derivedStateOf { offset.value < 0f } }
    val scope = rememberCoroutineScope()
    LaunchedEffect(open, width) { offset.animateTo(if (open) -width else 0f) }

    Box(
        modifier.fillMaxWidth().draggable(
            rememberDraggableState { delta ->
                scope.launch { offset.snapTo((offset.value + delta).coerceIn(-width, 0f)) }
            },
            Orientation.Horizontal,
            onDragStopped = { velocity ->
                val reveal = when {
                    velocity < -FLING -> true
                    velocity > FLING -> false
                    else -> offset.value < -width / 2
                }
                if (reveal == open) offset.animateTo(if (open) -width else 0f) else onOpenChange(reveal)
            },
        ),
    ) {
        if (moved) {
            Box(Modifier.matchParentSize(), contentAlignment = AbsoluteAlignment.CenterRight) {
                Row(Modifier.fillMaxHeight()) {
                    actions.forEach { action ->
                        Column(
                            Modifier.width(ActionWidth).fillMaxHeight().background(action.color)
                                .clickable { onOpenChange(false); action.onClick() },
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Icon(painterResource(action.icon), null, tint = Color.White)
                            Text(action.label, color = Color.White, style = MaterialTheme.typography.labelMedium, maxLines = 1)
                        }
                    }
                }
            }
        }
        Box(Modifier.offset { IntOffset(offset.value.roundToInt(), 0) }.background(background)) {
            content(
                Modifier.semantics {
                    customActions = actions.map { CustomAccessibilityAction(it.label) { it.onClick(); true } }
                },
            )
            // While open, a tap on the row closes it instead of playing the song.
            if (open) Box(Modifier.matchParentSize().clickable(null, null) { onOpenChange(false) })
        }
    }
}

private const val FLING = 900f

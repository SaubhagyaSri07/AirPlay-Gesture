package app.airplay.coreui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

@Composable
fun Section(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            title,
            Modifier.semantics { heading() },
            style = MaterialTheme.typography.titleMedium,
        )
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(MaterialTheme.colorScheme.surfaceContainer)
                .padding(horizontal = 18.dp, vertical = 8.dp),
            content = content,
        )
    }
}

/** One row of a [Section]: a title, an optional explanation and something on the right. */
@Composable
fun SettingRow(
    title: String,
    detail: String? = null,
    modifier: Modifier = Modifier,
    trailing: @Composable () -> Unit = {},
) {
    Row(
        modifier.fillMaxWidth().heightIn(min = 56.dp).padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (detail != null) {
                Text(
                    detail,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        trailing()
    }
}

@Composable
fun SwitchRow(
    title: String,
    detail: String?,
    checked: Boolean,
    enabled: Boolean = true,
    onChange: (Boolean) -> Unit,
) = SettingRow(
    title,
    detail,
    Modifier.toggleable(checked, enabled = enabled, role = Role.Switch, onValueChange = onChange),
) { Switch(checked, onCheckedChange = null, enabled = enabled) }

/** Rings that contract towards the centre while a hand covers the sensor. */
@Composable
fun SensorRings(active: Boolean, near: Boolean, modifier: Modifier = Modifier, center: @Composable () -> Unit) {
    val closeness by animateFloatAsState(if (near) 1f else 0f, spring(dampingRatio = 0.6f), label = "closeness")
    val color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.matchParentSize()) {
            val outer = size.minDimension / 2
            val middle = Offset(size.width / 2, size.height / 2)
            if (active) {
                drawCircle(
                    Brush.radialGradient(
                        listOf(color.copy(alpha = 0.12f + 0.28f * closeness), color.copy(alpha = 0f)),
                        middle,
                        outer,
                    ),
                    outer,
                )
            }
            repeat(3) { ring ->
                val rest = outer * (0.97f - ring * 0.19f)
                drawCircle(
                    color.copy(alpha = 0.22f + ring * 0.24f),
                    rest * (1f - 0.13f * closeness),
                    style = Stroke(1.5.dp.toPx() + closeness * ring * 1.dp.toPx()),
                )
            }
        }
        center()
    }
}

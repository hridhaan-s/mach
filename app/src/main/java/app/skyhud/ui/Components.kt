package app.skyhud.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Dark rounded material with a hairline edge, like iOS's thick material. */
@Composable
fun Card(modifier: Modifier = Modifier, radius: Dp = 18.dp, content: @Composable () -> Unit) {
    Box(
        modifier
            .clip(RoundedCornerShape(radius))
            .background(Hud.Material)
            .border(0.5.dp, Hud.Hairline, RoundedCornerShape(radius)),
    ) { content() }
}

/** Pill-shaped container for a row of status items. */
@Composable
fun Capsule(modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) {
    Row(
        modifier
            .clip(RoundedCornerShape(50))
            .background(Hud.Material)
            .border(0.5.dp, Hud.Hairline, RoundedCornerShape(50))
            .padding(horizontal = 14.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        content = content,
    )
}

@Composable
fun Dot(color: Color, size: Dp = 7.dp) {
    Box(Modifier.size(size).clip(CircleShape).background(color))
}

/** Thin vertical separator for capsules. */
@Composable
fun Sep() {
    Box(Modifier.width(0.5.dp).height(12.dp).background(Hud.Hairline))
}

/** Small uppercase label with a value under it. */
@Composable
fun Stat(label: String, value: String, unit: String = "", valueColor: Color = Hud.Primary) {
    Column {
        Text(label.uppercase(), style = Hud.caption)
        Row(verticalAlignment = Alignment.Bottom) {
            Text(value, style = Hud.title.copy(color = valueColor))
            if (unit.isNotEmpty()) {
                Spacer(Modifier.width(2.dp))
                Text(unit, style = Hud.unit, modifier = Modifier.padding(bottom = 1.dp))
            }
        }
    }
}

/** Round glass button with a press-scale, like iOS controls. */
@Composable
fun GlassButton(
    icon: ImageVector,
    contentDescription: String,
    active: Boolean = false,
    size: Dp = 40.dp,
    tint: Color = Hud.Primary,
    onClick: () -> Unit,
) {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val bg by animateColorAsState(if (active) Hud.Primary else Hud.Material, label = "bg")
    Box(
        Modifier.scale(if (pressed) 0.92f else 1f).size(size).clip(CircleShape).background(bg)
            .border(0.5.dp, Hud.Hairline, CircleShape)
            .clickable(interactionSource = src, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription, tint = if (active) Color.Black else tint, modifier = Modifier.size(size * 0.45f))
    }
}

/** iOS-style segmented control. */
@Composable
fun <T> Segmented(options: List<T>, selected: T, label: (T) -> String, onSelect: (T) -> Unit) {
    Row(
        Modifier.clip(RoundedCornerShape(9.dp)).background(Hud.Fill).padding(2.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        options.forEach { o ->
            val on = o == selected
            Box(
                Modifier.clip(RoundedCornerShape(7.dp))
                    .background(if (on) Color(0xFF636366) else Color.Transparent)
                    .clickable { onSelect(o) }
                    .padding(horizontal = 12.dp, vertical = 5.dp),
                contentAlignment = Alignment.Center,
            ) { Text(label(o), style = Hud.footnote.copy(color = Hud.Primary)) }
        }
    }
}

/** iOS-style switch. */
@Composable
fun Toggle(on: Boolean, onChange: (Boolean) -> Unit) {
    val track by animateColorAsState(if (on) Hud.Green else Hud.Fill, label = "t")
    Box(
        Modifier.width(44.dp).height(26.dp).clip(RoundedCornerShape(50)).background(track)
            .clickable { onChange(!on) }.padding(2.dp),
        contentAlignment = if (on) Alignment.CenterEnd else Alignment.CenterStart,
    ) { Box(Modifier.size(22.dp).clip(CircleShape).background(Color.White)) }
}

/** One row of a grouped settings / diagnostics list. */
@Composable
fun ListRow(title: String, trailing: @Composable () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, style = Hud.body, modifier = Modifier.weight(1f))
        trailing()
    }
}

@Composable
fun RowDivider() {
    Box(Modifier.fillMaxWidth().padding(start = 14.dp).height(0.5.dp).background(Hud.Hairline))
}

@Composable
fun SectionHeader(text: String) {
    Text(text.uppercase(), style = Hud.caption, modifier = Modifier.padding(start = 14.dp, top = 14.dp, bottom = 6.dp))
}

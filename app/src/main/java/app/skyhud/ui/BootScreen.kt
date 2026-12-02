package app.skyhud.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

const val APP_NAME = "MACH"
const val TEAM_NAME = "TEAM HR"

/** Boot sequence: reticle draws in, team name, app name, a few "system check" lines, then the HUD. */
@Composable
fun BootScreen(onDone: () -> Unit) {
    val ring = remember { Animatable(0f) }
    val team = remember { Animatable(0f) }
    val title = remember { Animatable(0f) }
    var lines by remember { mutableStateOf(0) }
    val checks = listOf("VIDEO LINK  ·  H.264 720p", "TELEMETRY   ·  ALT  BAT  RC", "RECORDER    ·  LOSSLESS MP4", "HUD         ·  ONLINE")

    LaunchedEffect(Unit) {
        launch { ring.animateTo(1f, tween(900, easing = FastOutSlowInEasing)) }
        delay(300); launch { team.animateTo(1f, tween(500)) }
        delay(350); launch { title.animateTo(1f, tween(600)) }
        delay(500)
        repeat(checks.size) { delay(180); lines++ }
        delay(450)
        onDone()
    }

    Box(Modifier.fillMaxSize().background(Hud.Bg), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(220.dp)) {
            val s = 1.5.dp.toPx()
            val r = size.minDimension / 2 - s
            drawArc(Hud.LineFaint, 0f, 360f, false, topLeft = Offset(s, s), size = Size(r * 2, r * 2), style = Stroke(s))
            drawArc(Hud.Line, -90f, 360f * ring.value, false, topLeft = Offset(s, s), size = Size(r * 2, r * 2), style = Stroke(s * 1.6f))
            val t = 16.dp.toPx() * ring.value
            val c = center
            drawLine(Hud.LineDim, Offset(c.x, s), Offset(c.x, s + t), s)
            drawLine(Hud.LineDim, Offset(c.x, size.height - s), Offset(c.x, size.height - s - t), s)
            drawLine(Hud.LineDim, Offset(s, c.y), Offset(s + t, c.y), s)
            drawLine(Hud.LineDim, Offset(size.width - s, c.y), Offset(size.width - s - t, c.y), s)
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(TEAM_NAME, modifier = Modifier.alpha(team.value),
                style = Hud.label.copy(fontSize = 13.sp, letterSpacing = 8.sp, color = Hud.Amber))
            Spacer(Modifier.height(6.dp))
            Text(APP_NAME, modifier = Modifier.alpha(title.value),
                style = Hud.big.copy(fontSize = 40.sp, fontWeight = FontWeight.Bold, letterSpacing = 4.sp))
        }
        Column(
            Modifier.align(Alignment.BottomStart).padding(start = 36.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            checks.take(lines).forEach { Text("▸ $it", style = Hud.small.copy(color = Hud.LineDim)) }
        }
        Text("v0.1", style = Hud.small, modifier = Modifier.align(Alignment.BottomEnd).padding(end = 36.dp, bottom = 28.dp).width(40.dp))
    }
}

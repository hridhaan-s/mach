package app.skyhud.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

const val APP_NAME = "Mach"
const val TEAM_NAME = "TEAM HR"

/** Quiet launch: team name, wordmark rising in, a hairline progress bar with status text. */
@Composable
fun BootScreen(onDone: () -> Unit) {
    val team = remember { Animatable(0f) }
    val word = remember { Animatable(0f) }
    val bar = remember { Animatable(0f) }
    var status by remember { mutableStateOf("Starting") }

    LaunchedEffect(Unit) {
        launch { team.animateTo(1f, tween(500)) }
        delay(200)
        launch { word.animateTo(1f, tween(700, easing = FastOutSlowInEasing)) }
        delay(400)
        val steps = listOf("Video decoder", "Telemetry", "Recorder", "Ready")
        steps.forEachIndexed { i, st ->
            status = st
            bar.animateTo((i + 1f) / steps.size, tween(260, easing = FastOutSlowInEasing))
            delay(60)
        }
        delay(250)
        onDone()
    }

    Box(Modifier.fillMaxSize().background(Hud.Bg), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(TEAM_NAME, modifier = Modifier.alpha(team.value),
                style = Hud.caption.copy(fontSize = 11.sp, letterSpacing = 4.sp, color = Hud.Secondary))
            Spacer(Modifier.height(8.dp))
            Text(APP_NAME,
                modifier = Modifier.alpha(word.value).offset(y = ((1f - word.value) * 12).dp),
                style = Hud.display.copy(fontSize = 64.sp, fontWeight = FontWeight.Bold, letterSpacing = (-2).sp))
            Spacer(Modifier.height(26.dp))
            Box(Modifier.width(160.dp).height(3.dp).clip(RoundedCornerShape(2.dp)).background(Hud.Fill)) {
                Box(Modifier.fillMaxHeight().width((160 * bar.value).dp).clip(RoundedCornerShape(2.dp)).background(Hud.Primary))
            }
            Spacer(Modifier.height(10.dp))
            Text(status, style = Hud.footnote.copy(color = Hud.Tertiary))
        }
        Text("v0.4", style = Hud.footnote.copy(color = Hud.Tertiary),
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 20.dp))
    }
}

package app.skyhud.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

/**
 * A shot recipe. [climb] is the target vertical speed in m/s (null = hold height). [side] says
 * whether the diagram is a side view (height matters) or a top view (orbits).
 */
enum class Shot(
    val title: String,
    val level: String,
    val seconds: Int,
    val climb: Float?,
    val steps: List<String>,
    val side: Boolean = true,
) {
    DRONIE("Dronie", "Easy", 8, 0.4f, listOf(
        "Hover 2 m in front of yourself, camera on you",
        "Pull the right stick back and the left stick up together",
        "Keep yourself in the middle of the frame")),
    REVEAL("Rise reveal", "Easy", 8, 0.3f, listOf(
        "Start low behind a wall, hedge or tree",
        "Climb straight up, slowly and steadily",
        "The view appears over the top: don't rush it")),
    PUSH_IN("Push in", "Easy", 6, null, listOf(
        "Start 10 m from your subject at 2–3 m height",
        "Nudge forward gently and keep the same height",
        "Stop before you get too close")),
    PULL_BACK("Pull back", "Easy", 8, null, listOf(
        "Start close to the subject, filling the frame",
        "Fly backward slowly at the same height",
        "Let the surroundings slowly come into view")),
    PEDESTAL("Pedestal down", "Medium", 6, -0.3f, listOf(
        "Hover 4 m up, facing your subject",
        "Descend slowly and evenly, no forward motion",
        "Ends at eye level for a grounded finish")),
    FLY_OVER("Fly over", "Medium", 8, null, listOf(
        "Line up with your subject 3–4 m up",
        "Fly forward over the top at a steady height",
        "Tilt nothing: let the motion do the work")),
    ORBIT("Orbit", "Hard", 12, null, listOf(
        "Hover 5 m from the subject at 3 m height",
        "Hold a little sideways stick and a little opposite yaw",
        "Adjust gently to keep the subject centred"), side = false),
}

/** Little animated diagram of the flight path: a subject and a dot travelling along the path. */
@Composable
fun ShotDiagram(shot: Shot, modifier: Modifier) {
    val t by rememberInfiniteTransition(label = "path").animateFloat(
        0f, 1f, infiniteRepeatable(tween(2600, easing = LinearEasing), RepeatMode.Restart), label = "t",
    )
    Canvas(modifier) {
        val w = size.width; val h = size.height
        val ground = h * 0.86f
        val subject = Offset(w * 0.28f, ground)
        if (shot.side) drawLine(Hud.Hairline, Offset(0f, ground), Offset(w, ground), 1.dp.toPx())
        // subject
        drawCircle(Hud.Secondary, 5.dp.toPx(), if (shot.side) subject - Offset(0f, 5.dp.toPx()) else center)
        val path = pathFor(shot, w, h, ground, subject)
        drawPath(path, Hud.Tertiary, style = Stroke(1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f))))
        val pm = PathMeasure().apply { setPath(path, false) }
        val p = pm.getPosition(pm.length * t)
        drawCircle(Hud.Accent, 5.dp.toPx(), p)
        drawCircle(Hud.Accent.copy(alpha = 0.25f), 10.dp.toPx(), p)
    }
}

private fun DrawScope.pathFor(shot: Shot, w: Float, h: Float, ground: Float, s: Offset): Path = Path().apply {
    when (shot) {
        Shot.DRONIE -> { moveTo(s.x + w * 0.14f, ground - h * 0.25f); lineTo(w * 0.9f, h * 0.12f) }
        Shot.REVEAL -> {
            // wall + vertical rise behind it
            drawLine(Hud.Secondary, Offset(w * 0.55f, ground), Offset(w * 0.55f, ground - h * 0.4f), 3.dp.toPx(), StrokeCap.Round)
            moveTo(w * 0.68f, ground - h * 0.12f); lineTo(w * 0.68f, h * 0.1f)
        }
        Shot.PUSH_IN -> { moveTo(w * 0.92f, ground - h * 0.4f); lineTo(s.x + w * 0.16f, ground - h * 0.4f) }
        Shot.PULL_BACK -> { moveTo(s.x + w * 0.12f, ground - h * 0.35f); lineTo(w * 0.92f, ground - h * 0.35f) }
        Shot.PEDESTAL -> { moveTo(w * 0.62f, h * 0.12f); lineTo(w * 0.62f, ground - h * 0.18f) }
        Shot.FLY_OVER -> { moveTo(w * 0.92f, ground - h * 0.55f); lineTo(w * 0.04f, ground - h * 0.55f) }
        Shot.ORBIT -> addOval(androidx.compose.ui.geometry.Rect(center, minOf(w, h) * 0.38f))
    }
}

/** Library list inside the Learn panel. */
@Composable
fun ShotLibrary(onPick: (Shot) -> Unit) {
    Card(Modifier.padding(horizontal = 10.dp).fillMaxWidth(), radius = 12.dp) {
        Column {
            Shot.entries.forEachIndexed { i, s ->
                Row(
                    Modifier.fillMaxWidth().clickable { onPick(s) }.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.size(width = 64.dp, height = 40.dp).clip(RoundedCornerShape(8.dp)).background(Hud.Fill)) {
                        ShotDiagram(s, Modifier.fillMaxWidth().height(40.dp))
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(s.title, style = Hud.body)
                        Text("${s.level} · ${s.seconds} s", style = Hud.footnote)
                    }
                    Text("›", style = Hud.title.copy(color = Hud.Tertiary))
                }
                if (i < Shot.entries.lastIndex) RowDivider()
            }
        }
    }
}

/** Shot detail before starting: big diagram + steps + Start. */
@Composable
fun ShotDetail(shot: Shot, onStart: () -> Unit, onBack: () -> Unit) {
    Column(Modifier.padding(horizontal = 10.dp)) {
        Text("‹ Shots", style = Hud.body.copy(color = Hud.Blue), modifier = Modifier.clickableNoRipple(onBack).padding(6.dp))
        Card(Modifier.fillMaxWidth(), radius = 12.dp) {
            ShotDiagram(shot, Modifier.fillMaxWidth().height(110.dp).padding(8.dp))
        }
        Spacer(Modifier.height(10.dp))
        Text(shot.title, style = Hud.title)
        Text("${shot.level} · ${shot.seconds} s · " + when {
            shot.climb == null -> "hold height"
            shot.climb > 0 -> "climb %.1f m/s".format(shot.climb)
            else -> "descend %.1f m/s".format(-shot.climb)
        }, style = Hud.footnote)
        Spacer(Modifier.height(8.dp))
        shot.steps.forEachIndexed { i, st ->
            Row(Modifier.padding(vertical = 3.dp)) {
                Text("${i + 1}", style = Hud.body.copy(color = Hud.Accent), modifier = Modifier.width(18.dp))
                Text(st, style = Hud.body.copy(color = Hud.Secondary))
            }
        }
        Spacer(Modifier.height(12.dp))
        Box(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Hud.Primary).clickable(onClick = onStart).padding(vertical = 11.dp),
            contentAlignment = Alignment.Center,
        ) { Text("Start take", style = Hud.body.copy(color = androidx.compose.ui.graphics.Color.Black)) }
        Text("Mach counts down, records, coaches your pace and stops by itself.",
            style = Hud.footnote.copy(color = Hud.Tertiary), modifier = Modifier.padding(top = 6.dp))
    }
}

/**
 * The live take: 3-2-1 countdown, then recording for the shot's length with a pace coach that
 * compares the drone's real climb rate to the recipe. Calls [onRecord] to start/stop recording.
 */
@Composable
fun ShotTake(shot: Shot, climb: Float, onRecord: (Boolean) -> Unit, onExit: () -> Unit, modifier: Modifier = Modifier) {
    val liveClimb by rememberUpdatedState(climb)
    var count by remember(shot) { mutableIntStateOf(3) }
    var elapsed by remember(shot) { mutableFloatStateOf(0f) }
    var finished by remember(shot) { mutableStateOf(false) }
    var goodTime by remember(shot) { mutableFloatStateOf(0f) }

    LaunchedEffect(shot) {
        while (count > 0) { delay(1000); count-- }
        onRecord(true)
        while (elapsed < shot.seconds) {
            delay(100); elapsed += 0.1f
            if (pace(shot, liveClimb).second) goodTime += 0.1f
        }
        onRecord(false)
        finished = true
    }

    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        if (count > 0) {
            Text("$count", style = Hud.display.copy(fontSize = 96.sp))
            Text(shot.title, style = Hud.title.copy(color = Hud.Secondary))
            Spacer(Modifier.height(4.dp))
            Text(shot.steps.first(), style = Hud.footnote)
        } else {
            Card(Modifier.width(280.dp), radius = 18.dp) {
                Column(Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(shot.title, style = Hud.title.copy(fontSize = 15.sp), modifier = Modifier.weight(1f))
                        Text(if (finished) "Done" else "Cancel", style = Hud.body.copy(color = Hud.Blue),
                            modifier = Modifier.clickableNoRipple { if (!finished) onRecord(false); onExit() }.padding(4.dp))
                    }
                    Spacer(Modifier.height(8.dp))
                    if (!finished) {
                        val (hint, ok) = pace(shot, climb)
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Dot(if (ok) Hud.Green else Hud.Orange, 9.dp)
                            Text(hint, style = Hud.body)
                        }
                        Spacer(Modifier.height(10.dp))
                        Box(Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)).background(Hud.Fill)) {
                            Box(Modifier.fillMaxWidth((elapsed / shot.seconds).coerceIn(0f, 1f)).height(4.dp)
                                .clip(RoundedCornerShape(2.dp)).background(Hud.Red))
                        }
                        Text("%.0f s left".format(shot.seconds - elapsed), style = Hud.footnote, modifier = Modifier.padding(top = 4.dp))
                    } else {
                        val score = (goodTime / shot.seconds * 100).toInt().coerceIn(0, 100)
                        Text("Smoothness $score%", style = Hud.display.copy(fontSize = 28.sp, color = if (score >= 70) Hud.Green else Hud.Orange))
                        Text(if (score >= 70) "Clean take. Saved to Movies/Mach." else "Saved. Try a gentler, steadier stick next time.",
                            style = Hud.footnote)
                    }
                }
            }
        }
    }
}

/** Compares the live climb rate to the recipe. Returns (hint, onTarget). */
private fun pace(shot: Shot, climb: Float): Pair<String, Boolean> {
    val target = shot.climb
    return if (target == null) {
        when {
            climb > 0.25f -> "Drifting up: ease the throttle" to false
            climb < -0.25f -> "Sinking: a touch more throttle" to false
            else -> "Height steady · good" to true
        }
    } else {
        val diff = climb - target
        when {
            diff > 0.25f -> (if (target > 0) "Slower climb" else "Too fast, descend slower") to false
            diff < -0.25f -> (if (target > 0) "Climb a bit faster" else "Descend a bit more") to false
            else -> "Perfect pace" to true
        }
    }
}

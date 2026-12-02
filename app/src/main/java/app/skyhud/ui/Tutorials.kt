package app.skyhud.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Height
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Straighten
import androidx.compose.material.icons.rounded.ViewQuilt
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlin.math.abs

// ====================================================================== welcome tour

private data class Page(val icon: ImageVector, val title: String, val body: String)

private val pages = listOf(
    Page(Icons.Rounded.Bolt, "Welcome to Mach",
        "A flight display for your Lifelong drone: live video, real altitude and battery from the drone, and lossless recording."),
    Page(Icons.Rounded.Wifi, "Connect",
        "Turn the drone on. On your phone, join the Wi-Fi called NOT_… and tap “stay connected” if Android says there's no internet. Open Mach and the dot at the top left turns green."),
    Page(Icons.Rounded.ViewQuilt, "Read the screen",
        "Top left: link quality. Top centre: the time. Top right: drone and remote battery, and time left. Left: altitude with a 60-second graph. Right edge: altitude scale, with your limit in orange."),
    Page(Icons.Rounded.Movie, "Capture",
        "Bottom centre: photo and record. The remote's buttons work too. Turn on Cinematic mode for a widescreen, colour-graded copy of every video. Files go to Pictures/Mach and Movies/Mach."),
    Page(Icons.Rounded.Straighten, "Calibrate altitude once",
        "In Settings, tap Zero while the drone sits on the ground. Then hover next to something you know the height of and pick the unit that makes the number match."),
    Page(Icons.Rounded.Shield, "Fly safe",
        "Fun flying with a nano drone (250 g or less) needs no licence in India, but only in green zones: check the Digital Sky map first. Airports like Jewar are red zones. Keep it in sight, about 20 m away, and away from people, roads and windows."),
)

@Composable
fun Onboarding(onDone: () -> Unit) {
    var i by remember { mutableIntStateOf(0) }
    Box(Modifier.fillMaxSize().background(Hud.Bg), contentAlignment = Alignment.Center) {
        Row(Modifier.widthIn(max = 640.dp).padding(28.dp), verticalAlignment = Alignment.CenterVertically) {
            AnimatedContent(
                i, label = "page", modifier = Modifier.weight(1f),
                transitionSpec = {
                    val dir = if (targetState > initialState) 1 else -1
                    (fadeIn() + slideInHorizontally { it / 6 * dir }) togetherWith (fadeOut() + slideOutHorizontally { -it / 6 * dir })
                },
            ) { idx ->
                val p = pages[idx]
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(84.dp).clip(RoundedCornerShape(22.dp)).background(Hud.Fill), contentAlignment = Alignment.Center) {
                        Icon(p.icon, null, tint = Hud.Primary, modifier = Modifier.size(42.dp))
                    }
                    Spacer(Modifier.width(26.dp))
                    Column {
                        Text(p.title, style = Hud.display.copy(fontSize = 28.sp, letterSpacing = (-0.5).sp))
                        Spacer(Modifier.height(8.dp))
                        Text(p.body, style = Hud.body.copy(color = Hud.Secondary, fontSize = 14.sp, lineHeight = 20.sp))
                    }
                }
            }
        }
        // dots + buttons
        Row(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(horizontal = 28.dp, vertical = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(if (i == 0) "Skip" else "Back", style = Hud.body.copy(color = Hud.Secondary),
                modifier = Modifier.clickableNoRipple { if (i == 0) onDone() else i-- }.padding(8.dp))
            Spacer(Modifier.weight(1f))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                pages.indices.forEach { k ->
                    Box(Modifier.size(if (k == i) 7.dp else 6.dp).clip(CircleShape).background(if (k == i) Hud.Primary else Hud.Tertiary))
                }
            }
            Spacer(Modifier.weight(1f))
            Box(
                Modifier.clip(RoundedCornerShape(50)).background(Hud.Primary)
                    .clickable { if (i == pages.lastIndex) onDone() else i++ }
                    .padding(horizontal = 20.dp, vertical = 9.dp),
            ) { Text(if (i == pages.lastIndex) "Start flying" else "Next", style = Hud.body.copy(color = Color.Black)) }
        }
    }
}

// ====================================================================== flight school

enum class Drill(val title: String, val goal: String, val icon: ImageVector) {
    HOVER("Hover hold", "Hold your height within ±0.3 m for 20 s", Icons.Rounded.Height),
    STEP("Step up, step down", "Climb 2 m, hold 5 s, come back down, hold 5 s", Icons.Rounded.Straighten),
    SMOOTH("Smooth climb", "Climb 3 m without going faster than 0.8 m/s", Icons.Rounded.Speed),
}

/** Live drill checker. Feeds on the smoothed altitude and climb rate; shows a small card. */
@Composable
fun DrillCard(drill: Drill, altitude: Float?, climb: Float, onExit: () -> Unit, modifier: Modifier = Modifier) {
    val liveAlt by rememberUpdatedState(altitude)
    val liveClimb by rememberUpdatedState(climb)
    var base by remember(drill) { mutableStateOf<Float?>(null) }
    var stage by remember(drill) { mutableIntStateOf(0) }
    var held by remember(drill) { mutableFloatStateOf(0f) }
    var msg by remember(drill) { mutableStateOf("Take off and settle at about 1–2 m") }
    var done by remember(drill) { mutableStateOf(false) }
    var failed by remember(drill) { mutableStateOf(false) }
    var progress by remember(drill) { mutableFloatStateOf(0f) }

    LaunchedEffect(drill) {
        while (!done) {
            delay(100)
            val a = liveAlt ?: continue
            val climb = liveClimb
            if (base == null) {
                if (a > 0.5f && abs(climb) < 0.2f) { base = a; msg = "Go" }
                continue
            }
            val b = base!!
            when (drill) {
                Drill.HOVER -> {
                    if (abs(a - b) <= 0.3f) { held += 0.1f; msg = "Hold it… ${"%.0f".format(20 - held)} s" }
                    else { held = 0f; msg = if (a > b) "Too high, come down a little" else "Too low, go up a little" }
                    progress = held / 20f
                    if (held >= 20f) done = true
                }
                Drill.STEP -> {
                    val target = if (stage < 2) b + 2f else b
                    val near = abs(a - target) <= 0.35f
                    when (stage) {
                        0 -> { msg = "Climb to ${"%.1f".format(target)} m"; if (near) stage = 1 }
                        1 -> { if (near) held += 0.1f else held = 0f; msg = "Hold up here… ${"%.0f".format(5 - held)} s"; if (held >= 5f) { stage = 2; held = 0f } }
                        2 -> { msg = "Come back down to ${"%.1f".format(target)} m"; if (near) stage = 3 }
                        3 -> { if (near) held += 0.1f else held = 0f; msg = "Hold… ${"%.0f".format(5 - held)} s"; if (held >= 5f) done = true }
                    }
                    progress = (stage + (if (stage % 2 == 1) held / 5f else 0f)) / 4f
                }
                Drill.SMOOTH -> {
                    if (climb > 0.8f) { failed = true; done = true; msg = "Too fast (${"%.1f".format(climb)} m/s)" }
                    else { msg = "Climb gently… ${"%.1f".format(a - b)} / 3 m"; progress = ((a - b) / 3f).coerceIn(0f, 1f) }
                    if (a - b >= 3f) done = true
                }
            }
        }
        if (!failed) msg = "Nailed it"
    }

    Card(modifier.width(260.dp), radius = 18.dp) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(drill.icon, null, tint = Hud.Accent, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(drill.title, style = Hud.title.copy(fontSize = 15.sp), modifier = Modifier.weight(1f))
                Text("End", style = Hud.body.copy(color = Hud.Blue), modifier = Modifier.clickableNoRipple(onExit).padding(4.dp))
            }
            Spacer(Modifier.height(6.dp))
            Text(msg, style = Hud.body.copy(color = when { failed -> Hud.Red; done -> Hud.Green; else -> Hud.Primary }))
            Spacer(Modifier.height(10.dp))
            Box(Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)).background(Hud.Fill)) {
                Box(Modifier.fillMaxWidth(progress.coerceIn(0f, 1f)).height(4.dp).clip(RoundedCornerShape(2.dp))
                    .background(if (failed) Hud.Red else Hud.Green))
            }
            if (done) {
                Spacer(Modifier.height(10.dp))
                Text(if (failed) "Try again" else "Done", style = Hud.body.copy(color = Hud.Blue),
                    modifier = Modifier.clickableNoRipple(onExit))
            }
        }
    }
}

@Composable
fun LearnPanel(
    onShot: (Shot) -> Unit,
    onDrill: (Drill) -> Unit,
    onTour: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var detail by remember { mutableStateOf<Shot?>(null) }
    SidePanel("Learn", onClose, modifier) {
        val d = detail
        if (d != null) {
            ShotDetail(d, onStart = { onShot(d) }, onBack = { detail = null })
            return@SidePanel
        }
        SectionHeader("Shots")
        ShotLibrary { detail = it }
        Text(
            "Pick a shot, read the 3 steps, tap Start. Mach records and coaches your pace.",
            style = Hud.footnote.copy(color = Hud.Tertiary), modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
        )
        SectionHeader("Flying drills")
        Card(Modifier.padding(horizontal = 10.dp).fillMaxWidth(), radius = 12.dp) {
            Column {
                Drill.entries.forEachIndexed { i, dr ->
                    Row(
                        Modifier.fillMaxWidth().clickable { onDrill(dr) }.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(dr.icon, null, tint = Hud.Accent, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(dr.title, style = Hud.body)
                            Text(dr.goal, style = Hud.footnote)
                        }
                        Text("›", style = Hud.title.copy(color = Hud.Tertiary))
                    }
                    if (i < Drill.entries.lastIndex) RowDivider()
                }
            }
        }
        SectionHeader("Guide")
        Card(Modifier.padding(horizontal = 10.dp).fillMaxWidth(), radius = 12.dp) {
            ListRow("Replay welcome tour") {
                Text("Open", style = Hud.body.copy(color = Hud.Blue), modifier = Modifier.clickableNoRipple(onTour).padding(4.dp))
            }
        }
    }
}

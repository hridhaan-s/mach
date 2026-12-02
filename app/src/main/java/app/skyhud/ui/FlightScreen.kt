package app.skyhud.ui

import android.graphics.SurfaceTexture
import android.os.Build
import android.view.Surface
import android.view.TextureView
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.FlightTakeoff
import androidx.compose.material.icons.rounded.GridOn
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import app.skyhud.data.LinkState
import app.skyhud.data.LinkStats
import app.skyhud.data.Telemetry
import app.skyhud.video.Cinematic
import app.skyhud.video.Enhance
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class Panel { NONE, DIAGNOSTICS, SETTINGS, LEARN }

@Composable
fun FlightScreen(vm: FlightViewModel) {
    val source by vm.source.collectAsState()
    val link = vm.link
    val tel by link.telemetry.collectAsState()
    val stats by link.stats.collectAsState()
    val d by vm.derived.collectAsState()
    val s by vm.settings.collectAsState()
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val textureRef = remember { mutableStateOf<TextureView?>(null) }
    var panel by remember { mutableStateOf(Panel.NONE) }
    var flash by remember { mutableStateOf(false) }
    var chrome by remember { mutableStateOf(true) }      // tap video to hide / show the HUD
    var shot by remember { mutableStateOf<Shot?>(null) }
    var drill by remember { mutableStateOf<Drill?>(null) }
    var tour by remember { mutableStateOf(false) }
    var gallery by remember { mutableStateOf(false) }
    val cine = s.cinematic || shot != null

    fun snap() {
        val tv = textureRef.value
        if (source == Source.DEMO || tv == null || !tv.isAvailable) { vm.flash("Photos need the drone feed"); return }
        val bmp = tv.getBitmap(stats.width.takeIf { it > 0 } ?: 1280, stats.height.takeIf { it > 0 } ?: 720) ?: return
        flash = true
        scope.launch {
            val ok = withContext(Dispatchers.Default) { Enhance.savePhoto(ctx, bmp, s.enhance) }
            vm.photoSaved(ok)
        }
    }
    LaunchedEffect(flash) { if (flash) { kotlinx.coroutines.delay(120); flash = false } }

    // The remote's buttons: every change in the event counters is one press.
    var lastPhoto by remember { mutableStateOf(tel.photoEvent) }
    var lastVideo by remember { mutableStateOf(tel.videoEvent) }
    LaunchedEffect(tel.photoEvent) { if (tel.photoEvent != lastPhoto) { lastPhoto = tel.photoEvent; snap() } }
    LaunchedEffect(tel.videoEvent) { if (tel.videoEvent != lastVideo) { lastVideo = tel.videoEvent; vm.toggleRecord() } }

    Box(Modifier.fillMaxSize().background(Hud.Bg)) {
        // ---------- video ----------
        val fx = Modifier.fillMaxSize()
            .graphicsLayer {
                if (Build.VERSION.SDK_INT >= 31) renderEffect = when {
                    cine -> Cinematic.liveEffect().asComposeRenderEffect()
                    s.enhance -> Enhance.liveEffect().asComposeRenderEffect()
                    else -> null
                }
            }
            .pointerInput(Unit) { detectTapGestures { chrome = !chrome } }
        if (source == Source.DRONE) DroneVideo(vm, fx) { textureRef.value = it } else DemoCamera(vm, fx)

        if (chrome && !cine) HudOverlay(d.altitudeM, s.grid, s.altLimitM)
        if (cine) Letterbox(showGrid = s.grid || shot != null)

        // shutter flash
        AnimatedVisibility(flash, enter = fadeIn(tween(40)), exit = fadeOut(tween(220))) {
            Box(Modifier.fillMaxSize().background(Color(0x66FFFFFF)))
        }

        // ---------- top status ----------
        if (chrome) Row(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LinkCapsule(stats, source)
            Spacer(Modifier.weight(1f))
            Clock()
            if (d.recording) { Spacer(Modifier.width(8.dp)); RecCapsule(d.recSeconds) }
            Spacer(Modifier.weight(1f))
            PowerCapsule(tel, d)
        }

        // ---------- alert banner ----------
        AnimatedVisibility(
            d.alert != null, Modifier.align(Alignment.TopCenter).padding(top = 58.dp),
            enter = fadeIn() + slideInVertically { -it / 2 }, exit = fadeOut() + slideOutVertically { -it / 2 },
        ) {
            val a = d.alert
            if (a != null) AlertBanner(a)
        }

        // ---------- instruments ----------
        if (chrome && shot == null) Column(
            Modifier.align(Alignment.CenterStart).padding(start = 20.dp, top = 30.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            AltitudeCard(d, s)
            Card(Modifier.width(176.dp), radius = 14.dp) {
                Row(Modifier.padding(horizontal = 14.dp, vertical = 9.dp)) {
                    Box(Modifier.weight(1f)) { Stat("Flight", mmss(d.flightSeconds)) }
                    Box(Modifier.weight(1f)) { Stat("Max", "%.1f".format(d.maxAltM * if (s.feet) 3.28084f else 1f), if (s.feet) "ft" else "m") }
                }
            }
        }

        // ---------- bottom controls ----------
        if (chrome && shot == null) Row(
            Modifier.align(Alignment.BottomStart).padding(start = 20.dp, bottom = 18.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            GlassButton(if (source == Source.DRONE) Icons.Rounded.FlightTakeoff else Icons.Rounded.PhoneAndroid,
                "Source", tint = if (source == Source.DEMO) Hud.Accent else Hud.Primary) { vm.switchSource() }
            GlassButton(Icons.Rounded.AutoAwesome, "Enhance", active = s.enhance) { vm.edit { it.copy(enhance = !it.enhance) } }
            GlassButton(Icons.Rounded.GridOn, "Grid", active = s.grid) { vm.edit { it.copy(grid = !it.grid) } }
            GlassButton(Icons.Rounded.Movie, "Cinematic", active = s.cinematic) { vm.edit { it.copy(cinematic = !it.cinematic) } }
        }
        if (chrome && shot == null) Row(
            Modifier.align(Alignment.BottomCenter).padding(bottom = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(22.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            GlassButton(Icons.Rounded.CameraAlt, "Photo", size = 46.dp) { snap() }
            RecordButton(d.recording) { vm.toggleRecord() }
            LastShotThumb(key = d.photos to d.recording) { gallery = true }
        }
        if (chrome && shot == null) Row(
            Modifier.align(Alignment.BottomEnd).padding(end = 20.dp, bottom = 18.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            GlassButton(Icons.Rounded.School, "Learn", active = panel == Panel.LEARN) {
                panel = if (panel == Panel.LEARN) Panel.NONE else Panel.LEARN
            }
            GlassButton(Icons.Rounded.Insights, "Diagnostics", active = panel == Panel.DIAGNOSTICS) {
                panel = if (panel == Panel.DIAGNOSTICS) Panel.NONE else Panel.DIAGNOSTICS
            }
            GlassButton(Icons.Rounded.Tune, "Settings", active = panel == Panel.SETTINGS) {
                panel = if (panel == Panel.SETTINGS) Panel.NONE else Panel.SETTINGS
            }
        }

        // ---------- empty state ----------
        if (chrome && shot == null && source == Source.DRONE && stats.state != LinkState.CONNECTED && panel == Panel.NONE) {
            Card(Modifier.align(Alignment.Center), radius = 20.dp) {
                Column(Modifier.padding(horizontal = 24.dp, vertical = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Rounded.Wifi, null, tint = Hud.Secondary, modifier = Modifier.size(26.dp))
                    Spacer(Modifier.height(6.dp))
                    Text(if (stats.state == LinkState.LOST) "Signal lost" else "Waiting for drone", style = Hud.title)
                    Spacer(Modifier.height(2.dp))
                    Text(
                        if (stats.state == LinkState.LOST) "Move closer, or check the drone is on"
                        else "Join the Wi-Fi network starting with NOT_",
                        style = Hud.footnote,
                    )
                }
            }
        }

        // ---------- panels ----------
        AnimatedVisibility(
            panel != Panel.NONE, Modifier.align(Alignment.CenterEnd).padding(top = 12.dp, bottom = 12.dp, end = 12.dp),
            enter = fadeIn() + slideInHorizontally { it / 3 }, exit = fadeOut() + slideOutHorizontally { it / 3 },
        ) {
            when (panel) {
                Panel.DIAGNOSTICS -> DiagnosticsPanel(stats, tel, d, s, source, onClose = { panel = Panel.NONE })
                Panel.SETTINGS -> SettingsPanel(vm, s, onTour = { panel = Panel.NONE; tour = true }, onClose = { panel = Panel.NONE })
                Panel.LEARN -> LearnPanel(
                    onShot = { panel = Panel.NONE; drill = null; shot = it; chrome = true },
                    onDrill = { panel = Panel.NONE; shot = null; drill = it },
                    onTour = { panel = Panel.NONE; tour = true },
                    onClose = { panel = Panel.NONE },
                )
                Panel.NONE -> {}
            }
        }

        // ---------- guided shot ----------
        shot?.let { sh ->
            ShotTake(
                sh, d.climbMps,
                onRecord = { on -> if (on != vm.recorder.isRecording) vm.toggleRecord() },
                onExit = { shot = null },
                modifier = Modifier.align(Alignment.Center),
            )
        }
        drill?.let { dr ->
            DrillCard(dr, d.altitudeM, d.climbMps, onExit = { drill = null },
                modifier = Modifier.align(Alignment.TopCenter).padding(top = 64.dp))
        }

        // ---------- toast ----------
        AnimatedVisibility(d.toast != null, Modifier.align(Alignment.BottomCenter).padding(bottom = 92.dp), enter = fadeIn(), exit = fadeOut()) {
            Capsule { Text(d.toast ?: "", style = Hud.body) }
        }

        if (tour) Onboarding { tour = false }
        if (gallery) GalleryScreen { gallery = false }
    }
}

/** 2.39:1 bars over the video, with an optional thirds grid inside the picture area. */
@Composable
private fun Letterbox(showGrid: Boolean) {
    Canvas(Modifier.fillMaxSize()) {
        val picH = minOf(size.height, size.width / Cinematic.ASPECT)
        val bar = (size.height - picH) / 2f
        if (bar > 0f) {
            drawRect(Color.Black, size = Size(size.width, bar))
            drawRect(Color.Black, topLeft = Offset(0f, size.height - bar), size = Size(size.width, bar))
        }
        if (showGrid) {
            val c = Color(0x40FFFFFF); val w = 0.75.dp.toPx()
            for (i in 1..2) {
                val x = size.width * i / 3f; val y = bar + picH * i / 3f
                drawLine(c, Offset(x, bar), Offset(x, bar + picH), w)
                drawLine(c, Offset(0f, y), Offset(size.width, y), w)
            }
        }
    }
}

// ------------------------------------------------------------------ instrument pieces

/** Phone's local time, following the 12/24-hour system setting. Updates on the minute. */
@Composable
private fun Clock() {
    val ctx = LocalContext.current
    var now by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis()
            kotlinx.coroutines.delay(1000 - now % 1000)
        }
    }
    val pattern = if (android.text.format.DateFormat.is24HourFormat(ctx)) "HH:mm" else "h:mm"
    val time = java.text.SimpleDateFormat(pattern, java.util.Locale.getDefault()).format(java.util.Date(now))
    val phone = remember(now / 30_000) {
        val i = ctx.registerReceiver(null, android.content.IntentFilter(android.content.Intent.ACTION_BATTERY_CHANGED))
        val lvl = i?.getIntExtra(android.os.BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val sc = i?.getIntExtra(android.os.BatteryManager.EXTRA_SCALE, 100) ?: 100
        if (lvl >= 0) lvl * 100 / sc else null
    }
    val shadow = androidx.compose.ui.graphics.Shadow(Color(0x99000000), blurRadius = 8f)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(time, style = Hud.title.copy(fontSize = 19.sp, shadow = shadow))
        phone?.let {
            Spacer(Modifier.width(8.dp))
            Icon(Icons.Rounded.PhoneAndroid, null, tint = Hud.Secondary, modifier = Modifier.size(13.dp))
            Text("$it%", style = Hud.footnote.copy(color = if (it <= 15) Hud.Red else Hud.Secondary, shadow = shadow))
        }
    }
}

@Composable
private fun AltitudeCard(d: Derived, s: Settings) {
    val k = if (s.feet) 3.28084f else 1f
    val u = if (s.feet) "ft" else "m"
    val a = d.altitudeM
    val col = when { a == null -> Hud.Tertiary; a > s.altLimitM -> Hud.Red; a > s.altLimitM * 0.85f -> Hud.Orange; else -> Hud.Primary }
    Card(Modifier.width(176.dp)) {
        Column(Modifier.padding(start = 14.dp, end = 14.dp, top = 10.dp, bottom = 10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("ALTITUDE", style = Hud.caption, modifier = Modifier.weight(1f))
                Text("LIMIT ${s.altLimitM.toInt()} m", style = Hud.caption.copy(color = Hud.Tertiary))
            }
            Row(verticalAlignment = Alignment.Bottom) {
                Text(a?.let { "%.1f".format(it * k) } ?: "––", style = Hud.display.copy(color = col))
                Spacer(Modifier.width(3.dp))
                Text(u, style = Hud.title.copy(color = Hud.Secondary), modifier = Modifier.padding(bottom = 7.dp))
                Spacer(Modifier.weight(1f))
                ClimbIndicator(d.climbMps, Modifier.padding(bottom = 9.dp))
            }
            Sparkline(d.altHistory, Hud.Accent, Modifier.fillMaxWidth().height(26.dp), minRange = 1f)
        }
    }
}

@Composable
private fun ClimbIndicator(v: Float, modifier: Modifier) {
    val arrow = when { v > 0.1f -> "↑"; v < -0.1f -> "↓"; else -> "·" }
    Text("$arrow %.1f".format(kotlin.math.abs(v)), style = Hud.footnote.copy(color = Hud.Secondary), modifier = modifier)
}

@Composable
private fun LinkCapsule(stats: LinkStats, source: Source) {
    val (label, color) = when {
        source == Source.DEMO -> "Demo" to Hud.Accent
        stats.state == LinkState.CONNECTED -> "Live" to Hud.Green
        stats.state == LinkState.LOST -> "Lost" to Hud.Red
        stats.state == LinkState.SEARCHING -> "Searching" to Hud.Orange
        else -> "Offline" to Hud.Tertiary
    }
    Capsule {
        Dot(color)
        Text(label, style = Hud.body)
        if (stats.state == LinkState.CONNECTED) {
            Sep()
            Text(if (stats.height > 0) "${stats.height}p ${stats.fps.toInt()}" else "–", style = Hud.footnote)
            Sep()
            Text("%.1f Mb/s".format(stats.kbps / 1000f), style = Hud.footnote)
            if (source == Source.DRONE) {
                Sep()
                Text("%.0f%% loss".format(stats.loss * 100), style = Hud.footnote.copy(color = if (stats.loss > 0.1f) Hud.Orange else Hud.Secondary))
            }
        }
    }
}

@Composable
private fun PowerCapsule(tel: Telemetry, d: Derived) {
    Capsule {
        BatteryGlyph(tel.batteryPct)
        Text(tel.batteryPct?.let { "$it%" } ?: "–", style = Hud.body)
        Sep()
        Icon(Icons.Rounded.SportsEsports, null, tint = Hud.Secondary, modifier = Modifier.size(15.dp))
        Text(tel.remoteBatteryPct?.let { "$it%" } ?: "–", style = Hud.footnote)
        d.minutesLeft?.let {
            Sep()
            Text("~$it min", style = Hud.footnote.copy(color = if (it < 2) Hud.Red else Hud.Secondary))
        }
    }
}

/** iOS-style battery glyph. */
@Composable
private fun BatteryGlyph(pct: Int?) {
    val p = (pct ?: 0) / 100f
    val fill = when { pct == null -> Hud.Tertiary; pct <= 20 -> Hud.Red; else -> Hud.Primary }
    Canvas(Modifier.width(24.dp).height(11.dp)) {
        val w = size.width - 2.dp.toPx()
        val r = CornerRadius(3.dp.toPx())
        drawRoundRect(Hud.Secondary, size = Size(w, size.height), cornerRadius = r, style = Stroke(1.dp.toPx()))
        val inset = 2.dp.toPx()
        drawRoundRect(fill, topLeft = Offset(inset, inset), size = Size((w - inset * 2) * p.coerceIn(0f, 1f), size.height - inset * 2), cornerRadius = CornerRadius(1.5.dp.toPx()))
        drawRoundRect(Hud.Secondary, topLeft = Offset(w + 0.5.dp.toPx(), size.height * 0.33f), size = Size(1.5.dp.toPx(), size.height * 0.34f), cornerRadius = CornerRadius(1f))
    }
}

@Composable
private fun RecCapsule(seconds: Int) {
    val a by rememberInfiniteTransition(label = "rec").animateFloat(1f, 0.3f, infiniteRepeatable(tween(700), RepeatMode.Reverse), label = "a")
    Row(
        Modifier.clip(RoundedCornerShape(8.dp)).background(Hud.Red).padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Dot(Color.White.copy(alpha = a), 6.dp)
        Spacer(Modifier.width(6.dp))
        Text(hmmss(seconds), style = Hud.body)
    }
}

@Composable
private fun AlertBanner(a: Alert) {
    val c = when (a.severity) { Severity.INFO -> Hud.Blue; Severity.CAUTION -> Hud.Orange; Severity.WARNING -> Hud.Red }
    Row(
        Modifier.clip(RoundedCornerShape(50)).background(Hud.Material)
            .border(1.dp, c.copy(alpha = 0.8f), RoundedCornerShape(50))
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Dot(c, 8.dp)
        Spacer(Modifier.width(8.dp))
        Text(a.text, style = Hud.body)
    }
}

/** Apple camera-style record button: white ring, red disc that becomes a rounded square while recording. */
@Composable
private fun RecordButton(recording: Boolean, onClick: () -> Unit) {
    val inner by animateDpAsState(if (recording) 24.dp else 50.dp, label = "inner")
    val corner by animateDpAsState(if (recording) 6.dp else 25.dp, label = "corner")
    Box(
        Modifier.size(64.dp).border(3.dp, Color.White, CircleShape)
            .clickable(remember { MutableInteractionSource() }, null, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Box(Modifier.size(inner).clip(RoundedCornerShape(corner)).background(Hud.Red)) }
}

// ------------------------------------------------------------------ video surfaces

@Composable
private fun DroneVideo(vm: FlightViewModel, modifier: Modifier, onTexture: (TextureView) -> Unit) {
    AndroidView(
        modifier = modifier,
        factory = { c ->
            TextureView(c).apply {
                onTexture(this)
                surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                    var surface: Surface? = null
                    override fun onSurfaceTextureAvailable(st: SurfaceTexture, w: Int, h: Int) {
                        surface = Surface(st).also { vm.drone.start(it) }
                    }
                    override fun onSurfaceTextureSizeChanged(st: SurfaceTexture, w: Int, h: Int) {}
                    override fun onSurfaceTextureDestroyed(st: SurfaceTexture): Boolean {
                        vm.drone.stop(); surface?.release(); return true
                    }
                    override fun onSurfaceTextureUpdated(st: SurfaceTexture) {}
                }
            }
        },
    )
}

@Composable
private fun DemoCamera(vm: FlightViewModel, modifier: Modifier) {
    val ctx = LocalContext.current
    val owner = LocalLifecycleOwner.current
    DisposableEffect(Unit) {
        vm.demo.start(null)
        onDispose { vm.demo.stop() }
    }
    val granted = ContextCompat.checkSelfPermission(ctx, android.Manifest.permission.CAMERA) ==
        android.content.pm.PackageManager.PERMISSION_GRANTED
    if (!granted) {
        Box(modifier, contentAlignment = Alignment.Center) { Text("Demo mode needs camera permission", style = Hud.body) }
        return
    }
    AndroidView(modifier = modifier, factory = { c ->
        PreviewView(c).apply {
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
            val future = ProcessCameraProvider.getInstance(c)
            future.addListener({
                val provider = future.get()
                val preview = Preview.Builder().build().also { it.surfaceProvider = surfaceProvider }
                provider.unbindAll()
                provider.bindToLifecycle(owner, CameraSelector.DEFAULT_BACK_CAMERA, preview)
            }, ContextCompat.getMainExecutor(c))
        }
    })
}

private fun mmss(s: Int) = "%02d:%02d".format(s / 60, s % 60)
private fun hmmss(s: Int) = "%02d:%02d:%02d".format(s / 3600, (s / 60) % 60, s % 60)

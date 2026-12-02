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
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.Grid4x4
import androidx.compose.material.icons.outlined.Videocam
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import app.skyhud.data.LinkState
import app.skyhud.video.Enhance
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun FlightScreen(vm: FlightViewModel) {
    val source by vm.source.collectAsState()
    val link = vm.link
    val tel by link.telemetry.collectAsState()
    val stats by link.stats.collectAsState()
    val d by vm.derived.collectAsState()
    val grid by vm.showGrid.collectAsState()
    val enhance by vm.enhance.collectAsState()
    val limit by vm.altLimitM.collectAsState()
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val textureRef = remember { mutableStateOf<TextureView?>(null) }

    fun snap() {
        val tv = textureRef.value
        if (source == Source.DEMO || tv == null || !tv.isAvailable) { vm.flash("Photos work with the drone feed"); return }
        val bmp = tv.getBitmap(stats.width.takeIf { it > 0 } ?: 1280, stats.height.takeIf { it > 0 } ?: 720) ?: return
        scope.launch {
            val ok = withContext(Dispatchers.Default) { Enhance.savePhoto(ctx, bmp, enhance) }
            vm.flash(if (ok) "Photo saved to Pictures/Mach" else "Couldn't save photo")
        }
    }

    // The remote's buttons: every change in the event counters is one press.
    var lastPhoto by remember { mutableStateOf(tel.photoEvent) }
    var lastVideo by remember { mutableStateOf(tel.videoEvent) }
    LaunchedEffect(tel.photoEvent) { if (tel.photoEvent != lastPhoto) { lastPhoto = tel.photoEvent; snap() } }
    LaunchedEffect(tel.videoEvent) { if (tel.videoEvent != lastVideo) { lastVideo = tel.videoEvent; vm.toggleRecord() } }

    Box(Modifier.fillMaxSize().background(Hud.Bg)) {
        // ---------- video ----------
        val fx = Modifier.fillMaxSize().graphicsLayer {
            if (enhance && Build.VERSION.SDK_INT >= 31) renderEffect = Enhance.liveEffect().asComposeRenderEffect()
        }
        if (source == Source.DRONE) {
            DroneVideo(vm, fx) { textureRef.value = it }
        } else {
            DemoCamera(fx)
        }

        // ---------- line art ----------
        HudOverlay(tel.altitudeM, d.climbMps, grid, limit)

        // ---------- top bar ----------
        Row(
            Modifier.align(Alignment.TopCenter).padding(top = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LinkChip(stats.state, source)
            Chip(if (tel.armed) "ARMED" else "LOCKED", if (tel.armed) Hud.Amber else Hud.LineDim)
            if (tel.returningHome) Chip("RTH", Hud.Red)
            Chip("${stats.width}×${stats.height} · ${stats.fps.toInt()} FPS", Hud.LineDim)
            Chip("SIG ${(stats.quality * 100).toInt()}%", qualityColor(stats.quality))
            if (d.recording) RecChip(d.recSeconds)
        }

        // ---------- left column: power + flight ----------
        Column(
            Modifier.align(Alignment.CenterStart).padding(start = 30.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Gauge("DRONE BAT", tel.batteryPct)
            Gauge("REMOTE", tel.remoteBatteryPct)
            Glass {
                Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                    Text("FLIGHT", style = Hud.label)
                    Text(mmss(d.flightSeconds), style = Hud.mid)
                    Spacer(Modifier.height(4.dp))
                    Text("MAX ALT", style = Hud.label)
                    Text("%.1f m".format(d.maxAltM), style = Hud.mid)
                    Spacer(Modifier.height(4.dp))
                    Text("TIME LEFT", style = Hud.label)
                    Text(d.minutesLeft?.let { "~$it min" } ?: "--", style = Hud.mid.copy(color = if ((d.minutesLeft ?: 99) < 2) Hud.Red else Hud.Text))
                }
            }
        }

        // ---------- big altitude readout ----------
        Glass(Modifier.align(Alignment.CenterEnd).padding(end = 120.dp)) {
            Column(Modifier.padding(horizontal = 14.dp, vertical = 8.dp), horizontalAlignment = Alignment.End) {
                Text("ALT", style = Hud.label)
                val a = tel.altitudeM
                val col = when { a == null -> Hud.TextDim; a > limit -> Hud.Red; a > limit * 0.85f -> Hud.Amber; else -> Hud.Text }
                Text(a?.let { "%.1f".format(it) } ?: "--.-", style = Hud.big.copy(color = col))
                Text("m", style = Hud.small)
            }
        }

        // ---------- bottom left: toggles ----------
        Row(
            Modifier.align(Alignment.BottomStart).padding(start = 30.dp, bottom = 22.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Toggle(if (source == Source.DRONE) "DRONE" else "DEMO", true) {
                link.stop()
                vm.source.value = if (source == Source.DRONE) Source.DEMO else Source.DRONE
                vm.resetFlight()
            }
            IconToggle(Icons.Outlined.AutoAwesome, "ENHANCE", enhance) { vm.enhance.value = !enhance }
            IconToggle(Icons.Outlined.Grid4x4, "GRID", grid) { vm.showGrid.value = !grid }
            Toggle("LIMIT ${limit.toInt()}m", false) {
                vm.altLimitM.value = when (limit.toInt()) { 10 -> 15f; 15 -> 20f; 20 -> 30f; else -> 10f }
            }
        }

        // ---------- bottom right: capture ----------
        Row(
            Modifier.align(Alignment.BottomEnd).padding(end = 30.dp, bottom = 18.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RoundButton(Icons.Outlined.CameraAlt, Hud.Text, 52) { snap() }
            RoundButton(Icons.Outlined.Videocam, if (d.recording) Hud.Red else Hud.Text, 64, active = d.recording) { vm.toggleRecord() }
        }

        // ---------- status note + toast ----------
        if (stats.state != LinkState.CONNECTED && source == Source.DRONE) {
            Glass(Modifier.align(Alignment.Center).padding(top = 170.dp)) {
                Text(
                    stats.note.ifEmpty { "Connect your phone to the drone's Wi-Fi (NOT_…)" },
                    style = Hud.small.copy(color = Hud.Text), modifier = Modifier.padding(12.dp, 8.dp),
                )
            }
        }
        AnimatedVisibility(d.toast != null, Modifier.align(Alignment.TopCenter).padding(top = 60.dp), enter = fadeIn(), exit = fadeOut()) {
            Glass { Text(d.toast ?: "", style = Hud.mid, modifier = Modifier.padding(14.dp, 8.dp)) }
        }
    }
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
private fun DemoCamera(modifier: Modifier) {
    val ctx = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val vm = androidx.lifecycle.viewmodel.compose.viewModel<FlightViewModel>()
    DisposableEffect(Unit) {
        vm.demo.start(null)
        onDispose { vm.demo.stop() }
    }
    val granted = ContextCompat.checkSelfPermission(ctx, android.Manifest.permission.CAMERA) ==
        android.content.pm.PackageManager.PERMISSION_GRANTED
    if (!granted) {
        Box(modifier, contentAlignment = Alignment.Center) {
            Text("Demo mode needs camera permission", style = Hud.mid)
        }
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

// ------------------------------------------------------------------ small pieces

@Composable
fun Glass(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Box(
        modifier
            .clip(RoundedCornerShape(14.dp))
            .background(Hud.Glass)
            .border(1.dp, Hud.GlassStroke, RoundedCornerShape(14.dp)),
    ) { content() }
}

@Composable
private fun Chip(text: String, color: Color) {
    Box(
        Modifier.clip(RoundedCornerShape(50)).background(Hud.Glass)
            .border(1.dp, color.copy(alpha = 0.6f), RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 4.dp),
    ) { Text(text, style = Hud.small.copy(color = color)) }
}

@Composable
private fun LinkChip(state: LinkState, source: Source) {
    val (txt, col) = when {
        source == Source.DEMO -> "DEMO" to Hud.Amber
        state == LinkState.CONNECTED -> "LINK OK" to Hud.Line
        state == LinkState.LOST -> "LINK LOST" to Hud.Red
        state == LinkState.SEARCHING -> "SEARCHING" to Hud.Amber
        else -> "NO LINK" to Hud.TextDim
    }
    Chip(txt, col)
}

@Composable
private fun RecChip(seconds: Int) {
    val blink by rememberInfiniteTransition(label = "rec").animateFloat(
        1f, 0.25f, infiniteRepeatable(tween(600), RepeatMode.Reverse), label = "a",
    )
    Row(
        Modifier.clip(RoundedCornerShape(50)).background(Hud.Glass)
            .border(1.dp, Hud.Red.copy(alpha = 0.7f), RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(Hud.Red.copy(alpha = blink)))
        Spacer(Modifier.width(6.dp))
        Text("REC ${mmss(seconds)}", style = Hud.small.copy(color = Hud.Red))
    }
}

@Composable
private fun Gauge(label: String, pct: Int?) {
    val p = pct ?: 0
    val col = when { pct == null -> Hud.TextDim; p < 20 -> Hud.Red; p < 40 -> Hud.Amber; else -> Hud.Line }
    Glass {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp).width(118.dp)) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text(label, style = Hud.label, modifier = Modifier.weight(1f))
                Text(pct?.let { "$it%" } ?: "--", style = Hud.mid.copy(color = col))
            }
            Spacer(Modifier.height(6.dp))
            Box(Modifier.fillMaxWidthCompat().height(5.dp).clip(RoundedCornerShape(3.dp)).background(Hud.LineFaint)) {
                Box(Modifier.fillMaxWidthFraction(p / 100f).height(5.dp).clip(RoundedCornerShape(3.dp)).background(col))
            }
        }
    }
}

private fun Modifier.fillMaxWidthCompat() = this.then(Modifier.width(118.dp))
private fun Modifier.fillMaxWidthFraction(f: Float) = this.then(Modifier.width((118 * f.coerceIn(0f, 1f)).dp))

@Composable
private fun Toggle(text: String, primary: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.clip(RoundedCornerShape(12.dp)).background(Hud.Glass)
            .border(1.dp, if (primary) Hud.Line.copy(alpha = 0.7f) else Hud.GlassStroke, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 9.dp),
    ) { Text(text, style = Hud.small.copy(color = if (primary) Hud.Line else Hud.Text, fontWeight = FontWeight.SemiBold)) }
}

@Composable
private fun IconToggle(icon: ImageVector, text: String, on: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.clip(RoundedCornerShape(12.dp)).background(if (on) Hud.Line.copy(alpha = 0.16f) else Hud.Glass)
            .border(1.dp, if (on) Hud.Line.copy(alpha = 0.7f) else Hud.GlassStroke, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick).padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = if (on) Hud.Line else Hud.TextDim, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text(text, style = Hud.small.copy(color = if (on) Hud.Line else Hud.TextDim, fontSize = 10.sp))
    }
}

@Composable
private fun RoundButton(icon: ImageVector, tint: Color, sizeDp: Int, active: Boolean = false, onClick: () -> Unit) {
    Box(
        Modifier.size(sizeDp.dp).clip(CircleShape)
            .background(if (active) Hud.Red.copy(alpha = 0.22f) else Hud.Glass)
            .border(2.dp, tint.copy(alpha = 0.85f), CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, null, tint = tint, modifier = Modifier.size((sizeDp * 0.42f).dp)) }
}

private fun qualityColor(q: Float) = when { q > 0.9f -> Hud.Line; q > 0.6f -> Hud.Amber; else -> Hud.Red }
private fun mmss(s: Int) = "%02d:%02d".format(s / 60, s % 60)

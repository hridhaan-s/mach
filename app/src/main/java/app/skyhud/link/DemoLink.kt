package app.skyhud.link

import android.view.Surface
import app.skyhud.data.LinkState
import app.skyhud.data.LinkStats
import app.skyhud.data.Telemetry
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.max
import kotlin.math.sin

/**
 * Fake flight so the HUD can be tried without the drone. Video comes from the phone camera
 * (drawn by the UI), telemetry is a gentle simulated climb, hover and descent.
 */
class DemoLink : DroneLink {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var job: Job? = null
    private val _telemetry = MutableStateFlow(Telemetry())
    private val _stats = MutableStateFlow(LinkStats())
    override val telemetry: StateFlow<Telemetry> = _telemetry
    override val stats: StateFlow<LinkStats> = _stats
    override var frameSink: ((ByteArray, Boolean, Long) -> Unit)? = null

    override fun start(surface: Surface?) {
        job?.cancel()
        _stats.value = LinkStats(LinkState.CONNECTED, 30f, 20f, 1f, 1280, 720, "", kbps = 3600, gop = 30, avgFrameKb = 15f, codec = "Phone camera")
        job = scope.launch {
            val t0 = System.nanoTime()
            var battery = 100f
            while (isActive) {
                val t = (System.nanoTime() - t0) / 1e9f
                val cycle = t % 60f
                val alt = when {
                    cycle < 10f -> cycle * 0.35f
                    cycle < 45f -> 3.5f + sin(t * 0.7f) * 0.25f
                    else -> max(0f, 3.5f - (cycle - 45f) * 0.25f)
                }
                battery = max(5f, battery - 0.02f)
                _telemetry.value = Telemetry(
                    altitudeM = alt,
                    batteryPct = battery.toInt(),
                    remoteBatteryPct = 100,
                    armed = cycle < 58f,
                    flyMode = 1,
                )
                delay(50)
            }
        }
    }

    override fun stop() {
        job?.cancel()
        _stats.value = LinkStats()
    }
}

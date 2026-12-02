package app.skyhud.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.skyhud.data.LinkStats
import app.skyhud.data.Telemetry
import app.skyhud.link.DemoLink
import app.skyhud.link.DroneLink
import app.skyhud.link.UdpDroneLink
import app.skyhud.video.Recorder
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

enum class Source { DRONE, DEMO }

/** Everything the screen shows that isn't raw telemetry: derived numbers and toggles. */
data class Derived(
    val climbMps: Float = 0f,
    val maxAltM: Float = 0f,
    val flightSeconds: Int = 0,
    val minutesLeft: Int? = null,
    val recSeconds: Int = 0,
    val recording: Boolean = false,
    val toast: String? = null,
)

class FlightViewModel(app: Application) : AndroidViewModel(app) {
    val drone = UdpDroneLink(app)
    val demo = DemoLink()

    val source = MutableStateFlow(Source.DRONE)
    val link: DroneLink get() = if (source.value == Source.DRONE) drone else demo

    val showGrid = MutableStateFlow(false)
    val enhance = MutableStateFlow(true)
    val altLimitM = MutableStateFlow(15f)

    private val _derived = MutableStateFlow(Derived())
    val derived: StateFlow<Derived> = _derived

    val recorder = Recorder(app)
    private var tick: Job? = null

    // smoothing / history for derived values
    private var smoothAlt: Float? = null
    private var lastAltT = 0L
    private var climb = 0f
    private val battHistory = ArrayDeque<Pair<Long, Int>>()
    private var armedSince = 0L

    init {
        drone.frameSink = { f, key, pts -> recorder.write(f, key, pts) }
        tick = viewModelScope.launch {
            while (true) {
                update(link.telemetry.value)
                delay(100)
            }
        }
    }

    private fun update(t: Telemetry) {
        val now = System.currentTimeMillis()
        val d = _derived.value
        t.altitudeM?.let { a ->
            val prev = smoothAlt
            val s = if (prev == null) a else prev + (a - prev) * 0.25f
            if (prev != null && lastAltT != 0L) {
                val dt = (now - lastAltT) / 1000f
                if (dt > 0) climb += (((s - prev) / dt) - climb) * 0.2f
            }
            smoothAlt = s; lastAltT = now
        }
        t.batteryPct?.let { b ->
            if (battHistory.isEmpty() || battHistory.last().second != b) battHistory.addLast(now to b)
            while (battHistory.size > 2 && now - battHistory.first().first > 180_000) battHistory.removeFirst()
        }
        if (t.armed && armedSince == 0L) armedSince = now
        if (!t.armed && armedSince != 0L && (t.altitudeM ?: 0f) < 0.3f) armedSince = 0L

        _derived.value = d.copy(
            climbMps = climb,
            maxAltM = maxOf(d.maxAltM, smoothAlt ?: 0f),
            flightSeconds = if (armedSince == 0L) d.flightSeconds else ((now - armedSince) / 1000).toInt(),
            minutesLeft = minutesLeft(t.batteryPct),
            recording = recorder.isRecording,
            recSeconds = if (recorder.isRecording) d.recSeconds else 0,
        )
    }

    /** Linear fit of the battery drop over the last few minutes; null until there is enough data. */
    private fun minutesLeft(batt: Int?): Int? {
        if (batt == null || battHistory.size < 2) return null
        val (t0, b0) = battHistory.first()
        val (t1, b1) = battHistory.last()
        val drop = b0 - b1
        if (drop <= 0 || t1 - t0 < 30_000) return null
        val perMin = drop / ((t1 - t0) / 60_000f)
        return ((batt - 15) / perMin).toInt().coerceAtLeast(0) // keep 15% reserve
    }

    private var recJob: Job? = null
    fun toggleRecord() {
        if (recorder.isRecording) {
            recorder.stop(); recJob?.cancel()
            flash("Saved to Movies/Mach")
        } else if (source.value == Source.DEMO) {
            flash("Recording works with the drone (demo has no stream)")
        } else if (recorder.start()) {
            recJob = viewModelScope.launch {
                var s = 0
                while (true) { _derived.value = _derived.value.copy(recSeconds = s++, recording = true); delay(1000) }
            }
        } else flash("Couldn't start recording")
    }

    fun flash(msg: String) {
        _derived.value = _derived.value.copy(toast = msg)
        viewModelScope.launch { delay(2200); if (_derived.value.toast == msg) _derived.value = _derived.value.copy(toast = null) }
    }

    fun resetFlight() {
        smoothAlt = null; climb = 0f; battHistory.clear(); armedSince = 0L
        _derived.value = Derived()
    }

    override fun onCleared() {
        recorder.stop(); drone.stop(); demo.stop()
    }
}

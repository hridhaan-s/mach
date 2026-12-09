package app.skyhud.ui

import android.app.Application
import android.content.Context
import android.os.VibrationEffect
import android.os.Vibrator
import android.media.MediaActionSound
import android.speech.tts.TextToSpeech
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.skyhud.data.FlightRecorder
import app.skyhud.data.LinkState
import app.skyhud.data.Telemetry
import app.skyhud.link.DemoLink
import app.skyhud.link.DroneLink
import app.skyhud.link.UdpDroneLink
import app.skyhud.video.Cinematic
import app.skyhud.video.Recorder
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.util.Locale

enum class Source { DRONE, DEMO }

enum class AltUnit(val label: String, val scale: Float) { CM("cm", 0.01f), DM("dm", 0.1f), M("m", 1f) }

data class Settings(
    val altLimitM: Float = 15f,
    val altUnit: AltUnit = AltUnit.DM,
    val voice: Boolean = true,
    val grid: Boolean = false,
    val enhance: Boolean = true,
    val diagnostics: Boolean = false,
    val cinematic: Boolean = false,
    val feet: Boolean = false,
    val onboarded: Boolean = false,
)

enum class Severity { INFO, CAUTION, WARNING }
data class Alert(val text: String, val severity: Severity)

data class Derived(
    val altitudeM: Float? = null,
    val climbMps: Float = 0f,
    val maxAltM: Float = 0f,
    val flightSeconds: Int = 0,
    val minutesLeft: Int? = null,
    val recSeconds: Int = 0,
    val recording: Boolean = false,
    val altHistory: List<Float> = emptyList(),
    val kbpsHistory: List<Float> = emptyList(),
    val alert: Alert? = null,
    val toast: String? = null,
    val photos: Int = 0,
)

class FlightViewModel(app: Application) : AndroidViewModel(app) {
    val drone = UdpDroneLink(app)
    val demo = DemoLink()

    val source = MutableStateFlow(Source.DRONE)
    val link: DroneLink get() = if (source.value == Source.DRONE) drone else demo

    private val prefs = app.getSharedPreferences("mach", Context.MODE_PRIVATE)
    val settings = MutableStateFlow(loadSettings())

    private val _derived = MutableStateFlow(Derived())
    val derived: StateFlow<Derived> = _derived

    val recorder = Recorder(app)
    private val blackBox = FlightRecorder(app)

    private var tts: TextToSpeech? = null
    private val vibrator = app.getSystemService(Vibrator::class.java)

    private var zeroOffsetM = 0f
    private var smoothAlt: Float? = null
    private var lastAltT = 0L
    private var climb = 0f
    private val battHistory = ArrayDeque<Pair<Long, Int>>()
    private val altHist = ArrayDeque<Float>()
    private val kbpsHist = ArrayDeque<Float>()
    private var armedSince = 0L
    private var lastSample = 0L
    private var spokenBatt = 101
    private var overLimit = false
    private var wasConnected = false
    private var lostSpoken = false
    private var airborne = false
    private var groundRef: Float? = null
    private var aboveSince = 0L
    private var lowSince = 0L
    private var takeoffAt = 0L
    private var flightMax = 0f
    private var milestone = 0
    private var nearLimit = false
    private var minutesSpoken = false
    private var rthSpoken = false
    private val shutter = MediaActionSound().apply { load(MediaActionSound.SHUTTER_CLICK) }

    init {
        drone.frameSink = { f, key, pts -> recorder.write(f, key, pts) }
        tts = TextToSpeech(app) { ok -> if (ok == TextToSpeech.SUCCESS) tts?.language = Locale.UK }
        viewModelScope.launch {
            while (true) { update(link.telemetry.value); delay(100) }
        }
    }

    private fun loadSettings() = Settings(
        altLimitM = prefs.getFloat("limit", 15f),
        altUnit = AltUnit.entries.getOrElse(prefs.getInt("unit", 1)) { AltUnit.DM },
        voice = prefs.getBoolean("voice", true),
        grid = prefs.getBoolean("grid", false),
        enhance = prefs.getBoolean("enhance", true),
        diagnostics = prefs.getBoolean("diag", false),
        cinematic = prefs.getBoolean("cine", false),
        feet = prefs.getBoolean("feet", false),
        onboarded = prefs.getBoolean("onboarded", false),
    )

    fun edit(f: (Settings) -> Settings) {
        val s = f(settings.value)
        settings.value = s
        prefs.edit()
            .putFloat("limit", s.altLimitM).putInt("unit", s.altUnit.ordinal)
            .putBoolean("voice", s.voice).putBoolean("grid", s.grid)
            .putBoolean("enhance", s.enhance).putBoolean("diag", s.diagnostics)
            .putBoolean("cine", s.cinematic).putBoolean("feet", s.feet).putBoolean("onboarded", s.onboarded)
            .apply()
    }

    fun zeroAltitude() {
        val raw = link.telemetry.value.rawFields["Altitude"] ?: return flash("No altitude data yet")
        zeroOffsetM = raw * settings.value.altUnit.scale
        smoothAlt = null
        flash("Altitude zeroed")
    }

    private fun altitudeOf(t: Telemetry): Float? {
        val raw = t.rawFields["Altitude"]
        return if (raw != null) raw * settings.value.altUnit.scale - zeroOffsetM else t.altitudeM
    }

    private fun update(t: Telemetry) {
        val now = System.currentTimeMillis()
        val d = _derived.value
        val s = settings.value
        val alt = altitudeOf(t)
        alt?.let { a ->
            val prev = smoothAlt
            val sm = if (prev == null) a else prev + (a - prev) * 0.25f
            if (prev != null && lastAltT != 0L) {
                val dt = (now - lastAltT) / 1000f
                if (dt > 0) climb += (((sm - prev) / dt) - climb) * 0.2f
            }
            smoothAlt = sm; lastAltT = now
        }
        t.batteryPct?.let { b ->
            if (battHistory.isEmpty() || battHistory.last().second != b) battHistory.addLast(now to b)
            while (battHistory.size > 2 && now - battHistory.first().first > 180_000) battHistory.removeFirst()
        }
        if (t.armed && armedSince == 0L) armedSince = now
        if (!t.armed && armedSince != 0L && (alt ?: 0f) < 0.3f) armedSince = 0L

        smoothAlt?.let { flightPhase(it, t, now, s) }

        if (now - lastSample >= 200) {
            lastSample = now
            if (source.value == Source.DRONE) blackBox.log(t, link.stats.value, smoothAlt)
            smoothAlt?.let { altHist.addLast(it); if (altHist.size > 300) altHist.removeFirst() }
            kbpsHist.addLast(link.stats.value.kbps.toFloat()); if (kbpsHist.size > 300) kbpsHist.removeFirst()
        }

        _derived.value = d.copy(
            altitudeM = smoothAlt,
            climbMps = climb,
            maxAltM = maxOf(d.maxAltM, smoothAlt ?: 0f),
            flightSeconds = when {
                airborne -> ((now - takeoffAt) / 1000).toInt()
                armedSince != 0L -> ((now - armedSince) / 1000).toInt()
                else -> d.flightSeconds
            },
            minutesLeft = minutesLeft(t.batteryPct),
            recording = recorder.isRecording,
            recSeconds = if (recorder.isRecording) d.recSeconds else 0,
            altHistory = altHist.toList(),
            kbpsHistory = kbpsHist.toList(),
            alert = alerts(t, smoothAlt, s),
        )
    }

    private fun flightPhase(a: Float, t: Telemetry, now: Long, s: Settings) {
        val ground = groundRef ?: a.also { groundRef = it }
        if (!airborne) {
            if (kotlin.math.abs(climb) < 0.2f) groundRef = ground + (a - ground) * 0.05f
            if (a > ground + 1f) {
                if (aboveSince == 0L) aboveSince = now
                if (now - aboveSince >= 1200) {
                    airborne = true; takeoffAt = aboveSince; lowSince = 0L
                    flightMax = a; milestone = 0; nearLimit = false; minutesSpoken = false
                    say("Taking off")
                }
            } else aboveSince = 0L
            return
        }

        flightMax = maxOf(flightMax, a)
        val k = if (s.feet) 3.28084f else 1f
        val step = if (s.feet) 20f else 5f
        val shown = a * k
        val m = kotlin.math.floor(shown / step).toInt()
        if (m > milestone && climb > 0.1f && shown < s.altLimitM * k * 0.85f) {
            milestone = m
            say("${(m * step).toInt()} ${if (s.feet) "feet" else "metres"}")
        } else if (shown < (milestone - 0.6f) * step) milestone = kotlin.math.floor(shown / step + 0.4f).toInt()

        if (a > s.altLimitM * 0.85f && a <= s.altLimitM && !nearLimit) { nearLimit = true; say("Approaching altitude limit") }
        if (a < s.altLimitM * 0.75f) nearLimit = false

        val left = minutesLeft(t.batteryPct)
        if (left != null && left <= 2 && !minutesSpoken) { minutesSpoken = true; say("About $left minutes of flight left") }

        if (a < ground + 0.6f && kotlin.math.abs(climb) < 0.3f) {
            if (lowSince == 0L) lowSince = now
            if (now - lowSince >= 3000) {
                airborne = false; aboveSince = 0L; groundRef = a
                val secs = ((lowSince - takeoffAt) / 1000).toInt()
                val time = if (secs >= 60) "${secs / 60} minutes ${secs % 60} seconds" else "$secs seconds"
                val high = "%.0f".format(flightMax * k)
                say("Landed. Flight time $time. Highest $high ${if (s.feet) "feet" else "metres"}")
                flash("Landed · ${secs / 60}:${"%02d".format(secs % 60)} in the air")
            }
        } else lowSince = 0L
    }

    private fun alerts(t: Telemetry, alt: Float?, s: Settings): Alert? {
        val st = link.stats.value.state
        val b = t.batteryPct
        var out: Alert? = null

        if (st == LinkState.CONNECTED) {
            if (!wasConnected) say(t.batteryPct?.let { "Connected. Battery $it percent" } ?: "Connected")
            else if (lostSpoken) say("Signal restored")
            wasConnected = true; lostSpoken = false
        }
        if (wasConnected && st == LinkState.LOST) {
            out = Alert("Signal lost · move closer", Severity.WARNING)
            if (!lostSpoken) { lostSpoken = true; say("Signal lost", urgent = true); buzz() }
        }

        if (b != null) {
            for (level in intArrayOf(50, 30, 20, 10)) {
                if (b <= level && spokenBatt > level) {
                    spokenBatt = level
                    when {
                        level == 10 -> { say(if (airborne) "Battery critical. Land now" else "Battery critical", urgent = true); buzz() }
                        level == 20 -> { say(if (airborne) "Battery low. Head back now" else "Battery low", urgent = true); buzz() }
                        else -> say("Battery $level percent")
                    }
                }
            }
            if (b > spokenBatt + 5) spokenBatt = 101
            if (out == null && b <= 20) out = Alert("Low battery · $b%  Land soon", if (b <= 10) Severity.WARNING else Severity.CAUTION)
        }
        if (alt != null) {
            val over = alt > s.altLimitM
            if (over && !overLimit) { say("Above altitude limit", urgent = true); buzz() }
            overLimit = over
            if (out == null && over) out = Alert("Above ${s.altLimitM.toInt()} m limit", Severity.CAUTION)
        }
        if (t.returningHome && !rthSpoken) { rthSpoken = true; say("Returning home") }
        if (!t.returningHome) rthSpoken = false
        if (out == null && t.returningHome) out = Alert("Returning home", Severity.INFO)
        return out
    }

    private fun say(text: String, urgent: Boolean = false) {
        if (settings.value.voice) tts?.speak(text, if (urgent) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD, null, text)
    }

    private fun buzz() {
        try { vibrator?.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 60, 80, 60), -1)) } catch (_: Exception) {}
    }

    private fun minutesLeft(batt: Int?): Int? {
        if (batt == null || battHistory.size < 2) return null
        val (t0, b0) = battHistory.first()
        val (t1, b1) = battHistory.last()
        val drop = b0 - b1
        if (drop <= 0 || t1 - t0 < 30_000) return null
        val perMin = drop / ((t1 - t0) / 60_000f)
        return ((batt - 15) / perMin).toInt().coerceAtLeast(0)
    }

    private var recJob: Job? = null
    fun toggleRecord() {
        if (recorder.isRecording) {
            recorder.stop(); recJob?.cancel()
            say("Recording stopped")
            val src = recorder.lastSaved
            if (settings.value.cinematic && src != null) {
                flash("Saved · making cinematic copy…")
                Cinematic.export(getApplication(), src) { ok ->
                    flash(if (ok) "Cinematic copy saved" else "Cinematic copy failed")
                }
            } else flash("Saved to Movies/Mach")
        } else if (source.value == Source.DEMO) {
            flash("Recording needs the drone feed")
        } else if (recorder.start()) {
            say("Recording")
            recJob = viewModelScope.launch {
                var s = 0
                while (true) { _derived.value = _derived.value.copy(recSeconds = s++, recording = true); delay(1000) }
            }
        } else flash("Couldn't start recording")
    }

    fun photoSaved(ok: Boolean) {
        if (ok) {
            shutter.play(MediaActionSound.SHUTTER_CLICK)
            _derived.value = _derived.value.copy(photos = _derived.value.photos + 1)
        }
        flash(if (ok) "Photo saved" else "Couldn't save photo")
    }

    fun flash(msg: String) {
        _derived.value = _derived.value.copy(toast = msg)
        viewModelScope.launch { delay(1800); if (_derived.value.toast == msg) _derived.value = _derived.value.copy(toast = null) }
    }

    fun switchSource() {
        link.stop()
        source.value = if (source.value == Source.DRONE) Source.DEMO else Source.DRONE
        smoothAlt = null; climb = 0f; battHistory.clear(); armedSince = 0L
        altHist.clear(); kbpsHist.clear(); spokenBatt = 101; wasConnected = false
        airborne = false; groundRef = null; aboveSince = 0L; lowSince = 0L; lostSpoken = false
        _derived.value = Derived()
    }

    override fun onCleared() {
        recorder.stop(); drone.stop(); demo.stop()
        blackBox.close()
        tts?.shutdown()
        shutter.release()
    }
}

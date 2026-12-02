package app.skyhud.data

import android.content.Context
import java.io.BufferedWriter
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Black box: while the drone is connected, appends one CSV row every 200 ms with the raw
 * telemetry and link numbers. Files live in Android/data/app.skyhud/files/flights/ and are
 * used to calibrate altitude units and battery behaviour from real flights.
 */
class FlightRecorder(private val context: Context) {
    private var out: BufferedWriter? = null
    private var t0 = 0L
    private var lastFlush = 0L
    var currentFile: File? = null
        private set

    fun log(t: Telemetry, s: LinkStats, altM: Float?) {
        if (s.state != LinkState.CONNECTED || t.rawFields.isEmpty()) { close(); return }
        val now = System.currentTimeMillis()
        val w = out ?: open(now) ?: return
        val r = t.rawFields
        w.write(buildString {
            append((now - t0) / 1000.0).append(',')
            append(r["Altitude"] ?: "").append(',')
            append(altM?.let { "%.2f".format(Locale.US, it) } ?: "").append(',')
            append(r["BatVal"] ?: "").append(',')
            append(r["Rx_Battery"] ?: "").append(',')
            append(r["Battery_Status"] ?: "").append(',')
            append(r["Lock_Status"] ?: "").append(',')
            append(r["flymode"] ?: "").append(',')
            append(r["Distance"] ?: "").append(',')
            append("%.1f".format(Locale.US, s.fps)).append(',')
            append(s.kbps).append(',')
            append("%.3f".format(Locale.US, s.loss))
            append('\n')
        })
        if (now - lastFlush > 2000) { w.flush(); lastFlush = now }
    }

    private fun open(now: Long): BufferedWriter? = try {
        val dir = File(context.getExternalFilesDir(null), "flights").apply { mkdirs() }
        val f = File(dir, "flight_" + SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date(now)) + ".csv")
        currentFile = f
        t0 = now
        f.bufferedWriter().also {
            it.write("t_s,alt_raw,alt_m,bat,rx_bat,bat_status,lock,flymode,distance,fps,kbps,loss\n")
            out = it
        }
    } catch (_: Exception) { null }

    fun close() {
        try { out?.close() } catch (_: Exception) {}
        out = null
    }
}

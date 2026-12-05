package app.skyhud.link

import android.view.Surface
import app.skyhud.data.LinkStats
import app.skyhud.data.Telemetry
import kotlinx.coroutines.flow.StateFlow

interface DroneLink {
    val telemetry: StateFlow<Telemetry>
    val stats: StateFlow<LinkStats>

    fun start(surface: Surface?)
    fun stop()

    var frameSink: ((ByteArray, Boolean, Long) -> Unit)?
}

package app.skyhud.link

import android.view.Surface
import app.skyhud.data.LinkStats
import app.skyhud.data.Telemetry
import kotlinx.coroutines.flow.StateFlow

/** A source of video + telemetry. The real drone and the demo both implement this. */
interface DroneLink {
    val telemetry: StateFlow<Telemetry>
    val stats: StateFlow<LinkStats>

    /** Start streaming. Video is rendered into [surface] (may be null for sources that draw themselves). */
    fun start(surface: Surface?)
    fun stop()

    /** Raw encoded frames for lossless recording; null if this source can't provide them. */
    var frameSink: ((ByteArray, Boolean, Long) -> Unit)?
}

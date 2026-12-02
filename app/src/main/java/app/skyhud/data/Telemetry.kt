package app.skyhud.data

/** One snapshot of what the drone tells us. Values are null when the drone hasn't sent them yet. */
data class Telemetry(
    val altitudeM: Float? = null,
    val batteryPct: Int? = null,
    val remoteBatteryPct: Int? = null,
    val armed: Boolean = false,
    val flyMode: Int = 0,
    val returningHome: Boolean = false,
    /** Edge counters: they change each time the remote's photo / video button is pressed. */
    val photoEvent: Int = 0,
    val videoEvent: Int = 0,
    val rawFields: Map<String, Int> = emptyMap(),
)

enum class LinkState { IDLE, SEARCHING, CONNECTED, LOST }

data class LinkStats(
    val state: LinkState = LinkState.IDLE,
    val fps: Float = 0f,
    val telemetryHz: Float = 0f,
    /** 0..1, share of frames that arrived complete. */
    val quality: Float = 0f,
    val width: Int = 0,
    val height: Int = 0,
    val note: String = "",
    /** Video bitrate in kilobits per second. */
    val kbps: Int = 0,
    /** Share of frames lost or incomplete, 0..1. */
    val loss: Float = 0f,
    /** Standard deviation of the gap between frames, in ms. */
    val jitterMs: Float = 0f,
    /** Frames between keyframes (GOP length). */
    val gop: Int = 0,
    val avgFrameKb: Float = 0f,
    val framesTotal: Long = 0,
    val framesDropped: Long = 0,
    val packets: Long = 0,
    val keyRequests: Int = 0,
    val codec: String = "",
)

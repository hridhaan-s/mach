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
)

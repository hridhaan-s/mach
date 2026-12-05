package app.skyhud.data

data class Telemetry(
    val altitudeM: Float? = null,
    val batteryPct: Int? = null,
    val remoteBatteryPct: Int? = null,
    val armed: Boolean = false,
    val flyMode: Int = 0,
    val returningHome: Boolean = false,
    val photoEvent: Int = 0,
    val videoEvent: Int = 0,
    val rawFields: Map<String, Int> = emptyMap(),
)

enum class LinkState { IDLE, SEARCHING, CONNECTED, LOST }

data class LinkStats(
    val state: LinkState = LinkState.IDLE,
    val fps: Float = 0f,
    val telemetryHz: Float = 0f,
    val quality: Float = 0f,
    val width: Int = 0,
    val height: Int = 0,
    val note: String = "",
    val kbps: Int = 0,
    val loss: Float = 0f,
    val jitterMs: Float = 0f,
    val gop: Int = 0,
    val avgFrameKb: Float = 0f,
    val framesTotal: Long = 0,
    val framesDropped: Long = 0,
    val packets: Long = 0,
    val keyRequests: Int = 0,
    val codec: String = "",
)

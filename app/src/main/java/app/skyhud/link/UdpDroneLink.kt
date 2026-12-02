package app.skyhud.link

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.util.Log
import android.view.Surface
import app.skyhud.data.LinkState
import app.skyhud.data.LinkStats
import app.skyhud.data.Telemetry
import app.skyhud.video.VideoDecoder
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.io.ByteArrayOutputStream
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.SocketTimeoutException

/**
 * Talks to the Lifelong LLCDRR01 / NOT "UDP family" drone (172.16.11.1), as worked out from the
 * stock Nabhyan app (see PROTOCOL.md):
 *  - video: H.264, 32-byte header per UDP packet, arrives on our port 1234 after an "open" on :23459
 *  - telemetry: heartbeat CA 47 D1 to :23458 every second, drone answers with cmd 0xD7 sub-frames
 */
class UdpDroneLink(private val context: Context) : DroneLink {

    companion object {
        const val DRONE_IP = "172.16.11.1"
        const val CMD_PORT = 23459
        const val VIDEO_PORT = 1234
        const val FC_PORT = 23458

        val OPEN = bytes("A8 8A 20 00 08 00 00 00 01 00 02 00 00 00 D2 04")
        val CLOSE = bytes("A8 8A 21 00 06 00 00 00 01 00 00 00 00 00")
        val IFRAME = bytes("A8 8A 24 00 02 00 00 00 01 00")
        val HEARTBEAT = bytes("CA 47 D1 00 00 00 00 00")

        /**
         * Raw altitude unit → metres. The stock app never displays altitude, so the unit is
         * unconfirmed. Decimetres is the best guess; calibrate with a hover at a known height.
         */
        var ALT_SCALE = 0.1f

        private fun bytes(hex: String) = hex.split(" ").map { it.toInt(16).toByte() }.toByteArray()
        private const val TAG = "SkyHUD"
    }

    private val _telemetry = MutableStateFlow(Telemetry())
    private val _stats = MutableStateFlow(LinkStats())
    override val telemetry: StateFlow<Telemetry> = _telemetry
    override val stats: StateFlow<LinkStats> = _stats
    override var frameSink: ((ByteArray, Boolean, Long) -> Unit)? = null

    @Volatile private var running = false
    private var threads = listOf<Thread>()
    private var cmdSock: DatagramSocket? = null
    private var vidSock: DatagramSocket? = null
    private var fcSock: DatagramSocket? = null
    private var decoder: VideoDecoder? = null

    @Volatile private var lastFrameAt = 0L
    @Volatile private var lastTelemetryAt = 0L

    override fun start(surface: Surface?) {
        if (running) return
        running = true
        _stats.value = LinkStats(LinkState.SEARCHING, note = "Looking for the drone at $DRONE_IP…")
        decoder = surface?.let {
            VideoDecoder(it, onSize = { w, h -> _stats.value = _stats.value.copy(width = w, height = h) }, onJpeg = {})
        }
        threads = listOf(
            Thread(::controlLoop, "skyhud-ctrl"),
            Thread(::videoLoop, "skyhud-video"),
            Thread(::telemetryLoop, "skyhud-fc"),
        ).onEach { it.isDaemon = true; it.start() }
    }

    override fun stop() {
        if (!running) return
        running = false
        try { send(cmdSock, CLOSE, CMD_PORT) } catch (_: Exception) {}
        listOf(cmdSock, vidSock, fcSock).forEach { try { it?.close() } catch (_: Exception) {} }
        cmdSock = null; vidSock = null; fcSock = null
        threads.forEach { it.join(500) }
        decoder?.release(); decoder = null
        _stats.value = LinkStats()
    }

    // ----------------------------------------------------------------- sockets

    /** With "no internet" Wi-Fi, Android may route 172.16.x via mobile data. Pin sockets to Wi-Fi. */
    private fun wifiNetwork(): Network? {
        val cm = context.getSystemService(ConnectivityManager::class.java) ?: return null
        return cm.allNetworks.firstOrNull { cm.getNetworkCapabilities(it)?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true }
    }

    private fun udp(port: Int?): DatagramSocket {
        val s = DatagramSocket(null)
        s.reuseAddress = true
        s.bind(if (port == null) InetSocketAddress(0) else InetSocketAddress(port))
        try { wifiNetwork()?.bindSocket(s) } catch (e: Exception) { Log.w(TAG, "bindSocket", e) }
        return s
    }

    private val drone: InetAddress by lazy { InetAddress.getByName(DRONE_IP) }

    private fun send(s: DatagramSocket?, data: ByteArray, port: Int) {
        s?.send(DatagramPacket(data, data.size, drone, port))
    }

    // ----------------------------------------------------------------- loops

    /** Opens the stream and re-sends "open" whenever video stalls, like the stock app's 1 s timer. */
    private fun controlLoop() {
        try {
            cmdSock = udp(CMD_PORT)
            send(cmdSock, CLOSE, CMD_PORT)
            send(cmdSock, OPEN, CMD_PORT)
            while (running) {
                Thread.sleep(1000)
                val now = System.currentTimeMillis()
                if (now - lastFrameAt > 1000) send(cmdSock, OPEN, CMD_PORT)
                val st = _stats.value
                val alive = now - lastFrameAt < 1500 || now - lastTelemetryAt < 1500
                val state = when {
                    alive -> LinkState.CONNECTED
                    st.state == LinkState.CONNECTED -> LinkState.LOST
                    st.state == LinkState.LOST -> LinkState.LOST
                    else -> LinkState.SEARCHING
                }
                val note = if (state == LinkState.CONNECTED) "" else
                    if (state == LinkState.LOST) "Signal lost: move closer to the drone" else
                        "Connect your phone to the drone's Wi-Fi (NOT_…)"
                _stats.value = st.copy(state = state, note = note,
                    fps = if (now - lastFrameAt > 1500) 0f else st.fps,
                    telemetryHz = if (now - lastTelemetryAt > 1500) 0f else st.telemetryHz)
            }
        } catch (e: Exception) {
            if (running) Log.w(TAG, "control loop", e)
        }
    }

    private fun videoLoop() {
        val buf = ByteArray(2048)
        val frame = ByteArrayOutputStream(64 * 1024)
        var curNum = -1L
        var curLen = 0
        var curKey = false
        var expectPack = 0
        var needKey = true
        var lastIFrameAsk = 0L
        var lastNum = -1L
        var good = 0; var expected = 0
        var fpsCount = 0; var fpsT = System.currentTimeMillis()
        // diagnostics
        var winBytes = 0L; var totalFrames = 0L; var dropped = 0L; var packets = 0L
        var lastArrival = 0L; var gapSum = 0.0; var gapSq = 0.0; var gapN = 0
        var sinceKey = 0; var gop = 0; var keyReqs = 0
        try {
            vidSock = udp(VIDEO_PORT).apply { soTimeout = 500; receiveBufferSize = 1 shl 20 }
            val pkt = DatagramPacket(buf, buf.size)
            while (running) {
                try { vidSock!!.receive(pkt) } catch (_: SocketTimeoutException) { continue }
                val n = pkt.length
                if (n < 32 || u32(buf, 0) != 0x5AA56CC6L) continue
                packets++
                val frameLen = u32(buf, 4).toInt()
                val num = u32(buf, 8)
                val key = buf[17].toInt() == 1
                val packTotal = u16(buf, 20)
                val packNum = u16(buf, 22)
                val offset = u32(buf, 24).toInt()
                val dataLen = minOf(u32(buf, 28).toInt(), n - 32)

                if (num != curNum) {             // a new frame starts
                    curNum = num; curLen = frameLen; curKey = key; expectPack = 0
                    frame.reset()
                }
                if (packNum != expectPack || offset != frame.size()) { // gap: drop until next keyframe
                    if (expectPack != -1) needKey = true
                    expectPack = -1
                    continue
                }
                frame.write(buf, 32, dataLen)
                expectPack++

                if (expectPack == packTotal && frame.size() == curLen) {
                    // complete frame
                    if (lastNum >= 0) {
                        val step = (num - lastNum).toInt().coerceIn(1, 30)
                        expected += step; dropped += step - 1
                    } else expected++
                    lastNum = num
                    good++
                    totalFrames++
                    winBytes += curLen
                    val arr = System.nanoTime()
                    if (lastArrival != 0L) {
                        val gapMs = (arr - lastArrival) / 1e6
                        gapSum += gapMs; gapSq += gapMs * gapMs; gapN++
                    }
                    lastArrival = arr
                    if (curKey) { if (sinceKey > 0) gop = sinceKey; sinceKey = 0 }
                    sinceKey++
                    if (needKey && !curKey) {
                        val t = System.currentTimeMillis()
                        if (t - lastIFrameAsk > 500) { send(cmdSock, IFRAME, CMD_PORT); lastIFrameAsk = t; keyReqs++ }
                    } else {
                        needKey = false
                        val bytes = frame.toByteArray()
                        val pts = System.nanoTime() / 1000
                        decoder?.feed(bytes, bytes.size, pts)
                        frameSink?.invoke(bytes, curKey, pts)
                        lastFrameAt = System.currentTimeMillis()
                        fpsCount++
                    }
                    expectPack = -1
                }

                val now = System.currentTimeMillis()
                if (now - fpsT >= 1000) {
                    val q = if (expected > 0) good.toFloat() / expected else 0f
                    val secs = (now - fpsT) / 1000f
                    val mean = if (gapN > 0) gapSum / gapN else 0.0
                    val jitter = if (gapN > 1) kotlin.math.sqrt((gapSq / gapN - mean * mean).coerceAtLeast(0.0)) else 0.0
                    _stats.value = _stats.value.copy(
                        fps = fpsCount / secs,
                        quality = q.coerceIn(0f, 1f),
                        loss = (1f - q).coerceIn(0f, 1f),
                        kbps = (winBytes * 8 / 1000f / secs).toInt(),
                        avgFrameKb = if (good > 0) winBytes / 1024f / good else 0f,
                        jitterMs = jitter.toFloat(),
                        gop = gop,
                        framesTotal = totalFrames,
                        framesDropped = dropped,
                        packets = packets,
                        keyRequests = keyReqs,
                        codec = "H.264",
                    )
                    fpsCount = 0; fpsT = now; good = 0; expected = 0
                    winBytes = 0L; gapSum = 0.0; gapSq = 0.0; gapN = 0
                }
            }
        } catch (e: Exception) {
            if (running) Log.w(TAG, "video loop", e)
        }
    }

    private fun telemetryLoop() {
        val buf = ByteArray(1024)
        var lastBeat = 0L
        var count = 0; var hzT = System.currentTimeMillis()
        var prevPhoto = false; var prevVideo = false
        var photoEv = 0; var videoEv = 0
        try {
            fcSock = udp(null).apply { soTimeout = 100 }
            val pkt = DatagramPacket(buf, buf.size)
            while (running) {
                val now = System.currentTimeMillis()
                if (now - lastBeat >= 1000) { send(fcSock, HEARTBEAT, FC_PORT); lastBeat = now }
                try { fcSock!!.receive(pkt) } catch (_: SocketTimeoutException) { continue }
                val n = pkt.length
                if (n < 13 || u16(buf, 2) != 0xD7) continue
                var i = 8
                while (i + 3 <= n && buf[i].toInt() and 0xff == 0x58) {
                    val cmd = buf[i + 1].toInt() and 0xff
                    val len = buf[i + 2].toInt() and 0xff
                    if (i + 3 + len > n) break
                    if (cmd == 0x3F && len >= 16) {
                        val d = i + 3
                        val f = parse63(buf, d)
                        val photo = f["Photo"] == 1
                        val video = f["Video"] == 1
                        if (photo && !prevPhoto) photoEv++          // press
                        if (!video && prevVideo) videoEv++          // release (as the stock app does)
                        prevPhoto = photo; prevVideo = video
                        _telemetry.value = Telemetry(
                            altitudeM = f.getValue("Altitude") * ALT_SCALE,
                            batteryPct = f["BatVal"]?.coerceIn(0, 100),
                            remoteBatteryPct = f["Rx_Battery"]?.coerceIn(0, 100),
                            armed = f["Lock_Status"] == 1,
                            flyMode = f["flymode"] ?: 0,
                            returningHome = f["Rtl_Status"] == 1,
                            photoEvent = photoEv,
                            videoEvent = videoEv,
                            rawFields = f,
                        )
                        lastTelemetryAt = System.currentTimeMillis()
                        count++
                    }
                    i += len + 4
                }
                val t = System.currentTimeMillis()
                if (t - hzT >= 1000) {
                    _stats.value = _stats.value.copy(telemetryHz = count * 1000f / (t - hzT))
                    count = 0; hzT = t
                }
            }
        } catch (e: Exception) {
            if (running) Log.w(TAG, "telemetry loop", e)
        }
    }

    /** Decodes the 16-byte cmd 0x3F block (field layout from libnative_socket HandleRecData). */
    private fun parse63(b: ByteArray, d: Int): Map<String, Int> {
        fun u8(k: Int) = b[d + k].toInt() and 0xff
        var word = 0L
        for (k in 0 until 8) word = word or ((u8(8 + k).toLong()) shl (8 * k))
        fun bits(lo: Int, n: Int) = ((word ushr lo) and ((1L shl n) - 1)).toInt()
        return mapOf(
            "Gps_Num" to u8(4),
            "Rx_Battery" to u8(5),
            "Altitude" to (u8(7) or (u8(8) shl 8)),
            "Distance" to (u8(9) or (u8(10) shl 8)),
            "flymode" to bits(24, 3),
            "tlstatus" to bits(27, 2),
            "Lock_Status" to bits(32, 1),
            "Rtl_Status" to bits(33, 1),
            "Battery_Status" to bits(34, 2),
            "flowfine" to bits(38, 1),
            "Photo" to bits(41, 1),
            "Video" to bits(42, 1),
            "BatVal" to bits(53, 7),
        )
    }

    private fun u16(b: ByteArray, o: Int) = (b[o].toInt() and 0xff) or ((b[o + 1].toInt() and 0xff) shl 8)
    private fun u32(b: ByteArray, o: Int): Long =
        (u16(b, o).toLong()) or (u16(b, o + 2).toLong() shl 16)
}

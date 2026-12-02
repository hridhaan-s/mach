package app.skyhud.video

/** Tiny helpers for Annex-B H.264 (00 00 01 / 00 00 00 01 start codes). */
object H264 {
    data class Nal(val type: Int, val start: Int, val end: Int)

    fun nals(buf: ByteArray, len: Int = buf.size): List<Nal> {
        val out = ArrayList<Nal>()
        var i = 0
        var cur = -1
        while (i + 3 <= len) {
            val sc3 = buf[i].toInt() == 0 && buf[i + 1].toInt() == 0 && buf[i + 2].toInt() == 1
            if (sc3) {
                val scStart = if (i > 0 && buf[i - 1].toInt() == 0) i - 1 else i
                if (cur >= 0) out.add(Nal(buf[cur].toInt() and 0x1f, cur, scStart))
                cur = i + 3
                i += 3
            } else i++
        }
        if (cur in 0 until len) out.add(Nal(buf[cur].toInt() and 0x1f, cur, len))
        return out
    }

    fun looksLikeH264(buf: ByteArray, len: Int = buf.size): Boolean =
        len > 4 && buf[0].toInt() == 0 && buf[1].toInt() == 0 &&
            (buf[2].toInt() == 1 || (buf[2].toInt() == 0 && buf[3].toInt() == 1))

    fun looksLikeJpeg(buf: ByteArray, len: Int = buf.size): Boolean =
        len > 2 && (buf[0].toInt() and 0xff) == 0xFF && (buf[1].toInt() and 0xff) == 0xD8

    /** Returns (sps, pps) each with a 4-byte start code, or null. */
    fun spsPps(buf: ByteArray, len: Int = buf.size): Pair<ByteArray, ByteArray>? {
        var sps: ByteArray? = null
        var pps: ByteArray? = null
        val sc = byteArrayOf(0, 0, 0, 1)
        for (n in nals(buf, len)) {
            when (n.type) {
                7 -> sps = sc + buf.copyOfRange(n.start, n.end)
                8 -> pps = sc + buf.copyOfRange(n.start, n.end)
            }
        }
        return if (sps != null && pps != null) sps to pps else null
    }

    fun isKeyFrame(buf: ByteArray, len: Int = buf.size): Boolean = nals(buf, len).any { it.type == 5 || it.type == 7 }
}

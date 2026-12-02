package app.skyhud.video

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaCodec
import android.media.MediaFormat
import android.util.Log
import android.view.Surface

/**
 * Decodes the drone's frames onto a Surface. Handles H.264 (hardware MediaCodec) and,
 * as a fallback, MJPEG (each frame is a JPEG, handed back as a Bitmap).
 */
class VideoDecoder(
    private val surface: Surface,
    private val onSize: (Int, Int) -> Unit,
    private val onJpeg: (Bitmap) -> Unit,
) {
    private var codec: MediaCodec? = null
    private var gotKey = false
    private var lastW = 0
    private var lastH = 0

    fun feed(frame: ByteArray, len: Int, ptsUs: Long) {
        when {
            H264.looksLikeH264(frame, len) -> feedH264(frame, len, ptsUs)
            H264.looksLikeJpeg(frame, len) -> BitmapFactory.decodeByteArray(frame, 0, len)?.let {
                if (it.width != lastW || it.height != lastH) { lastW = it.width; lastH = it.height; onSize(lastW, lastH) }
                onJpeg(it)
            }
        }
    }

    private fun feedH264(frame: ByteArray, len: Int, ptsUs: Long) {
        if (codec == null) {
            val csd = H264.spsPps(frame, len) ?: return // wait for a keyframe with SPS/PPS
            val fmt = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, 1280, 720).apply {
                setByteBuffer("csd-0", java.nio.ByteBuffer.wrap(csd.first))
                setByteBuffer("csd-1", java.nio.ByteBuffer.wrap(csd.second))
                setInteger(MediaFormat.KEY_LOW_LATENCY, 1)
            }
            codec = MediaCodec.createDecoderByType(MediaFormat.MIMETYPE_VIDEO_AVC).also {
                it.configure(fmt, surface, null, 0)
                it.start()
            }
        }
        val c = codec ?: return
        if (!gotKey) { if (!H264.isKeyFrame(frame, len)) return; gotKey = true }
        try {
            val inIdx = c.dequeueInputBuffer(10_000)
            if (inIdx >= 0) {
                val buf = c.getInputBuffer(inIdx)!!
                buf.clear()
                buf.put(frame, 0, len)
                c.queueInputBuffer(inIdx, 0, len, ptsUs, 0)
            }
            val info = MediaCodec.BufferInfo()
            while (true) {
                val outIdx = c.dequeueOutputBuffer(info, 0)
                when {
                    outIdx >= 0 -> c.releaseOutputBuffer(outIdx, true)
                    outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        val f = c.outputFormat
                        val w = f.getInteger(MediaFormat.KEY_WIDTH)
                        val h = f.getInteger(MediaFormat.KEY_HEIGHT)
                        if (w != lastW || h != lastH) { lastW = w; lastH = h; onSize(w, h) }
                    }
                    else -> break
                }
            }
        } catch (e: Exception) {
            Log.w("SkyHUD", "decoder error, resetting", e)
            release()
        }
    }

    fun release() {
        try { codec?.stop() } catch (_: Exception) {}
        try { codec?.release() } catch (_: Exception) {}
        codec = null
        gotKey = false
    }
}

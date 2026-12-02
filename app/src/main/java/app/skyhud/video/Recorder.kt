package app.skyhud.video

import android.content.ContentValues
import android.content.Context
import android.media.MediaCodec
import android.media.MediaFormat
import android.media.MediaMuxer
import android.os.Build
import android.os.Environment
import android.os.ParcelFileDescriptor
import android.provider.MediaStore
import java.io.File
import java.nio.ByteBuffer
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Lossless recording: the drone's own H.264 frames go straight into an MP4, with no re-encode,
 * so the file has exactly the quality the camera sent. Saved to Movies/SkyHUD.
 */
class Recorder(private val context: Context) {
    private var muxer: MediaMuxer? = null
    private var track = -1
    private var firstPts = -1L
    private var pfd: ParcelFileDescriptor? = null
    private var pendingUri: android.net.Uri? = null
    /** The last finished recording, for making a cinematic copy. */
    var lastSaved: android.net.Uri? = null
        private set
    var isRecording = false
        private set

    fun start(): Boolean {
        if (isRecording) return true
        val name = "Mach_" + SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date()) + ".mp4"
        try {
            muxer = if (Build.VERSION.SDK_INT >= 29) {
                val values = ContentValues().apply {
                    put(MediaStore.Video.Media.DISPLAY_NAME, name)
                    put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                    put(MediaStore.Video.Media.RELATIVE_PATH, Environment.DIRECTORY_MOVIES + "/Mach")
                    put(MediaStore.Video.Media.IS_PENDING, 1)
                }
                val uri = context.contentResolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values) ?: return false
                pendingUri = uri
                pfd = context.contentResolver.openFileDescriptor(uri, "rw")
                MediaMuxer(pfd!!.fileDescriptor, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            } else {
                val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES), "Mach").apply { mkdirs() }
                MediaMuxer(File(dir, name).absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            }
        } catch (e: Exception) {
            cleanup(); return false
        }
        track = -1
        firstPts = -1
        isRecording = true
        return true
    }

    /** Called for every encoded frame from the drone. */
    @Synchronized
    fun write(frame: ByteArray, key: Boolean, ptsUs: Long) {
        val m = muxer ?: return
        if (!isRecording) return
        if (track < 0) {
            if (!key) return
            val csd = H264.spsPps(frame) ?: return
            val fmt = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, 1280, 720).apply {
                setByteBuffer("csd-0", ByteBuffer.wrap(csd.first))
                setByteBuffer("csd-1", ByteBuffer.wrap(csd.second))
            }
            track = m.addTrack(fmt)
            m.start()
            firstPts = ptsUs
        }
        val info = MediaCodec.BufferInfo().apply {
            set(0, frame.size, ptsUs - firstPts, if (key) MediaCodec.BUFFER_FLAG_KEY_FRAME else 0)
        }
        m.writeSampleData(track, ByteBuffer.wrap(frame), info)
    }

    @Synchronized
    fun stop() {
        if (!isRecording) return
        isRecording = false
        try { if (track >= 0) muxer?.stop() } catch (_: Exception) {}
        cleanup()
    }

    private fun cleanup() {
        try { muxer?.release() } catch (_: Exception) {}
        muxer = null
        try { pfd?.close() } catch (_: Exception) {}
        pfd = null
        pendingUri?.let { uri ->
            if (Build.VERSION.SDK_INT >= 29) {
                if (track >= 0) {
                    context.contentResolver.update(uri, ContentValues().apply { put(MediaStore.Video.Media.IS_PENDING, 0) }, null, null)
                    lastSaved = uri
                } else context.contentResolver.delete(uri, null, null)
            }
        }
        pendingUri = null
        track = -1
    }
}

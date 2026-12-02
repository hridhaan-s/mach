package app.skyhud.video

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.RenderEffect
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.annotation.RequiresApi
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * "Better camera": the sensor can't be changed, but its output can be cleaned up.
 * Live view gets a contrast + saturation lift (GPU, Android 12+). Photos get that plus an
 * unsharp-mask sharpen, done on the full 1280×720 frame.
 */
object Enhance {
    private fun colorMatrix(): ColorMatrix {
        val contrast = 1.12f
        val t = (1f - contrast) * 128f
        val m = ColorMatrix(floatArrayOf(
            contrast, 0f, 0f, 0f, t,
            0f, contrast, 0f, 0f, t,
            0f, 0f, contrast, 0f, t,
            0f, 0f, 0f, 1f, 0f,
        ))
        m.postConcat(ColorMatrix().apply { setSaturation(1.18f) })
        return m
    }

    @RequiresApi(31)
    fun liveEffect(): RenderEffect = RenderEffect.createColorFilterEffect(ColorMatrixColorFilter(colorMatrix()))

    fun process(src: Bitmap): Bitmap {
        val w = src.width; val h = src.height
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        Canvas(out).drawBitmap(src, 0f, 0f, Paint().apply { colorFilter = ColorMatrixColorFilter(colorMatrix()) })
        sharpen(out, 0.6f)
        return out
    }

    /** Unsharp mask with a 3×3 box blur: px + amount * (px - blur). */
    private fun sharpen(bmp: Bitmap, amount: Float) {
        val w = bmp.width; val h = bmp.height
        val src = IntArray(w * h); bmp.getPixels(src, 0, w, 0, 0, w, h)
        val dst = src.copyOf()
        for (y in 1 until h - 1) {
            val row = y * w
            for (x in 1 until w - 1) {
                var r = 0; var g = 0; var b = 0
                for (dy in -1..1) for (dx in -1..1) {
                    val p = src[row + dy * w + x + dx]
                    r += (p shr 16) and 0xff; g += (p shr 8) and 0xff; b += p and 0xff
                }
                val p = src[row + x]
                fun ch(v: Int, sum: Int) = (v + amount * (v - sum / 9f)).toInt().coerceIn(0, 255)
                dst[row + x] = (0xff shl 24) or (ch((p shr 16) and 0xff, r) shl 16) or
                    (ch((p shr 8) and 0xff, g) shl 8) or ch(p and 0xff, b)
            }
        }
        bmp.setPixels(dst, 0, w, 0, 0, w, h)
    }

    fun savePhoto(ctx: Context, frame: Bitmap, enhance: Boolean): Boolean {
        val bmp = if (enhance) process(frame) else frame
        val name = "Mach_" + SimpleDateFormat("yyyyMMdd_HHmmss_SSS", Locale.US).format(Date()) + ".jpg"
        return try {
            if (Build.VERSION.SDK_INT >= 29) {
                val v = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, name)
                    put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                    put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/Mach")
                }
                val uri = ctx.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, v) ?: return false
                ctx.contentResolver.openOutputStream(uri)?.use { bmp.compress(Bitmap.CompressFormat.JPEG, 95, it) }
            } else {
                val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), "Mach").apply { mkdirs() }
                FileOutputStream(File(dir, name)).use { bmp.compress(Bitmap.CompressFormat.JPEG, 95, it) }
            }
            true
        } catch (_: Exception) { false }
    }
}

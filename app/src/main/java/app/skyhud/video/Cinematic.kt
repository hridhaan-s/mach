package app.skyhud.video

import android.content.ContentValues
import android.content.Context
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.RenderEffect
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import androidx.annotation.OptIn
import androidx.annotation.RequiresApi
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.Contrast
import androidx.media3.effect.HslAdjustment
import androidx.media3.effect.Presentation
import androidx.media3.effect.RgbMatrix
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.Transformer
import java.io.File

/**
 * Cinematic look: 2.39:1 widescreen, gentle contrast, slightly muted saturation and a warm
 * highlight / cool shadow tint ("film" grade). Used live in the viewfinder and to export a
 * graded copy of each recording.
 */
object Cinematic {
    const val ASPECT = 2.39f

    /** Warm-ish grade as a 4×5 Android colour matrix. */
    private fun grade(): ColorMatrix {
        val m = ColorMatrix(floatArrayOf(
            1.06f, 0.02f, 0f, 0f, -4f,
            0.01f, 1.00f, 0.01f, 0f, -2f,
            0f, 0.03f, 0.92f, 0f, 6f,
            0f, 0f, 0f, 1f, 0f,
        ))
        val contrast = 1.10f
        val t = (1f - contrast) * 128f
        m.postConcat(ColorMatrix(floatArrayOf(
            contrast, 0f, 0f, 0f, t,
            0f, contrast, 0f, 0f, t,
            0f, 0f, contrast, 0f, t,
            0f, 0f, 0f, 1f, 0f,
        )))
        m.postConcat(ColorMatrix().apply { setSaturation(0.88f) })
        return m
    }

    @RequiresApi(31)
    fun liveEffect(): RenderEffect = RenderEffect.createColorFilterEffect(ColorMatrixColorFilter(grade()))

    /** Warm tint for export, as a 4×4 column-major RGB matrix (Media3 convention). */
    @OptIn(UnstableApi::class)
    private val warm = RgbMatrix { _, _ ->
        floatArrayOf(
            1.06f, 0.01f, 0f, 0f,
            0.02f, 1.00f, 0.03f, 0f,
            0f, 0.01f, 0.92f, 0f,
            0f, 0f, 0f, 1f,
        )
    }

    /**
     * Writes a cinematic copy of [source] to Movies/Mach. Must be called on a thread with a
     * Looper (the main thread is fine). [done] receives true on success.
     */
    @OptIn(UnstableApi::class)
    fun export(ctx: Context, source: Uri, done: (Boolean) -> Unit) {
        val tmp = File(ctx.cacheDir, "cine_${System.currentTimeMillis()}.mp4")
        val effects = Effects(
            emptyList(),
            listOf(
                Presentation.createForAspectRatio(ASPECT, Presentation.LAYOUT_SCALE_TO_FIT_WITH_CROP),
                Contrast(0.10f),
                HslAdjustment.Builder().adjustSaturation(-12f).build(),
                warm,
            ),
        )
        val item = EditedMediaItem.Builder(MediaItem.fromUri(source)).setRemoveAudio(true).setEffects(effects).build()
        val transformer = Transformer.Builder(ctx)
            .addListener(object : Transformer.Listener {
                override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                    done(publish(ctx, tmp))
                }
                override fun onError(composition: Composition, exportResult: ExportResult, exportException: ExportException) {
                    tmp.delete(); done(false)
                }
            })
            .build()
        transformer.start(item, tmp.absolutePath)
    }

    private fun publish(ctx: Context, file: File): Boolean = try {
        val v = ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, "Mach_cinematic_" + System.currentTimeMillis() + ".mp4")
            put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
            put(MediaStore.Video.Media.RELATIVE_PATH, Environment.DIRECTORY_MOVIES + "/Mach")
        }
        val uri = ctx.contentResolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, v)
        uri != null && ctx.contentResolver.openOutputStream(uri)?.use { out -> file.inputStream().use { it.copyTo(out) }; true } == true
    } catch (_: Exception) { false } finally { file.delete() }
}

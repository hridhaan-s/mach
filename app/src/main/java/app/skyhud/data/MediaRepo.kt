package app.skyhud.data

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.provider.MediaStore
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** One photo or video that Mach saved. */
data class MediaItem(
    val uri: Uri,
    val isVideo: Boolean,
    val name: String,
    val takenMs: Long,
    val sizeBytes: Long,
    val width: Int,
    val height: Int,
    val durationMs: Long,
) {
    val cinematic get() = name.contains("cinematic", ignoreCase = true)
    val day: LocalDate get() = Instant.ofEpochMilli(takenMs).atZone(ZoneId.systemDefault()).toLocalDate()
}

/** Reads Pictures/Mach and Movies/Mach from MediaStore (files Mach created, so no permission needed). */
object MediaRepo {
    fun load(ctx: Context): List<MediaItem> = (query(ctx, false) + query(ctx, true)).sortedByDescending { it.takenMs }

    private fun query(ctx: Context, video: Boolean): List<MediaItem> {
        val base = if (video) MediaStore.Video.Media.EXTERNAL_CONTENT_URI else MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        val cols = mutableListOf(
            MediaStore.MediaColumns._ID, MediaStore.MediaColumns.DISPLAY_NAME, MediaStore.MediaColumns.DATE_ADDED,
            MediaStore.MediaColumns.SIZE, MediaStore.MediaColumns.WIDTH, MediaStore.MediaColumns.HEIGHT,
        )
        if (video) cols += MediaStore.Video.VideoColumns.DURATION
        val sel = "${MediaStore.MediaColumns.RELATIVE_PATH} LIKE ?"
        val arg = arrayOf((if (video) "Movies" else "Pictures") + "/Mach%")
        val out = ArrayList<MediaItem>()
        try {
            ctx.contentResolver.query(base, cols.toTypedArray(), sel, arg, "${MediaStore.MediaColumns.DATE_ADDED} DESC")?.use { c ->
                val iId = c.getColumnIndexOrThrow(MediaStore.MediaColumns._ID)
                val iName = c.getColumnIndexOrThrow(MediaStore.MediaColumns.DISPLAY_NAME)
                val iDate = c.getColumnIndexOrThrow(MediaStore.MediaColumns.DATE_ADDED)
                val iSize = c.getColumnIndexOrThrow(MediaStore.MediaColumns.SIZE)
                val iW = c.getColumnIndexOrThrow(MediaStore.MediaColumns.WIDTH)
                val iH = c.getColumnIndexOrThrow(MediaStore.MediaColumns.HEIGHT)
                val iDur = if (video) c.getColumnIndexOrThrow(MediaStore.Video.VideoColumns.DURATION) else -1
                while (c.moveToNext()) {
                    out += MediaItem(
                        uri = ContentUris.withAppendedId(base, c.getLong(iId)),
                        isVideo = video,
                        name = c.getString(iName) ?: "",
                        takenMs = c.getLong(iDate) * 1000,
                        sizeBytes = c.getLong(iSize),
                        width = c.getInt(iW),
                        height = c.getInt(iH),
                        durationMs = if (iDur >= 0) c.getLong(iDur) else 0,
                    )
                }
            }
        } catch (_: Exception) {}
        return out
    }

    fun delete(ctx: Context, item: MediaItem): Boolean =
        try { ctx.contentResolver.delete(item.uri, null, null) > 0 } catch (_: Exception) { false }
}

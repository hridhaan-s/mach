package app.skyhud.ui

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.util.LruCache
import android.util.Size
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBackIosNew
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import app.skyhud.data.MediaItem
import app.skyhud.data.MediaRepo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private enum class Filter(val label: String) { ALL("All"), PHOTOS("Photos"), VIDEOS("Videos"), CINE("Cinematic") }

private val thumbCache = object : LruCache<Uri, Bitmap>(24 * 1024 * 1024) {
    override fun sizeOf(key: Uri, value: Bitmap) = value.byteCount
}

@Composable
private fun rememberThumb(uri: Uri, px: Int = 320): Bitmap? {
    val ctx = LocalContext.current
    val b by produceState(thumbCache.get(uri), uri) {
        if (value == null) value = withContext(Dispatchers.IO) {
            try { ctx.contentResolver.loadThumbnail(uri, Size(px, px), null).also { thumbCache.put(uri, it) } } catch (_: Exception) { null }
        }
    }
    return b
}

/** Apple Photos-style library of everything Mach captured, grouped by day. */
@Composable
fun GalleryScreen(onClose: () -> Unit) {
    val ctx = LocalContext.current
    var reload by remember { mutableIntStateOf(0) }
    val all by produceState(emptyList<MediaItem>(), reload) { value = withContext(Dispatchers.IO) { MediaRepo.load(ctx) } }
    var filter by remember { mutableStateOf(Filter.ALL) }
    var open by remember { mutableStateOf<Int?>(null) }

    val items = when (filter) {
        Filter.ALL -> all
        Filter.PHOTOS -> all.filter { !it.isVideo }
        Filter.VIDEOS -> all.filter { it.isVideo }
        Filter.CINE -> all.filter { it.cinematic }
    }
    val byDay = items.groupBy { it.day }

    BackHandler { if (open != null) open = null else onClose() }

    Box(Modifier.fillMaxSize().background(Hud.Bg)) {
        Column(Modifier.fillMaxSize()) {
            // ---------- header ----------
            Row(Modifier.fillMaxWidth().padding(start = 12.dp, end = 20.dp, top = 12.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                GlassButton(Icons.Rounded.ArrowBackIosNew, "Back", size = 36.dp, onClick = onClose)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("Gallery", style = Hud.display.copy(fontSize = 26.sp, letterSpacing = (-0.5).sp))
                    val photos = all.count { !it.isVideo }; val videos = all.size - photos
                    Text("$photos photos · $videos videos · ${bytes(all.sumOf { it.sizeBytes })}", style = Hud.footnote)
                }
                Segmented(Filter.entries.toList(), filter, { it.label }) { filter = it }
            }

            if (items.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Rounded.PhotoLibrary, null, tint = Hud.Tertiary, modifier = Modifier.size(40.dp))
                        Spacer(Modifier.height(8.dp))
                        Text(if (all.isEmpty()) "No shots yet" else "Nothing here", style = Hud.title)
                        Text(if (all.isEmpty()) "Photos and videos you take in Mach appear here." else "Try another filter.", style = Hud.footnote)
                    }
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(120.dp),
                    contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 24.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    byDay.forEach { (day, list) ->
                        item(span = { GridItemSpan(maxLineSpan) }, key = "h$day") { DayHeader(day, list) }
                        items(list, key = { it.uri.toString() }) { m ->
                            Tile(m) { open = items.indexOf(m) }
                        }
                    }
                }
            }
        }

        AnimatedVisibility(open != null, enter = fadeIn(), exit = fadeOut()) {
            val start = open
            if (start != null && items.isNotEmpty()) {
                Viewer(items, start.coerceIn(0, items.lastIndex),
                    onClose = { open = null },
                    onDeleted = { open = null; reload++ })
            }
        }
    }
}

@Composable
private fun DayHeader(day: LocalDate, list: List<MediaItem>) {
    val today = LocalDate.now()
    val title = when (day) {
        today -> "Today"
        today.minusDays(1) -> "Yesterday"
        else -> day.format(DateTimeFormatter.ofPattern("EEE d MMM", Locale.getDefault()))
    }
    val sub = buildString {
        if (day.year != today.year || day == today || day == today.minusDays(1)) append(day.format(DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.getDefault())))
        val p = list.count { !it.isVideo }; val v = list.size - p
        if (isNotEmpty()) append("  ·  ")
        append(listOfNotNull(p.takeIf { it > 0 }?.let { "$it photo" + if (it > 1) "s" else "" },
            v.takeIf { it > 0 }?.let { "$it video" + if (it > 1) "s" else "" }).joinToString(", "))
    }
    Row(Modifier.padding(top = 16.dp, bottom = 6.dp, start = 2.dp), verticalAlignment = Alignment.Bottom) {
        Text(title, style = Hud.title.copy(fontSize = 19.sp))
        Spacer(Modifier.width(10.dp))
        Text(sub, style = Hud.footnote, modifier = Modifier.padding(bottom = 2.dp))
    }
}

@Composable
private fun Tile(m: MediaItem, onClick: () -> Unit) {
    val thumb = rememberThumb(m.uri)
    Box(Modifier.aspectRatio(1f).background(Hud.Fill).clickable(onClick = onClick)) {
        thumb?.let { Image(it.asImageBitmap(), null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()) }
        if (m.isVideo) {
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.65f to Color.Transparent, 1f to Color(0x99000000))))
            Row(Modifier.align(Alignment.BottomEnd).padding(5.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.PlayArrow, null, tint = Color.White, modifier = Modifier.size(13.dp))
                Text(duration(m.durationMs), style = Hud.footnote.copy(color = Color.White, fontSize = 10.sp))
            }
        }
        if (m.cinematic) {
            Text("CINE", style = Hud.caption.copy(color = Color.Black, fontSize = 8.sp),
                modifier = Modifier.align(Alignment.TopStart).padding(5.dp).clip(RoundedCornerShape(4.dp)).background(Hud.Accent).padding(horizontal = 4.dp, vertical = 1.dp))
        }
    }
}

// ------------------------------------------------------------------ full-screen viewer

@Composable
private fun Viewer(items: List<MediaItem>, start: Int, onClose: () -> Unit, onDeleted: () -> Unit) {
    val ctx = LocalContext.current
    val pager = rememberPagerState(initialPage = start) { items.size }
    var chrome by remember { mutableStateOf(true) }
    var info by remember { mutableStateOf(false) }
    var armDelete by remember { mutableStateOf(false) }
    val cur = items[pager.currentPage.coerceIn(0, items.lastIndex)]
    LaunchedEffect(pager.currentPage) { armDelete = false }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        HorizontalPager(pager, Modifier.fillMaxSize(), key = { items[it].uri.toString() }) { i ->
            val m = items[i]
            if (m.isVideo) VideoPage(m, active = pager.currentPage == i)
            else PhotoPage(m) { chrome = !chrome }
        }

        AnimatedVisibility(chrome, enter = fadeIn(), exit = fadeOut()) {
            Box(Modifier.fillMaxSize()) {
                Row(
                    Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(Color(0xAA000000), Color.Transparent)))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    GlassButton(Icons.Rounded.ArrowBackIosNew, "Back", size = 36.dp, onClick = onClose)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(java.text.SimpleDateFormat("EEE d MMM · HH:mm", Locale.getDefault()).format(java.util.Date(cur.takenMs)), style = Hud.title)
                        Text("${pager.currentPage + 1} of ${items.size}" + if (cur.cinematic) " · Cinematic" else "", style = Hud.footnote)
                    }
                    GlassButton(Icons.Rounded.IosShare, "Share") { share(ctx, cur) }
                    Spacer(Modifier.width(10.dp))
                    GlassButton(Icons.Rounded.Info, "Info", active = info) { info = !info }
                    Spacer(Modifier.width(10.dp))
                    GlassButton(Icons.Rounded.DeleteOutline, if (armDelete) "Tap again to delete" else "Delete",
                        tint = if (armDelete) Hud.Red else Hud.Primary) {
                        if (!armDelete) armDelete = true
                        else if (MediaRepo.delete(ctx, cur)) onDeleted()
                    }
                }
                if (armDelete) {
                    Capsule(Modifier.align(Alignment.TopEnd).padding(top = 62.dp, end = 16.dp)) {
                        Text("Tap delete again to remove", style = Hud.body.copy(color = Hud.Red))
                    }
                }
                if (info) {
                    Card(Modifier.align(Alignment.BottomStart).padding(16.dp).width(260.dp), radius = 16.dp) {
                        Column(Modifier.padding(vertical = 4.dp)) {
                            ListRow("Name") { Text(cur.name, style = Hud.code.copy(color = Hud.Secondary, fontSize = 10.sp)) }
                            RowDivider()
                            ListRow("Resolution") { Text("${cur.width} × ${cur.height}", style = Hud.code.copy(color = Hud.Secondary)) }
                            RowDivider()
                            ListRow("Size") { Text(bytes(cur.sizeBytes), style = Hud.code.copy(color = Hud.Secondary)) }
                            if (cur.isVideo) {
                                RowDivider()
                                ListRow("Length") { Text(duration(cur.durationMs), style = Hud.code.copy(color = Hud.Secondary)) }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PhotoPage(m: MediaItem, onTap: () -> Unit) {
    val ctx = LocalContext.current
    val full by produceState<Bitmap?>(thumbCache.get(m.uri), m.uri) {
        value = withContext(Dispatchers.IO) {
            try {
                ImageDecoder.decodeBitmap(ImageDecoder.createSource(ctx.contentResolver, m.uri)) { d, info, _ ->
                    val s = info.size
                    val scale = minOf(1f, 2048f / maxOf(s.width, s.height))
                    d.setTargetSize((s.width * scale).toInt(), (s.height * scale).toInt())
                }
            } catch (_: Exception) { null }
        }
    }
    Box(Modifier.fillMaxSize().clickableNoRipple(onTap), contentAlignment = Alignment.Center) {
        full?.let { Image(it.asImageBitmap(), null, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize()) }
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun VideoPage(m: MediaItem, active: Boolean) {
    val ctx = LocalContext.current
    if (!active) {
        val t = rememberThumb(m.uri, 640)
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            t?.let { Image(it.asImageBitmap(), null, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize()) }
        }
        return
    }
    val player = remember(m.uri) {
        ExoPlayer.Builder(ctx).build().apply {
            setMediaItem(androidx.media3.common.MediaItem.fromUri(m.uri))
            prepare()
            playWhenReady = true
        }
    }
    DisposableEffect(player) { onDispose { player.release() } }
    AndroidView(
        modifier = Modifier.fillMaxSize().padding(top = 56.dp),
        factory = { c ->
            PlayerView(c).apply {
                this.player = player
                setShowNextButton(false); setShowPreviousButton(false)
                setShowShuffleButton(false)
                controllerShowTimeoutMs = 2500
                setBackgroundColor(android.graphics.Color.BLACK)
            }
        },
    )
}

private fun share(ctx: Context, m: MediaItem) {
    val i = Intent(Intent.ACTION_SEND).apply {
        type = if (m.isVideo) "video/mp4" else "image/jpeg"
        putExtra(Intent.EXTRA_STREAM, m.uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    ctx.startActivity(Intent.createChooser(i, "Share").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}

private fun duration(ms: Long): String { val s = ms / 1000; return "%d:%02d".format(s / 60, s % 60) }
private fun bytes(b: Long): String = when {
    b >= 1L shl 30 -> "%.1f GB".format(b / (1L shl 30).toFloat())
    b >= 1L shl 20 -> "%.0f MB".format(b / (1L shl 20).toFloat())
    else -> "%.0f KB".format(b / 1024f)
}

/** Last capture, for the thumbnail button beside the shutter. Refreshes when [key] changes. */
@Composable
fun LastShotThumb(key: Any, onClick: () -> Unit) {
    val ctx = LocalContext.current
    val last by produceState<MediaItem?>(null, key) { value = withContext(Dispatchers.IO) { MediaRepo.load(ctx).firstOrNull() } }
    val t = last?.let { rememberThumb(it.uri) }
    Box(
        Modifier.size(46.dp).clip(RoundedCornerShape(10.dp)).background(Hud.Material).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (t != null) Image(t.asImageBitmap(), "Gallery", contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        else Icon(Icons.Rounded.PhotoLibrary, "Gallery", tint = Hud.Primary, modifier = Modifier.size(20.dp))
    }
}

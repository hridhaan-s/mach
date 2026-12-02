package app.skyhud.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import kotlin.math.floor

/** Line art over the video: an optional thirds grid and a slim altitude scale on the right edge. */
@Composable
fun HudOverlay(
    altitudeM: Float?,
    showGrid: Boolean,
    altLimitM: Float,
    modifier: Modifier = Modifier,
) {
    val tm = rememberTextMeasurer()
    Canvas(modifier.fillMaxSize()) {
        // soft vignettes so white type reads on bright sky
        drawRect(Brush.verticalGradient(0f to Color(0x66000000), 0.22f to Color.Transparent), size = Size(size.width, size.height * 0.3f))
        drawRect(Brush.verticalGradient(0.7f to Color.Transparent, 1f to Color(0x80000000)), topLeft = Offset(0f, 0f), size = size)
        if (showGrid) grid()
        altitudeScale(tm, altitudeM, altLimitM)
    }
}

private fun DrawScope.grid() {
    val c = Color(0x33FFFFFF)
    val w = 0.75.dp.toPx()
    for (i in 1..2) {
        val x = size.width * i / 3f
        val y = size.height * i / 3f
        drawLine(c, Offset(x, 0f), Offset(x, size.height), w)
        drawLine(c, Offset(0f, y), Offset(size.width, y), w)
    }
}

private fun DrawScope.altitudeScale(tm: TextMeasurer, alt: Float?, limit: Float) {
    val h = size.height * 0.5f
    val top = (size.height - h) / 2
    val x = size.width - 26.dp.toPx()
    val pxPerM = h / 8f
    val a = alt ?: 0f
    val tick = Hud.Secondary
    val w = 1.dp.toPx()

    clipRect(left = x - 60.dp.toPx(), top = top, right = size.width, bottom = top + h) {
        val lo = floor(a - 5f).toInt()
        for (m in lo..lo + 10) {
            if (m < 0) continue
            val y = center.y - (m - a) * pxPerM
            val major = m % 2 == 0
            drawLine(tick, Offset(x - (if (major) 10 else 5).dp.toPx(), y), Offset(x, y), w)
            if (major) {
                val l = tm.measure("$m", Hud.footnote.copy(color = Hud.Tertiary))
                drawText(l, topLeft = Offset(x - 14.dp.toPx() - l.size.width, y - l.size.height / 2f))
            }
        }
        // limit marker
        val ly = center.y - (limit - a) * pxPerM
        drawLine(Hud.Orange, Offset(x - 16.dp.toPx(), ly), Offset(x + 6.dp.toPx(), ly), 1.5.dp.toPx())
    }
    // fade edges of the scale
    drawLine(Hud.Hairline, Offset(x, top), Offset(x, top + h), w)
    // current-value caret
    if (alt != null) {
        val p = Path().apply {
            moveTo(x + 2.dp.toPx(), center.y)
            lineTo(x + 9.dp.toPx(), center.y - 5.dp.toPx())
            lineTo(x + 9.dp.toPx(), center.y + 5.dp.toPx()); close()
        }
        drawPath(p, Hud.Primary)
    }
}

/** Tiny line chart used inside cards (altitude history, bitrate, …). */
@Composable
fun Sparkline(values: List<Float>, color: Color, modifier: Modifier, minRange: Float = 1f) {
    Canvas(modifier) {
        if (values.size < 2) {
            drawRoundRect(Hud.Fill, size = Size(size.width, 1.dp.toPx()), topLeft = Offset(0f, size.height - 1.dp.toPx()), cornerRadius = CornerRadius(1f))
            return@Canvas
        }
        val lo = values.min()
        val hi = maxOf(values.max(), lo + minRange)
        val step = size.width / (values.size - 1)
        val path = Path()
        values.forEachIndexed { i, v ->
            val px = i * step
            val py = size.height - (v - lo) / (hi - lo) * size.height
            if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
        }
        val fill = Path().apply { addPath(path); lineTo(size.width, size.height); lineTo(0f, size.height); close() }
        drawPath(fill, Brush.verticalGradient(listOf(color.copy(alpha = 0.28f), Color.Transparent)))
        drawPath(path, color, style = Stroke(1.5.dp.toPx()))
    }
}

package app.skyhud.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.roundToInt

/**
 * The line-art layer drawn over the video: corner brackets, boresight reticle, optional
 * rule-of-thirds grid, and the altitude tape on the right edge.
 */
@Composable
fun HudOverlay(
    altitudeM: Float?,
    climbMps: Float,
    showGrid: Boolean,
    altLimitM: Float,
    modifier: Modifier = Modifier,
) {
    val tm = rememberTextMeasurer()
    Canvas(modifier.fillMaxSize()) {
        val stroke = 1.5.dp.toPx()
        if (showGrid) grid(stroke)
        brackets(stroke)
        reticle(stroke)
        altitudeTape(tm, altitudeM, climbMps, altLimitM, stroke)
    }
}

private fun DrawScope.grid(stroke: Float) {
    val c = Hud.LineFaint
    for (i in 1..2) {
        val x = size.width * i / 3f
        val y = size.height * i / 3f
        drawLine(c, Offset(x, 0f), Offset(x, size.height), stroke / 1.5f)
        drawLine(c, Offset(0f, y), Offset(size.width, y), stroke / 1.5f)
    }
}

private fun DrawScope.brackets(stroke: Float) {
    val inset = 22.dp.toPx()
    val len = 34.dp.toPx()
    val w = size.width
    val h = size.height
    val c = Hud.LineDim
    listOf(
        Triple(Offset(inset, inset), 1f, 1f),
        Triple(Offset(w - inset, inset), -1f, 1f),
        Triple(Offset(inset, h - inset), 1f, -1f),
        Triple(Offset(w - inset, h - inset), -1f, -1f),
    ).forEach { (p, sx, sy) ->
        drawLine(c, p, p + Offset(len * sx, 0f), stroke, StrokeCap.Square)
        drawLine(c, p, p + Offset(0f, len * sy), stroke, StrokeCap.Square)
    }
}

private fun DrawScope.reticle(stroke: Float) {
    val c = center
    val r = 26.dp.toPx()
    val gap = 8.dp.toPx()
    val tick = 14.dp.toPx()
    val col = Hud.Line
    // broken circle
    for (k in 0 until 4) {
        drawArc(col, startAngle = k * 90f + 12f, sweepAngle = 66f, useCenter = false,
            topLeft = c - Offset(r, r), size = Size(r * 2, r * 2), style = Stroke(stroke))
    }
    drawLine(col, c + Offset(-r - tick, 0f), c + Offset(-r + gap / 2, 0f), stroke)
    drawLine(col, c + Offset(r - gap / 2, 0f), c + Offset(r + tick, 0f), stroke)
    drawLine(col, c + Offset(0f, -r - tick), c + Offset(0f, -r + gap / 2), stroke)
    drawCircle(col, 2.dp.toPx(), c)
    // waterline "W" symbol, the boresight of the camera
    val wl = Path().apply {
        val y = c.y + r + 34.dp.toPx()
        val s = 9.dp.toPx()
        moveTo(c.x - 5 * s, y); lineTo(c.x - 2 * s, y); lineTo(c.x - s, y + s)
        lineTo(c.x, y); lineTo(c.x + s, y + s); lineTo(c.x + 2 * s, y); lineTo(c.x + 5 * s, y)
    }
    drawPath(wl, Hud.Amber, style = Stroke(stroke))
}

private fun DrawScope.altitudeTape(
    tm: TextMeasurer, alt: Float?, climb: Float, limit: Float, stroke: Float,
) {
    val tapeH = size.height * 0.56f
    val top = (size.height - tapeH) / 2
    val x = size.width - 96.dp.toPx()
    val pxPerM = tapeH / 10f // 10 m visible
    val a = alt ?: 0f
    val col = if (alt == null) Hud.LineFaint else Hud.LineDim

    drawLine(col, Offset(x, top), Offset(x, top + tapeH), stroke)
    clipRect(top = top, bottom = top + tapeH) {
        val lowest = floor(a - 5f).toInt() - 1
        for (m in lowest..lowest + 12) {
            if (m < 0) continue
            for (half in 0..1) {
                val v = m + half * 0.5f
                val y = center.y - (v - a) * pxPerM
                val major = half == 0
                drawLine(col, Offset(x, y), Offset(x + (if (major) 14 else 7).dp.toPx(), y), stroke)
                if (major && m % 2 == 0) {
                    val l = tm.measure("$m", Hud.small)
                    drawText(l, topLeft = Offset(x + 18.dp.toPx(), y - l.size.height / 2f))
                }
            }
        }
        // altitude limit line
        val ly = center.y - (limit - a) * pxPerM
        drawLine(Hud.Amber, Offset(x - 10.dp.toPx(), ly), Offset(x + 40.dp.toPx(), ly), stroke * 1.4f,
            pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(10f, 8f)))
    }
    // pointer at current altitude
    val p = Path().apply {
        moveTo(x - 2.dp.toPx(), center.y)
        lineTo(x - 12.dp.toPx(), center.y - 7.dp.toPx())
        lineTo(x - 12.dp.toPx(), center.y + 7.dp.toPx()); close()
    }
    drawPath(p, if (alt == null) Hud.LineFaint else Hud.Line)

    // climb-rate bar left of the tape
    if (alt != null && abs(climb) > 0.05f) {
        val bx = x - 22.dp.toPx()
        val len = (climb.coerceIn(-3f, 3f) / 3f) * (tapeH / 2.4f)
        drawLine(if (climb > 0) Hud.Line else Hud.Amber, Offset(bx, center.y), Offset(bx, center.y - len), 4.dp.toPx(), StrokeCap.Round)
    }

    val lab = tm.measure("ALT  m", Hud.label)
    drawText(lab, topLeft = Offset(x - 4.dp.toPx(), top - lab.size.height - 6.dp.toPx()))
    val vs = tm.measure("VS ${if (climb >= 0) "+" else ""}${(climb * 10).roundToInt() / 10f}", Hud.small)
    drawText(vs, topLeft = Offset(x - 4.dp.toPx(), top + tapeH + 6.dp.toPx()))
}

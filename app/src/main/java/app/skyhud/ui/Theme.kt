package app.skyhud.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.sp

/** One palette for the whole HUD: phosphor green lines, amber cautions, red warnings, glass panels. */
object Hud {
    val Line = Color(0xFF7CFFB2)
    val LineDim = Color(0x997CFFB2)
    val LineFaint = Color(0x337CFFB2)
    val Amber = Color(0xFFFFC24B)
    val Red = Color(0xFFFF5A52)
    val Text = Color(0xFFEAF7EF)
    val TextDim = Color(0xB3EAF7EF)
    val Glass = Color(0x7305080A)
    val GlassStroke = Color(0x40FFFFFF)
    val Bg = Color(0xFF05080A)

    val Mono = FontFamily.Monospace

    val big = TextStyle(fontFamily = Mono, fontWeight = FontWeight.SemiBold, fontSize = 30.sp, color = Text)
    val mid = TextStyle(fontFamily = Mono, fontWeight = FontWeight.Medium, fontSize = 15.sp, color = Text)
    val small = TextStyle(fontFamily = Mono, fontWeight = FontWeight.Medium, fontSize = 11.sp, color = TextDim, letterSpacing = 1.2.sp)
    val label = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 10.sp, color = LineDim, letterSpacing = 2.sp)
}

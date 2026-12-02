package app.skyhud.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import app.skyhud.R

/**
 * Mach design tokens. Modelled on Apple's dark materials: white type in three strengths,
 * hairline separators, one accent (yellow), and system green/orange/red used only for state.
 * Every number uses tabular figures so readouts don't jitter as they change.
 */
object Hud {
    val Primary = Color(0xFFFFFFFF)
    val Secondary = Color(0x99EBEBF5)   // 60%
    val Tertiary = Color(0x4DEBEBF5)    // 30%
    val Hairline = Color(0x1FFFFFFF)
    val Material = Color(0xB31C1C1E)    // thick dark material
    val MaterialThin = Color(0x731C1C1E)
    val Fill = Color(0x26787880)

    val Accent = Color(0xFFFFD60A)      // system yellow
    val Green = Color(0xFF30D158)
    val Orange = Color(0xFFFF9F0A)
    val Red = Color(0xFFFF453A)
    val Blue = Color(0xFF0A84FF)

    val Bg = Color(0xFF000000)

    @OptIn(ExperimentalTextApi::class)
    private fun inter(w: Int) = Font(
        R.font.inter, FontWeight(w),
        variationSettings = FontVariation.Settings(FontVariation.weight(w)),
    )

    val Sans = FontFamily(inter(400), inter(500), inter(600), inter(700))
    val Mono = FontFamily.Monospace

    private const val TNUM = "tnum"

    /** Big instrument number, e.g. altitude. */
    val display = TextStyle(fontFamily = Sans, fontWeight = FontWeight.SemiBold, fontSize = 40.sp,
        letterSpacing = (-0.8).sp, color = Primary, fontFeatureSettings = TNUM)
    val title = TextStyle(fontFamily = Sans, fontWeight = FontWeight.SemiBold, fontSize = 17.sp,
        letterSpacing = (-0.2).sp, color = Primary, fontFeatureSettings = TNUM)
    val body = TextStyle(fontFamily = Sans, fontWeight = FontWeight.Medium, fontSize = 13.sp,
        color = Primary, fontFeatureSettings = TNUM)
    val unit = TextStyle(fontFamily = Sans, fontWeight = FontWeight.Medium, fontSize = 13.sp, color = Secondary)
    /** Small uppercase label above a value. */
    val caption = TextStyle(fontFamily = Sans, fontWeight = FontWeight.SemiBold, fontSize = 9.5.sp,
        letterSpacing = 0.7.sp, color = Secondary)
    val footnote = TextStyle(fontFamily = Sans, fontWeight = FontWeight.Medium, fontSize = 11.sp,
        color = Secondary, fontFeatureSettings = TNUM)
    /** Diagnostics table values. */
    val code = TextStyle(fontFamily = Mono, fontSize = 11.sp, color = Primary)
}

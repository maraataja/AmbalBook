package com.ambalbook.ui.theme

import androidx.compose.foundation.shape.CornerSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.ambalbook.R

// ── Палитра: графит + мрамор ──────────────────────────────────────────────
object Ambal {
    val Obsidian = Color(0xFF0D0E0F)
    val Graphite = Color(0xFF121314)
    val Graphite2 = Color(0xFF18191B)
    val Graphite3 = Color(0xFF202124)
    val Graphite4 = Color(0xFF2A2C2F)
    val Iron = Color(0xFF3A3C40)
    val Steel = Color(0xFF5A5D62)
    val Ash = Color(0xFF8A8D92)
    val Stone = Color(0xFFB9BBBE)
    val Marble = Color(0xFFF3F1EC)
    val White = Color(0xFFFFFFFF)
}

// ── Шрифты ────────────────────────────────────────────────────────────────
// Forum — римская антиква с кириллицей (заголовки, «высеченные в камне»).
// Oswald — узкий спортивный гротеск (цифры, метки, кнопки).
// Manrope — нейтральный текст.
@OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)
private fun variable(res: Int, w: Int) = Font(
    res, FontWeight(w), variationSettings = FontVariation.Settings(FontVariation.weight(w))
)

val Forum = FontFamily(Font(R.font.forum, FontWeight.Normal))

@OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)
val Oswald = FontFamily(
    variable(R.font.oswald, 300), variable(R.font.oswald, 400), variable(R.font.oswald, 500),
    variable(R.font.oswald, 600), variable(R.font.oswald, 700),
)

@OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)
val Manrope = FontFamily(
    variable(R.font.manrope, 400), variable(R.font.manrope, 500), variable(R.font.manrope, 600),
    variable(R.font.manrope, 700), variable(R.font.manrope, 800),
)

private val AmbalTypography = Typography(
    displayLarge = TextStyle(fontFamily = Forum, fontSize = 52.sp, lineHeight = 56.sp, letterSpacing = 0.04.em),
    displayMedium = TextStyle(fontFamily = Forum, fontSize = 40.sp, lineHeight = 44.sp, letterSpacing = 0.04.em),
    displaySmall = TextStyle(fontFamily = Forum, fontSize = 32.sp, lineHeight = 36.sp, letterSpacing = 0.04.em),
    headlineLarge = TextStyle(fontFamily = Forum, fontSize = 30.sp, lineHeight = 34.sp, letterSpacing = 0.06.em),
    headlineMedium = TextStyle(fontFamily = Forum, fontSize = 26.sp, lineHeight = 30.sp, letterSpacing = 0.06.em),
    headlineSmall = TextStyle(fontFamily = Forum, fontSize = 22.sp, lineHeight = 26.sp, letterSpacing = 0.06.em),
    titleLarge = TextStyle(fontFamily = Oswald, fontWeight = FontWeight.Medium, fontSize = 20.sp, lineHeight = 24.sp, letterSpacing = 0.08.em),
    titleMedium = TextStyle(fontFamily = Oswald, fontWeight = FontWeight.Medium, fontSize = 16.sp, lineHeight = 20.sp, letterSpacing = 0.1.em),
    titleSmall = TextStyle(fontFamily = Oswald, fontWeight = FontWeight.Medium, fontSize = 14.sp, lineHeight = 18.sp, letterSpacing = 0.12.em),
    bodyLarge = TextStyle(fontFamily = Manrope, fontWeight = FontWeight.Medium, fontSize = 16.sp, lineHeight = 24.sp),
    bodyMedium = TextStyle(fontFamily = Manrope, fontWeight = FontWeight.Medium, fontSize = 14.sp, lineHeight = 20.sp),
    bodySmall = TextStyle(fontFamily = Manrope, fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 16.sp),
    labelLarge = TextStyle(fontFamily = Oswald, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, letterSpacing = 0.16.em),
    labelMedium = TextStyle(fontFamily = Oswald, fontWeight = FontWeight.Medium, fontSize = 12.sp, letterSpacing = 0.16.em),
    labelSmall = TextStyle(fontFamily = Oswald, fontWeight = FontWeight.Medium, fontSize = 10.sp, letterSpacing = 0.2.em),
)

/** Числа на табло: узкий Oswald с моноширинными цифрами. */
val NumberStyle = TextStyle(
    fontFamily = Oswald, fontWeight = FontWeight.Medium, fontFeatureSettings = "tnum", letterSpacing = 0.02.em,
)

private val Sharp = RoundedCornerShape(CornerSize(0))

private val AmbalShapes = Shapes(
    extraSmall = Sharp, small = Sharp, medium = Sharp, large = Sharp, extraLarge = Sharp,
)

private val Scheme = darkColorScheme(
    primary = Ambal.Marble,
    onPrimary = Ambal.Graphite,
    primaryContainer = Ambal.Graphite4,
    onPrimaryContainer = Ambal.Marble,
    inversePrimary = Ambal.Graphite,
    secondary = Ambal.Stone,
    onSecondary = Ambal.Graphite,
    secondaryContainer = Ambal.Graphite4,
    onSecondaryContainer = Ambal.Marble,
    tertiary = Ambal.Ash,
    onTertiary = Ambal.Graphite,
    tertiaryContainer = Ambal.Graphite3,
    onTertiaryContainer = Ambal.Marble,
    background = Ambal.Graphite,
    onBackground = Ambal.Marble,
    surface = Ambal.Graphite,
    onSurface = Ambal.Marble,
    surfaceVariant = Ambal.Graphite3,
    onSurfaceVariant = Ambal.Ash,
    surfaceTint = Color.Transparent,
    inverseSurface = Ambal.Marble,
    inverseOnSurface = Ambal.Graphite,
    error = Color(0xFFE8E2DA),
    onError = Ambal.Graphite,
    errorContainer = Ambal.Graphite4,
    onErrorContainer = Ambal.Marble,
    outline = Ambal.Iron,
    outlineVariant = Ambal.Graphite4,
    scrim = Color(0xCC000000),
    surfaceBright = Ambal.Graphite4,
    surfaceDim = Ambal.Obsidian,
    surfaceContainerLowest = Ambal.Obsidian,
    surfaceContainerLow = Ambal.Graphite2,
    surfaceContainer = Ambal.Graphite2,
    surfaceContainerHigh = Ambal.Graphite3,
    surfaceContainerHighest = Ambal.Graphite4,
)

@Composable
fun AmbalTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = Scheme,
        typography = AmbalTypography,
        shapes = AmbalShapes,
        content = content,
    )
}

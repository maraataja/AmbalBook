package com.ambalbook.ui.theme

import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.ambalbook.R

// ── Палитра ───────────────────────────────────────────────────────────────
// Монохром «графит + молоко». Бронза — прогресс и выделение, красный — главное действие и перебор.
// Правило выбора: выбранное инвертируется (молоко на графите), бронза только для «сколько сделано»,
// красный — одна главная кнопка на экране и предупреждения.
// Имена Graphite*/Iron/Steel/Ash/Stone — ступени шкалы «тёмный → светлый»; Marble — молоко (основной текст).
object Ambal {
    val Ink = Color(0xFF0D0E10)           // тени, самые глубокие провалы
    val Obsidian = Color(0xFF121315)      // нижняя панель
    val Graphite = Color(0xFF17181B)      // фон
    val Graphite2 = Color(0xFF1F2124)     // карточки
    val Graphite3 = Color(0xFF282A2E)     // приподнятые поверхности, поля ввода
    val Graphite4 = Color(0xFF35383D)     // разделители, дорожки индикаторов
    val Iron = Color(0xFF4A4D53)
    val Steel = Color(0xFF74777D)         // неактивное
    val Ash = Color(0xFF9E9B95)           // вторичный текст
    val Stone = Color(0xFFC6C1B8)
    val Marble = Color(0xFFEAE5DB)        // молоко — основной текст, инверсные плашки
    val White = Color(0xFFF7F3EB)

    val Bronze = Color(0xFFB08D57)
    val BronzeDark = Color(0xFF6E5634)
    val BronzeLight = Color(0xFFD3B07A)
    val Red = Color(0xFFB3242B)
    val RedDark = Color(0xFF5E1216)
    val RedLight = Color(0xFFD8453C)
}

// ── Форма ─────────────────────────────────────────────────────────────────
// Фирменный срез: скошены верхний-левый и нижний-правый углы — силуэт клинка/щита.
object Cut {
    fun of(size: Dp) = CutCornerShape(topStart = size, bottomEnd = size)
    val XS = of(4.dp)    // метки, бейджи
    val S = of(8.dp)     // кнопки, теги, иконки
    val M = of(12.dp)    // поля, плитки
    val L = of(16.dp)    // карточки
}

// ── Шрифты ────────────────────────────────────────────────────────────────
// Tektur — рубленая гарнитура со скошенными углами: заголовки, кнопки, цифры (узкое начертание).
// Onest — современный гротеск с хорошей кириллицей: текст и подписи.
@OptIn(ExperimentalTextApi::class)
private fun tektur(weight: Int, width: Float) = Font(
    R.font.tektur, FontWeight(weight),
    variationSettings = FontVariation.Settings(FontVariation.weight(weight), FontVariation.width(width)),
)

@OptIn(ExperimentalTextApi::class)
private fun onest(weight: Int) = Font(
    R.font.onest, FontWeight(weight),
    variationSettings = FontVariation.Settings(FontVariation.weight(weight)),
)

/** Узкий Tektur — крупные заголовки и табло. */
val Display = FontFamily(tektur(600, 78f), tektur(700, 78f), tektur(800, 78f), tektur(900, 75f))

/** Tektur нормальной ширины — кнопки, короткие метки. */
val Tektur = FontFamily(tektur(500, 100f), tektur(600, 100f), tektur(700, 100f), tektur(800, 100f))

val Onest = FontFamily(onest(400), onest(500), onest(600), onest(700))

private val AmbalTypography = Typography(
    displayLarge = TextStyle(fontFamily = Display, fontWeight = FontWeight.ExtraBold, fontSize = 60.sp, lineHeight = 58.sp, letterSpacing = 0.01.em),
    displayMedium = TextStyle(fontFamily = Display, fontWeight = FontWeight.ExtraBold, fontSize = 44.sp, lineHeight = 44.sp, letterSpacing = 0.01.em),
    displaySmall = TextStyle(fontFamily = Display, fontWeight = FontWeight.ExtraBold, fontSize = 36.sp, lineHeight = 36.sp, letterSpacing = 0.01.em),
    headlineLarge = TextStyle(fontFamily = Display, fontWeight = FontWeight.Bold, fontSize = 30.sp, lineHeight = 32.sp, letterSpacing = 0.01.em),
    headlineMedium = TextStyle(fontFamily = Display, fontWeight = FontWeight.Bold, fontSize = 26.sp, lineHeight = 28.sp, letterSpacing = 0.01.em),
    headlineSmall = TextStyle(fontFamily = Display, fontWeight = FontWeight.Bold, fontSize = 22.sp, lineHeight = 24.sp, letterSpacing = 0.01.em),
    titleLarge = TextStyle(fontFamily = Onest, fontWeight = FontWeight.SemiBold, fontSize = 20.sp, lineHeight = 26.sp),
    titleMedium = TextStyle(fontFamily = Onest, fontWeight = FontWeight.SemiBold, fontSize = 17.sp, lineHeight = 22.sp),
    titleSmall = TextStyle(fontFamily = Onest, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, lineHeight = 20.sp),
    bodyLarge = TextStyle(fontFamily = Onest, fontWeight = FontWeight.Normal, fontSize = 16.sp, lineHeight = 23.sp),
    bodyMedium = TextStyle(fontFamily = Onest, fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 20.sp),
    bodySmall = TextStyle(fontFamily = Onest, fontWeight = FontWeight.Normal, fontSize = 12.sp, lineHeight = 16.sp),
    labelLarge = TextStyle(fontFamily = Tektur, fontWeight = FontWeight.Bold, fontSize = 14.sp, letterSpacing = 0.1.em),
    labelMedium = TextStyle(fontFamily = Onest, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, letterSpacing = 0.08.em),
    labelSmall = TextStyle(fontFamily = Onest, fontWeight = FontWeight.SemiBold, fontSize = 10.sp, letterSpacing = 0.1.em),
)

/** Рубленая подпись заголовков разделов и вкладок (всегда капсом). */
val SectionStyle = TextStyle(fontFamily = Tektur, fontWeight = FontWeight.Bold, fontSize = 14.sp, lineHeight = 18.sp, letterSpacing = 0.08.em)

/** Цифры на табло: узкий Tektur с табличными цифрами. */
val NumberStyle = TextStyle(fontFamily = Display, fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum")

private val AmbalShapes = Shapes(extraSmall = Cut.XS, small = Cut.S, medium = Cut.M, large = Cut.L, extraLarge = CutCornerShape(topStart = 20.dp, topEnd = 0.dp))

private val Scheme = darkColorScheme(
    primary = Ambal.Bronze,
    onPrimary = Ambal.Graphite,
    primaryContainer = Ambal.BronzeDark,
    onPrimaryContainer = Ambal.Marble,
    inversePrimary = Ambal.Graphite,
    secondary = Ambal.Red,
    onSecondary = Ambal.White,
    secondaryContainer = Ambal.Graphite4,
    onSecondaryContainer = Ambal.Marble,
    tertiary = Ambal.Stone,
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
    error = Ambal.RedLight,
    onError = Ambal.White,
    errorContainer = Ambal.RedDark,
    onErrorContainer = Ambal.Marble,
    outline = Ambal.Graphite4,
    outlineVariant = Ambal.Graphite3,
    scrim = Color(0xD9000000),
    surfaceBright = Ambal.Graphite4,
    surfaceDim = Ambal.Obsidian,
    surfaceContainerLowest = Ambal.Obsidian,
    surfaceContainerLow = Ambal.Graphite2,
    surfaceContainer = Ambal.Graphite2,
    surfaceContainerHigh = Ambal.Graphite2,
    surfaceContainerHighest = Ambal.Graphite3,
)

@Composable
fun AmbalTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = Scheme, typography = AmbalTypography, shapes = AmbalShapes, content = content)
}

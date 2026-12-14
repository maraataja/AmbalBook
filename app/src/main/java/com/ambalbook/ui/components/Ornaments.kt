package com.ambalbook.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ambalbook.ui.theme.Ambal
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

// Орнаменты: гранёный щит, Λ, лавр. Сдержанные акценты в угловатом монохромном интерфейсе.

// ── Лавровый венок ────────────────────────────────────────────────────────

/** Две лавровые ветви, сходящиеся внизу. [grow] 0..1 — анимация «прорастания». */
@Composable
fun Laurel(modifier: Modifier = Modifier, color: Color = Ambal.Bronze, leavesPerSide: Int = 8, grow: Float = 1f) {
    Canvas(modifier) { drawLaurel(color, leavesPerSide, grow) }
}

fun DrawScope.drawLaurel(color: Color, leavesPerSide: Int = 8, grow: Float = 1f) {
    val c = center
    val r = size.minDimension / 2f * 0.84f
    val leafLen = r * 0.30f
    val leafW = leafLen * 0.36f
    val stem = 1.2.dp.toPx()
    val dark = color.copy(red = color.red * 0.7f, green = color.green * 0.7f, blue = color.blue * 0.7f)
    val start = 100.0
    val end = 255.0
    val shown = (leavesPerSide * grow).toInt()
    for (side in listOf(-1f, 1f)) {
        val path = Path()
        val steps = 32
        for (k in 0..steps) {
            val a = Math.toRadians(start + (end - start) * k / steps * grow)
            val x = c.x + side * -r * cos(a).toFloat()
            val y = c.y + r * sin(a).toFloat()
            if (k == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(path, dark, style = Stroke(stem, cap = StrokeCap.Round))
        for (i in 0 until shown) {
            val t = (i + 0.6) / leavesPerSide
            val a = Math.toRadians(start + (end - start) * t)
            val px = c.x + side * -r * cos(a).toFloat()
            val py = c.y + r * sin(a).toFloat()
            val tx = side * r * sin(a).toFloat()
            val ty = r * cos(a).toFloat()
            val tangentDeg = Math.toDegrees(atan2(ty.toDouble(), tx.toDouble())).toFloat()
            val scale = 1f - 0.35f * t.toFloat()
            for (outward in listOf(true, false)) {
                rotate(tangentDeg + side * (if (outward) -38f else 38f), Offset(px, py)) {
                    val len = leafLen * scale * (if (outward) 1f else 0.85f)
                    val w = leafW * scale
                    val leaf = Path().apply {
                        moveTo(px, py)
                        quadraticTo(px + len * 0.45f, py - w, px + len, py)
                        quadraticTo(px + len * 0.45f, py + w, px, py)
                        close()
                    }
                    drawPath(leaf, if (outward) color else dark)
                }
            }
        }
    }
}

// ── Щит и эмблема ─────────────────────────────────────────────────────────

/** Правильный восьмиугольник, вписанный в окружность [r] (грань сверху — «гранёный щит»). */
fun octagon(c: Offset, r: Float): Path = Path().apply {
    for (k in 0 until 8) {
        val a = Math.toRadians(22.5 + 45.0 * k - 90.0)
        val x = c.x + r * cos(a).toFloat()
        val y = c.y + r * sin(a).toFloat()
        if (k == 0) moveTo(x, y) else lineTo(x, y)
    }
    close()
}

/** Буква Λ из трёх отрезков с ровной толщиной штриха. */
private fun lambda(c: Offset, r: Float, w: Float): Path = Path().apply {
    moveTo(c.x, c.y - r * 0.52f)
    lineTo(c.x + r * 0.46f, c.y + r * 0.46f)
    lineTo(c.x + r * 0.46f - w * 1.7f, c.y + r * 0.46f)
    lineTo(c.x, c.y - r * 0.52f + w * 2.7f)
    lineTo(c.x - r * 0.46f + w * 1.7f, c.y + r * 0.46f)
    lineTo(c.x - r * 0.46f, c.y + r * 0.46f)
    close()
}

/** Гранёный щит: бронзовый обод и красное поле. В центре — «+» (кнопка добавления) или Λ (эмблема); [glyph] — масштаб знака. */
fun DrawScope.drawAspis(plus: Boolean = true, glyph: Float = 1f) {
    val r = size.minDimension / 2f
    val c = center
    drawPath(octagon(c, r), Brush.linearGradient(listOf(Ambal.BronzeLight, Ambal.BronzeDark), c - Offset(r, r), c + Offset(r, r)))
    drawPath(octagon(c, r * 0.84f), Brush.verticalGradient(listOf(Ambal.RedLight, Ambal.Red, Ambal.RedDark), c.y - r, c.y + r))
    drawPath(octagon(c, r * 0.84f), Ambal.Ink.copy(alpha = 0.5f), style = Stroke(1.dp.toPx()))
    if (plus) {
        val w = r * 0.13f
        val l = r * 0.40f
        drawRect(Ambal.White, Offset(c.x - l, c.y - w / 2), Size(l * 2, w))
        drawRect(Ambal.White, Offset(c.x - w / 2, c.y - l), Size(w, l * 2))
    } else {
        drawPath(lambda(c, r * glyph, r * glyph * 0.12f), Ambal.White)
    }
}

/** Эмблема приложения: гранёный щит с Λ. [outline] — контурный вариант для пустых состояний. */
@Composable
fun Emblem(modifier: Modifier = Modifier, outline: Boolean = false) {
    Canvas(modifier) {
        if (!outline) { drawAspis(plus = false); return@Canvas }
        val r = size.minDimension / 2f
        drawPath(octagon(center, r - 1.dp.toPx()), Ambal.Iron, style = Stroke(1.5.dp.toPx()))
        drawPath(octagon(center, r * 0.78f), Ambal.Graphite2)
        drawPath(lambda(center, r * 0.92f, r * 0.1f), Ambal.Bronze)
    }
}

/**
 * Индикатор-щит: восьмигранная дорожка, бронза заполняет её по часовой стрелке от верха, перебор — красным.
 * Когда норма выполнена (90–110 %), вокруг вырастает лавровый венок.
 */
@Composable
fun AspisGauge(
    progress: Float,
    modifier: Modifier = Modifier,
    stroke: Dp = 6.dp,
    content: @Composable BoxScope.() -> Unit,
) {
    val p by animateFloatAsState(progress.coerceIn(0f, 1.5f), tween(1200, easing = FastOutSlowInEasing), label = "ring")
    val victory = progress in 0.9f..1.1f
    val laurel by animateFloatAsState(if (victory) 1f else 0f, tween(1400, easing = FastOutSlowInEasing), label = "laurel")
    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.matchParentSize()) {
            if (laurel > 0f) drawLaurel(Ambal.Bronze, 9, laurel)
            val s = stroke.toPx()
            val r = size.minDimension / 2f * 0.74f
            // путь начинается с середины верхней грани
            val ring = octagon(center, r)
            // верхняя грань замыкает контур, её середина — на 15/16 длины
            val path = Path().apply {
                val m = PathMeasure().apply { setPath(ring, false) }
                val mid = m.length * 15f / 16f
                m.getSegment(mid, m.length, this, true)
                m.getSegment(0f, mid, this, false)
            }
            val measure = PathMeasure().apply { setPath(path, false) }
            val len = measure.length
            drawPath(ring, Ambal.Graphite4, style = Stroke(s))
            // риски на вершинах
            for (k in 0 until 8) {
                val a = Math.toRadians(22.5 + 45.0 * k - 90.0)
                val o = Offset(center.x + (r + s) * cos(a).toFloat(), center.y + (r + s) * sin(a).toFloat())
                drawCircle(Ambal.Iron, 1.2.dp.toPx(), o)
            }
            fun seg(from: Float, to: Float, color: Color) {
                if (to <= from) return
                val out = Path()
                measure.getSegment(from * len, to * len, out, true)
                drawPath(out, color, style = Stroke(s, join = StrokeJoin.Miter))
            }
            seg(0f, p.coerceAtMost(1f), Ambal.Bronze)
            if (p > 1f) seg(0f, (p - 1f).coerceAtMost(1f), Ambal.Red)
        }
        content()
    }
}

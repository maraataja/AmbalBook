package com.ambalbook.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.ambalbook.domain.LoadStatus
import com.ambalbook.domain.MuscleStat
import com.ambalbook.domain.model.Muscle
import com.ambalbook.ui.theme.Ambal

/**
 * Карта нагрузки: угловатый силуэт из полигонов (вид спереди и сзади).
 * Заливка — доля от верхней границы нормы подходов; перегруз — штриховка, недогруз — пунктирный контур.
 */
private typealias Poly = List<Pair<Float, Float>>

private const val W = 100f
private const val H = 200f

private fun mirror(p: Poly): Poly = p.map { (x, y) -> W - x to y }

private val headPoly: Poly = listOf(44f to 4f, 56f to 4f, 59f to 13f, 55f to 23f, 45f to 23f, 41f to 13f)
private val neckPoly: Poly = listOf(46f to 23f, 54f to 23f, 55f to 29f, 45f to 29f)

private val frontLeft: Map<Muscle, List<Poly>> = mapOf(
    Muscle.TRAPS to listOf(listOf(45f to 27f, 46f to 31f, 37f to 33f)),
    Muscle.SHOULDERS to listOf(listOf(36f to 33f, 28f to 36f, 25f to 46f, 30f to 50f, 35f to 42f)),
    Muscle.CHEST to listOf(listOf(49f to 33f, 37f to 34f, 33f to 43f, 36f to 51f, 49f to 52f)),
    Muscle.BICEPS to listOf(listOf(29f to 52f, 25f to 48f, 22f to 58f, 24f to 68f, 29f to 64f, 31f to 56f)),
    Muscle.FOREARMS to listOf(listOf(23f to 70f, 29f to 66f, 28f to 77f, 24f to 92f, 19f to 92f, 20f to 80f)),
    Muscle.ABS to listOf(listOf(49f to 54f, 41f to 54f, 41f to 88f, 49f to 94f)),
    Muscle.OBLIQUES to listOf(listOf(39f to 54f, 35f to 53f, 33f to 66f, 35f to 84f, 39f to 88f)),
    Muscle.QUADS to listOf(listOf(48f to 99f, 37f to 92f, 31f to 105f, 32f to 130f, 36f to 142f, 44f to 140f, 47f to 118f)),
    Muscle.CALVES to listOf(listOf(35f to 152f, 43f to 152f, 42f to 175f, 38f to 188f, 35f to 180f, 33f to 165f)),
)

private val backLeft: Map<Muscle, List<Poly>> = mapOf(
    Muscle.TRAPS to listOf(listOf(50f to 25f, 44f to 27f, 36f to 33f, 42f to 37f, 50f to 48f)),
    Muscle.SHOULDERS to listOf(listOf(36f to 33f, 28f to 36f, 25f to 46f, 30f to 50f, 35f to 40f)),
    Muscle.TRICEPS to listOf(listOf(29f to 52f, 25f to 48f, 22f to 58f, 24f to 68f, 29f to 64f, 31f to 56f)),
    Muscle.FOREARMS to listOf(listOf(23f to 70f, 29f to 66f, 28f to 77f, 24f to 92f, 19f to 92f, 20f to 80f)),
    Muscle.BACK to listOf(listOf(49f to 49f, 42f to 38f, 34f to 42f, 34f to 56f, 40f to 72f, 49f to 76f)),
    Muscle.LOWER_BACK to listOf(listOf(49f to 78f, 40f to 74f, 39f to 88f, 49f to 92f)),
    Muscle.GLUTES to listOf(listOf(49f to 94f, 39f to 90f, 33f to 100f, 35f to 112f, 43f to 115f, 49f to 109f)),
    Muscle.HAMSTRINGS to listOf(listOf(48f to 117f, 43f to 117f, 35f to 114f, 32f to 128f, 36f to 142f, 44f to 140f, 47f to 128f)),
    Muscle.CALVES to listOf(listOf(34f to 150f, 44f to 150f, 45f to 162f, 42f to 178f, 37f to 182f, 33f to 164f)),
)

/** Нейтральные элементы силуэта (кисти, колени, стопы). */
private val neutralLeft: List<Poly> = listOf(
    listOf(19f to 94f, 24f to 94f, 25f to 103f, 18f to 103f),
    listOf(34f to 143f, 44f to 141f, 43f to 149f, 35f to 149f),
    listOf(36f to 190f, 42f to 190f, 45f to 197f, 33f to 197f),
)

private fun Poly.path(sx: Float, sy: Float, ox: Float): Path = Path().apply {
    forEachIndexed { i, (x, y) -> if (i == 0) moveTo(ox + x * sx, y * sy) else lineTo(ox + x * sx, y * sy) }
    close()
}

private fun Poly.contains(px: Float, py: Float): Boolean {
    var inside = false
    var j = size - 1
    for (i in indices) {
        val (xi, yi) = this[i]
        val (xj, yj) = this[j]
        if ((yi > py) != (yj > py) && px < (xj - xi) * (py - yi) / (yj - yi) + xi) inside = !inside
        j = i
    }
    return inside
}

private fun full(map: Map<Muscle, List<Poly>>): Map<Muscle, List<Poly>> =
    map.mapValues { (_, polys) -> polys + polys.map(::mirror) }

private val FRONT = full(frontLeft)
private val BACK = full(backLeft)
private val NEUTRAL = neutralLeft + neutralLeft.map(::mirror) + listOf(headPoly, neckPoly)

@Composable
fun BodyMap(
    stats: List<MuscleStat>,
    selected: Muscle?,
    onSelect: (Muscle?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val byMuscle = remember(stats) { stats.associateBy { it.muscle } }
    val appear = remember { Animatable(0f) }
    LaunchedEffect(stats) { appear.snapTo(0f); appear.animateTo(1f, tween(900, easing = FastOutSlowInEasing)) }

    Column(modifier) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            listOf("ANTERIOR · СПЕРЕДИ" to FRONT, "POSTERIOR · СЗАДИ" to BACK).forEach { (label, map) ->
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        Modifier.fillMaxWidth().aspectRatio(W / H)
                            .pointerInput(map) {
                                detectTapGestures { o ->
                                    val sx = size.width / W
                                    val sy = size.height / H
                                    val px = o.x / sx
                                    val py = o.y / sy
                                    val hit = map.entries.firstOrNull { (_, polys) -> polys.any { it.contains(px, py) } }?.key
                                    onSelect(if (hit == selected) null else hit)
                                }
                            }
                    ) {
                        Canvas(Modifier.matchParentSize()) {
                            val sx = size.width / W
                            val sy = size.height / H
                            NEUTRAL.forEach { p -> drawPath(p.path(sx, sy, 0f), Ambal.Iron) }
                            map.forEach { (muscle, polys) ->
                                val stat = byMuscle[muscle]
                                polys.forEach { p -> drawMuscle(p.path(sx, sy, 0f), stat, muscle == selected, appear.value) }
                            }
                        }
                    }
                    Text(label, style = MaterialTheme.typography.labelSmall, color = Ambal.Steel)
                }
            }
        }
    }
}

private fun DrawScope.drawMuscle(path: Path, stat: MuscleStat?, selected: Boolean, appear: Float) {
    val status = stat?.status ?: LoadStatus.NONE
    val intensity = ((stat?.intensity ?: 0f).coerceIn(0f, 1f)) * appear
    // база
    drawPath(path, Ambal.Graphite3)
    if (status != LoadStatus.NONE) {
        drawPath(path, Ambal.Bronze.copy(alpha = 0.18f + 0.82f * intensity))
    }
    if (status == LoadStatus.HIGH) {
        // перегруз — кровь на бронзе: красная заливка со штриховкой
        drawPath(path, Ambal.Red)
        clipPath(path) {
            var x = -size.height
            while (x < size.width) {
                drawLine(Ambal.RedDark, Offset(x, size.height), Offset(x + size.height, 0f), 2.dp.toPx())
                x += 7.dp.toPx()
            }
        }
    }
    val outline = when {
        selected -> Ambal.BronzeLight
        status == LoadStatus.LOW || status == LoadStatus.NONE -> Ambal.Steel
        else -> Ambal.Graphite
    }
    drawPath(
        path, outline,
        style = Stroke(
            width = if (selected) 2.dp.toPx() else 1.dp.toPx(),
            pathEffect = if (status == LoadStatus.LOW || status == LoadStatus.NONE)
                PathEffect.dashPathEffect(floatArrayOf(4f, 4f)) else null,
        ),
    )
}

@Composable
fun BodyMapLegend() {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        LegendItem("нет", Ambal.Graphite3, dashed = true)
        LegendItem("мало", Ambal.Bronze.copy(alpha = 0.35f), dashed = true)
        LegendItem("норма", Ambal.Bronze.copy(alpha = 0.9f))
        LegendItem("перегруз", Ambal.Red, hatched = true)
    }
}

@Composable
private fun LegendItem(text: String, color: Color, dashed: Boolean = false, hatched: Boolean = false) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Canvas(Modifier.size(12.dp)) {
            drawRect(color)
            if (hatched) clipRect {
                var x = -size.height
                while (x < size.width) {
                    drawLine(Ambal.RedDark, Offset(x, size.height), Offset(x + size.height, 0f), 1.5.dp.toPx())
                    x += 4.dp.toPx()
                }
            }
            drawRect(
                Ambal.Steel,
                style = Stroke(1.dp.toPx(), pathEffect = if (dashed) PathEffect.dashPathEffect(floatArrayOf(3f, 3f)) else null),
            )
        }
        Text(" " + text.uppercase(), style = MaterialTheme.typography.labelSmall, color = Ambal.Ash)
    }
}

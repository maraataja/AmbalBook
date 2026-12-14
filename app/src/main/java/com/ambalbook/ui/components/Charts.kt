package com.ambalbook.ui.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ambalbook.ui.theme.Ambal
import com.ambalbook.ui.theme.Tektur
import com.ambalbook.util.short
import com.ambalbook.util.toDate
import com.patrykandpatrick.vico.compose.cartesian.CartesianChartHost
import com.patrykandpatrick.vico.compose.cartesian.Zoom
import com.patrykandpatrick.vico.compose.cartesian.rememberVicoScrollState
import com.patrykandpatrick.vico.compose.cartesian.rememberVicoZoomState
import com.patrykandpatrick.vico.compose.cartesian.axis.HorizontalAxis
import com.patrykandpatrick.vico.compose.cartesian.axis.VerticalAxis
import com.patrykandpatrick.vico.compose.cartesian.axis.rememberAxisGuidelineComponent
import com.patrykandpatrick.vico.compose.cartesian.axis.rememberAxisLabelComponent
import com.patrykandpatrick.vico.compose.cartesian.axis.rememberAxisLineComponent
import com.patrykandpatrick.vico.compose.cartesian.data.CartesianChartModelProducer
import com.patrykandpatrick.vico.compose.cartesian.data.CartesianLayerRangeProvider
import com.patrykandpatrick.vico.compose.common.data.ExtraStore
import com.patrykandpatrick.vico.compose.cartesian.data.CartesianValueFormatter
import com.patrykandpatrick.vico.compose.cartesian.data.columnSeries
import com.patrykandpatrick.vico.compose.cartesian.data.lineSeries
import com.patrykandpatrick.vico.compose.cartesian.decoration.HorizontalLine
import com.patrykandpatrick.vico.compose.cartesian.layer.ColumnCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.layer.LineCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.layer.rememberColumnCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.layer.rememberLine
import com.patrykandpatrick.vico.compose.cartesian.layer.rememberLineCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.marker.rememberDefaultCartesianMarker
import com.patrykandpatrick.vico.compose.cartesian.rememberCartesianChart
import com.patrykandpatrick.vico.compose.common.Fill
import com.patrykandpatrick.vico.compose.common.Insets
import com.patrykandpatrick.vico.compose.common.component.rememberLineComponent
import com.patrykandpatrick.vico.compose.common.component.rememberShapeComponent
import com.patrykandpatrick.vico.compose.common.component.rememberTextComponent

private val axisText = TextStyle(fontFamily = Tektur, fontSize = 11.sp, color = Ambal.Ash)

/** Ось Y от нуля и с запасом над линией нормы — чтобы она не вылезала за график. */
private class TargetRange(private val target: Double?) : CartesianLayerRangeProvider {
    override fun getMinY(minY: Double, maxY: Double, extraStore: ExtraStore) = minOf(0.0, minY)
    override fun getMaxY(minY: Double, maxY: Double, extraStore: ExtraStore) =
        maxOf(maxY * 1.05, (target ?: 0.0) * 1.12, 1.0)
}

private val dayFormatter = CartesianValueFormatter { _, value, _ -> value.toLong().toDate().short() }

@Composable
private fun axes(): Triple<VerticalAxis<com.patrykandpatrick.vico.compose.cartesian.axis.Axis.Position.Vertical.Start>, HorizontalAxis<com.patrykandpatrick.vico.compose.cartesian.axis.Axis.Position.Horizontal.Bottom>, Unit> {
    val label = rememberAxisLabelComponent(style = axisText)
    val line = rememberAxisLineComponent(fill = Fill(Ambal.Iron))
    val guide = rememberAxisGuidelineComponent(fill = Fill(Ambal.Graphite4))
    val start = VerticalAxis.rememberStart(line = null, label = label, guideline = guide, tick = null)
    val bottom = HorizontalAxis.rememberBottom(
        line = line, label = label, guideline = null, valueFormatter = dayFormatter,
        itemPlacer = remember { HorizontalAxis.ItemPlacer.aligned(spacing = { 3 }) },
    )
    return Triple(start, bottom, Unit)
}

@Composable
private fun marker() = rememberDefaultCartesianMarker(
    label = rememberTextComponent(
        style = TextStyle(fontFamily = Tektur, fontSize = 13.sp, color = Ambal.Graphite, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold),
        padding = Insets(horizontal = 6.dp, vertical = 3.dp),
        background = rememberShapeComponent(fill = Fill(Ambal.Bronze)),
    ),
    guideline = rememberLineComponent(fill = Fill(Ambal.BronzeDark), thickness = 1.dp),
)

/** Столбцы по дням + линия нормы. */
@Composable
fun DayColumnChart(
    days: List<Long>,
    values: List<Double>,
    target: Double? = null,
    modifier: Modifier = Modifier,
) {
    if (days.isEmpty()) return
    val producer = remember { CartesianChartModelProducer() }
    LaunchedEffect(days, values) {
        producer.runTransaction { columnSeries { series(days, values) } }
    }
    val (start, bottom) = axes()
    val targetLine = target?.let {
        HorizontalLine(
            y = { _ -> it },
            line = rememberLineComponent(fill = Fill(Ambal.Red), thickness = 2.dp),
            labelComponent = rememberTextComponent(style = axisText.copy(color = Ambal.RedLight)),
            label = { _ -> "НОРМА ${it.toInt()}" },
        )
    }
    CartesianChartHost(
        chart = rememberCartesianChart(
            rememberColumnCartesianLayer(
                columnProvider = ColumnCartesianLayer.ColumnProvider.series(
                    rememberLineComponent(fill = Fill(Ambal.Bronze), thickness = if (days.size > 40) 4.dp else 10.dp)
                ),
                rangeProvider = remember(target) { TargetRange(target) },
            ),
            startAxis = start,
            bottomAxis = bottom,
            marker = marker(),
            decorations = listOfNotNull(targetLine),
        ),
        modelProducer = producer,
        scrollState = rememberVicoScrollState(scrollEnabled = false),
        zoomState = rememberVicoZoomState(zoomEnabled = false, initialZoom = remember { Zoom.Content }, minZoom = Zoom.Content),
        modifier = modifier.fillMaxWidth().height(200.dp),
    )
}

/** Сложенные столбцы: калории из белков, жиров и углеводов по дням. */
@Composable
fun MacroStackChart(days: List<Long>, protein: List<Double>, fat: List<Double>, carbs: List<Double>, modifier: Modifier = Modifier) {
    if (days.isEmpty()) return
    val producer = remember { CartesianChartModelProducer() }
    LaunchedEffect(days, protein, fat, carbs) {
        producer.runTransaction {
            columnSeries {
                series(days, protein.map { it * 4 })
                series(days, fat.map { it * 9 })
                series(days, carbs.map { it * 4 })
            }
        }
    }
    val (start, bottom) = axes()
    val w = if (days.size > 40) 4.dp else 10.dp
    CartesianChartHost(
        chart = rememberCartesianChart(
            rememberColumnCartesianLayer(
                columnProvider = ColumnCartesianLayer.ColumnProvider.series(
                    rememberLineComponent(fill = Fill(Ambal.Bronze), thickness = w),
                    rememberLineComponent(fill = Fill(Ambal.Red), thickness = w),
                    rememberLineComponent(fill = Fill(Ambal.Stone), thickness = w),
                ),
                stackKeyProvider = ColumnCartesianLayer.StackKeyProvider.Stacked,
            ),
            startAxis = start,
            bottomAxis = bottom,
            marker = marker(),
        ),
        modelProducer = producer,
        scrollState = rememberVicoScrollState(scrollEnabled = false),
        zoomState = rememberVicoZoomState(zoomEnabled = false, initialZoom = remember { Zoom.Content }, minZoom = Zoom.Content),
        modifier = modifier.fillMaxWidth().height(200.dp),
    )
}

/** Линия прогресса с заливкой. */
@Composable
fun ProgressLineChart(
    days: List<Long>,
    values: List<Double>,
    modifier: Modifier = Modifier,
    target: Double? = null,
) {
    if (days.isEmpty()) return
    val producer = remember { CartesianChartModelProducer() }
    LaunchedEffect(days, values) {
        producer.runTransaction { lineSeries { series(days, values) } }
    }
    val (start, bottom) = axes()
    val targetLine = target?.let {
        HorizontalLine(
            y = { _ -> it },
            line = rememberLineComponent(fill = Fill(Ambal.Red), thickness = 1.5.dp),
        )
    }
    CartesianChartHost(
        chart = rememberCartesianChart(
            rememberLineCartesianLayer(
                lineProvider = LineCartesianLayer.LineProvider.series(
                    LineCartesianLayer.rememberLine(
                        fill = remember { LineCartesianLayer.LineFill.single(Fill(Ambal.Bronze)) },
                        areaFill = remember {
                            LineCartesianLayer.AreaFill.single(
                                Fill(Brush.verticalGradient(listOf(Ambal.Bronze.copy(alpha = 0.4f), Ambal.Bronze.copy(alpha = 0f))))
                            )
                        },
                        pointProvider = LineCartesianLayer.PointProvider.single(
                            LineCartesianLayer.Point(rememberShapeComponent(fill = Fill(Ambal.BronzeLight), shape = androidx.compose.foundation.shape.CircleShape), 7.dp)
                        ),
                    )
                ),
                rangeProvider = remember(target) { TargetRange(target) },
            ),
            startAxis = start,
            bottomAxis = bottom,
            marker = marker(),
            decorations = listOfNotNull(targetLine),
        ),
        modelProducer = producer,
        scrollState = rememberVicoScrollState(scrollEnabled = false),
        zoomState = rememberVicoZoomState(zoomEnabled = false, initialZoom = remember { Zoom.Content }, minZoom = Zoom.Content),
        modifier = modifier.fillMaxWidth().height(200.dp),
    )
}

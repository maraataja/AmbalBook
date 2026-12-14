package com.ambalbook.ui.screens.note

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ambalbook.data.db.FoodEntity
import com.ambalbook.data.db.FoodLogEntity
import com.ambalbook.data.repo.per100
import com.ambalbook.domain.ExerciseMath
import com.ambalbook.domain.model.AiStatus
import com.ambalbook.domain.model.BlockData
import com.ambalbook.domain.model.FoodUnit
import com.ambalbook.ui.components.AmbalTextField
import com.ambalbook.ui.components.Badge
import com.ambalbook.ui.components.CellField
import com.ambalbook.ui.components.ExercisePickerSheet
import com.ambalbook.ui.components.FoodPickerSheet
import com.ambalbook.ui.components.MeasurePickerSheet
import com.ambalbook.ui.components.StatCell
import com.ambalbook.ui.theme.Ambal
import com.ambalbook.ui.theme.NumberStyle
import com.ambalbook.util.fmt
import com.ambalbook.util.roman
import com.ambalbook.util.toDoubleOrNullLenient
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

// ── Общие элементы таблиц ─────────────────────────────────────────────────

@Composable
private fun HeaderRow(content: @Composable RowScope.() -> Unit) {
    Row(
        Modifier.fillMaxWidth().background(Ambal.Graphite).padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}

@Composable
private fun RowScope.H(text: String, width: Dp? = null) {
    Text(
        text.uppercase(), style = MaterialTheme.typography.labelSmall, color = Ambal.Steel,
        modifier = if (width != null) Modifier.width(width) else Modifier.weight(1f),
        textAlign = if (width != null) androidx.compose.ui.text.style.TextAlign.Center else null,
    )
}

@Composable
private fun TableDivider() = Box(Modifier.fillMaxWidth().height(1.dp).background(Ambal.Graphite4))

/** Числовая ячейка с подписью единиц снизу. */
@Composable
private fun NumCell(value: String, unit: String, width: Dp, onChange: (String) -> Unit) {
    var text by remember(value) { mutableStateOf(value) }
    Column(Modifier.width(width), horizontalAlignment = Alignment.CenterHorizontally) {
        CellField(text, { text = it; onChange(it) }, Modifier.fillMaxWidth())
        Text(unit, style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp), color = Ambal.Steel)
    }
}

@Composable
private fun AddRowButton(text: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Default.Add, null, tint = Ambal.Bronze, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(8.dp))
        Text(text.uppercase(), style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
private fun FooterRow(content: @Composable RowScope.() -> Unit) {
    Row(
        Modifier.fillMaxWidth().background(Ambal.Bronze).padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        content = content,
    )
}

@Composable
private fun FooterStat(label: String, value: String) {
    Column {
        Text(label.uppercase(), style = MaterialTheme.typography.labelSmall, color = Ambal.RedDark)
        Text(value, style = NumberStyle.copy(fontSize = 16.sp, color = Ambal.Graphite))
    }
}

@Composable
private fun RemoveIcon(onClick: () -> Unit) {
    Box(Modifier.size(28.dp).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Icon(Icons.Default.Close, "Удалить", tint = Ambal.Steel, modifier = Modifier.size(14.dp))
    }
}

// ── Упражнения ────────────────────────────────────────────────────────────

@Composable
fun ExerciseBlock(blockId: Long, data: BlockData.Exercise, vm: NoteViewModel, openExercise: (Long) -> Unit) {
    val rows by remember(blockId) { vm.exerciseLogs(blockId) }.collectAsStateWithLifecycle(emptyList())
    val all by vm.exerciseList.collectAsStateWithLifecycle()
    val enriching by vm.enriching.collectAsStateWithLifecycle()
    val profile by vm.profile.collectAsStateWithLifecycle()
    var pick by remember { mutableStateOf(false) }
    var title by remember { mutableStateOf(data.title) }
    val cell = 50.dp

    Column {
        CellField(
            title, { title = it; vm.updateBlock(blockId, BlockData.Exercise(it)) },
            Modifier.fillMaxWidth().padding(horizontal = 12.dp), numeric = false, placeholder = "Название тренировки",
            align = androidx.compose.ui.text.style.TextAlign.Start, style = MaterialTheme.typography.titleMedium,
        )
        if (rows.isNotEmpty()) HeaderRow {
            H("№", 26.dp); H("Упражнение"); H("подх", cell); H("повт", cell); H("вес", cell); Spacer(Modifier.width(28.dp))
        }
        rows.forEachIndexed { i, row ->
            val e = row.exercise
            val l = row.log
            val k = e.kind
            Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text((i + 1).toString(), style = MaterialTheme.typography.labelMedium, color = Ambal.Ash, modifier = Modifier.width(26.dp))
                Column(Modifier.weight(1f).clickable { openExercise(e.id) }) {
                    Text(e.name, style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    when {
                        e.id in enriching || e.aiStatus == AiStatus.PENDING -> AiPulse()
                        e.aiStatus == AiStatus.FAILED -> Row(Modifier.clickable { vm.retryAi(e.id) }, verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Refresh, null, tint = Ambal.Steel, modifier = Modifier.size(10.dp))
                            Text(" справка ИИ", style = MaterialTheme.typography.labelSmall, color = Ambal.Steel)
                        }
                        else -> Text(
                            e.muscles.filter { it.load >= 1 }.joinToString { it.muscle.title }.ifBlank { k.title },
                            style = MaterialTheme.typography.labelSmall, color = Ambal.Steel, maxLines = 1,
                        )
                    }
                }
                if (k.usesSets) NumCell(l.sets?.toString() ?: "", "подх", cell) { vm.updateExerciseLog(l.copy(sets = it.toIntOrNull())) }
                else Spacer(Modifier.width(cell))
                when {
                    k.usesReps -> NumCell(l.reps?.toString() ?: "", "повт", cell) { vm.updateExerciseLog(l.copy(reps = it.toIntOrNull())) }
                    k.usesDuration -> NumCell(l.durationMin?.fmt() ?: "", "мин", cell) { vm.updateExerciseLog(l.copy(durationMin = it.toDoubleOrNullLenient())) }
                    else -> Spacer(Modifier.width(cell))
                }
                when {
                    k.usesWeight -> NumCell(l.weightKg?.fmt(2) ?: "", "кг", cell) { vm.updateExerciseLog(l.copy(weightKg = it.toDoubleOrNullLenient())) }
                    k.usesDistance -> NumCell(l.distanceKm?.fmt(2) ?: "", "км", cell) { vm.updateExerciseLog(l.copy(distanceKm = it.toDoubleOrNullLenient())) }
                    else -> Spacer(Modifier.width(cell))
                }
                RemoveIcon { vm.deleteExerciseLog(l.id) }
            }
            TableDivider()
        }
        AddRowButton("Упражнение") { pick = true }
        if (rows.isNotEmpty()) {
            val weight = profile?.weightKg ?: 70.0
            val tonnage = rows.sumOf { (it.log.sets ?: 0) * (it.log.reps ?: 0) * (it.log.weightKg ?: 0.0) }
            val kcal = rows.sumOf { ExerciseMath.kcal(it.exercise.met, weight, it.log.sets, it.log.durationMin) }
            val sets = rows.sumOf { it.log.sets ?: 0 }
            FooterRow {
                FooterStat("подходов", sets.toString())
                FooterStat("тоннаж", "${tonnage.fmt(0)} кг")
                FooterStat("расход", "≈${kcal.fmt(0)} ккал")
            }
        }
    }

    if (pick) ExercisePickerSheet(
        exercises = all,
        onDismiss = { pick = false },
        askValues = false,
        onCreate = { n, k -> vm.createExercise(n, k) },
        onPick = { e, v -> pick = false; vm.addExercise(blockId, e, v) },
    )
}

@Composable
private fun AiPulse() {
    val t = rememberInfiniteTransition(label = "ai")
    val a by t.animateFloat(0.3f, 1f, infiniteRepeatable(tween(700), RepeatMode.Reverse), label = "aiA")
    Text("ИИ изучает упражнение…", style = MaterialTheme.typography.labelSmall, color = Ambal.Stone, modifier = Modifier.graphicsLayer { alpha = a })
}

// ── Еда ───────────────────────────────────────────────────────────────────

@Composable
fun FoodBlock(blockId: Long, data: BlockData.Food, vm: NoteViewModel) {
    val rows by remember(blockId) { vm.foodLogs(blockId) }.collectAsStateWithLifecycle(emptyList())
    val foods by vm.foodList.collectAsStateWithLifecycle()
    var pick by remember { mutableStateOf(false) }
    var edit by remember { mutableStateOf<Pair<FoodEntity, FoodLogEntity>?>(null) }
    var title by remember { mutableStateOf(data.title) }

    Column {
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            CellField(
                title, { title = it; vm.updateBlock(blockId, BlockData.Food(it)) },
                Modifier.weight(1f), numeric = false, placeholder = "Приём пищи",
                align = androidx.compose.ui.text.style.TextAlign.Start, style = MaterialTheme.typography.titleMedium,
            )
        }
        Row(Modifier.padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("Завтрак", "Обед", "Ужин", "Перекус").forEach { m ->
                Text(
                    m.uppercase(), style = MaterialTheme.typography.labelSmall,
                    color = if (title == m) Ambal.BronzeLight else Ambal.Steel,
                    modifier = Modifier.clickable { title = m; vm.updateBlock(blockId, BlockData.Food(m)) }.padding(vertical = 4.dp),
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        if (rows.isNotEmpty()) HeaderRow { H("Блюдо"); H("кол-во", 56.dp); H("ед", 36.dp); H("ккал", 52.dp); Spacer(Modifier.width(28.dp)) }
        rows.forEach { row ->
            val l = row.log
            val f = row.food
            Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f).clickable { edit = f to l }) {
                    Text(f.name, style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(
                        "Б ${l.protein.fmt()} · Ж ${l.fat.fmt()} · У ${l.carbs.fmt()}" + if (f.kcal100 <= 0) " · заполнить!" else "",
                        style = MaterialTheme.typography.labelSmall, color = if (f.kcal100 <= 0) Ambal.Stone else Ambal.Steel,
                    )
                }
                var amount by remember(l.id, l.amount) { mutableStateOf(l.amount.fmt()) }
                Box(Modifier.width(56.dp)) {
                    CellField(amount, {
                        amount = it
                        it.toDoubleOrNullLenient()?.let { a -> vm.updateFoodLog(l, f, a, l.unit) }
                    })
                }
                Box(
                    Modifier.width(36.dp).background(Ambal.Graphite3).clickable {
                        val next = FoodUnit.entries[(l.unit.ordinal + 1) % FoodUnit.entries.size]
                        vm.updateFoodLog(l, f, l.amount, next)
                    }.padding(vertical = 6.dp),
                    contentAlignment = Alignment.Center,
                ) { Text(l.unit.short, style = MaterialTheme.typography.labelMedium) }
                Text(
                    l.kcal.fmt(0), style = NumberStyle.copy(fontSize = 16.sp, color = Ambal.Marble),
                    modifier = Modifier.width(52.dp).clickable { edit = f to l },
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                )
                RemoveIcon { vm.deleteFoodLog(l.id) }
            }
            TableDivider()
        }
        AddRowButton("Еда") { pick = true }
        if (rows.isNotEmpty()) FooterRow {
            FooterStat("ккал", rows.sumOf { it.log.kcal }.fmt(0))
            FooterStat("белки", "${rows.sumOf { it.log.protein }.fmt(0)} г")
            FooterStat("жиры", "${rows.sumOf { it.log.fat }.fmt(0)} г")
            FooterStat("углев", "${rows.sumOf { it.log.carbs }.fmt(0)} г")
        }
    }

    if (pick) FoodPickerSheet(
        foods = foods,
        aiAvailable = vm.foods.aiAvailable,
        onDismiss = { pick = false },
        resolve = { vm.resolveFood(it) },
        onPick = { f, a, u -> pick = false; vm.addFood(blockId, f, a, u) },
        onConfirmDrafts = { pick = false; vm.addDrafts(blockId, it) },
    )
    edit?.let { (f, l) ->
        FoodNutritionDialog(f, onDismiss = { edit = null }) { updated -> edit = null; vm.correctFood(updated, l) }
    }
}

/** Ручная правка КБЖУ продукта: значения нейросети — не догма. */
@Composable
fun FoodNutritionDialog(food: FoodEntity, onDismiss: () -> Unit, onSave: (FoodEntity) -> Unit) {
    var kcal by remember { mutableStateOf(food.kcal100.fmt()) }
    var p by remember { mutableStateOf(food.protein100.fmt()) }
    var f by remember { mutableStateOf(food.fat100.fmt()) }
    var c by remember { mutableStateOf(food.carbs100.fmt()) }
    var piece by remember { mutableStateOf(food.pieceGrams?.fmt() ?: "") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Ambal.Graphite2,
        title = { Text(food.name.uppercase(), style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("КБЖУ НА 100 Г · ИСТОЧНИК: ", style = MaterialTheme.typography.labelSmall, color = Ambal.Ash)
                    Badge(food.source.title)
                }
                food.sugarTsp?.let {
                    Text("С сахаром итого: ${food.per100().kcal.fmt(0)} ккал/100 г", style = MaterialTheme.typography.bodySmall, color = Ambal.Ash)
                }
                AmbalTextField(kcal, { kcal = it }, "Ккал", keyboardType = KeyboardType.Decimal)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AmbalTextField(p, { p = it }, "Б", Modifier.weight(1f), KeyboardType.Decimal)
                    AmbalTextField(f, { f = it }, "Ж", Modifier.weight(1f), KeyboardType.Decimal)
                    AmbalTextField(c, { c = it }, "У", Modifier.weight(1f), KeyboardType.Decimal)
                }
                AmbalTextField(piece, { piece = it }, "Вес 1 шт / порции", keyboardType = KeyboardType.Decimal, suffix = "г")
                Text("Исправленные значения запомнятся для следующих записей.", style = MaterialTheme.typography.bodySmall, color = Ambal.Ash)
            }
        },
        confirmButton = {
            TextButton({
                onSave(
                    food.copy(
                        kcal100 = kcal.toDoubleOrNullLenient() ?: food.kcal100,
                        protein100 = p.toDoubleOrNullLenient() ?: food.protein100,
                        fat100 = f.toDoubleOrNullLenient() ?: food.fat100,
                        carbs100 = c.toDoubleOrNullLenient() ?: food.carbs100,
                        pieceGrams = piece.toDoubleOrNullLenient(),
                    )
                )
            }) { Text("СОХРАНИТЬ", color = Ambal.Marble) }
        },
        dismissButton = { TextButton(onDismiss) { Text("ОТМЕНА", color = Ambal.Ash) } },
    )
}

// ── Замеры ────────────────────────────────────────────────────────────────

@Composable
fun MeasureBlock(blockId: Long, data: BlockData.Measure, vm: NoteViewModel) {
    val rows by remember(blockId) { vm.measureLogsFor(blockId) }.collectAsStateWithLifecycle(emptyList())
    val parts by vm.parts.collectAsStateWithLifecycle()
    val history by vm.measureLogs.collectAsStateWithLifecycle()
    var pick by remember { mutableStateOf(false) }

    Column {
        if (rows.isNotEmpty()) HeaderRow { H("Участок"); H("значение", 72.dp); H("Δ", 64.dp); Spacer(Modifier.width(28.dp)) }
        rows.forEach { row ->
            val l = row.log
            val prev = history.filter { it.log.partId == l.partId && (it.log.epochDay < l.epochDay || (it.log.epochDay == l.epochDay && it.log.id < l.id)) }
                .maxByOrNull { it.log.epochDay * 1_000_000 + it.log.id }?.log?.value
            Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(row.part.name, style = MaterialTheme.typography.bodyMedium)
                    if (row.part.systemKey != null) Text("влияет на нормы", style = MaterialTheme.typography.labelSmall, color = Ambal.Steel)
                }
                NumCell(l.value.fmt(), row.part.unit, 72.dp) { s ->
                    s.toDoubleOrNullLenient()?.let { vm.updateMeasure(l.copy(value = it), row.part) }
                }
                val delta = prev?.let { l.value - it }
                Text(
                    when {
                        delta == null -> "—"
                        delta > 0 -> "▲ ${delta.fmt()}"
                        delta < 0 -> "▼ ${(-delta).fmt()}"
                        else -> "="
                    },
                    style = NumberStyle.copy(fontSize = 14.sp, color = Ambal.Stone),
                    modifier = Modifier.width(64.dp),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                )
                RemoveIcon { vm.deleteMeasure(l.id) }
            }
            TableDivider()
        }
        AddRowButton("Замер") { pick = true }
    }

    if (pick) MeasurePickerSheet(
        parts = parts,
        onDismiss = { pick = false },
        lastValue = { vm.lastMeasure(it) },
        onCreatePart = { n, u -> vm.createPart(n, u) },
        onAdd = { p, v -> pick = false; vm.addMeasure(blockId, p, v) },
    )
}

// ── Прогулка ──────────────────────────────────────────────────────────────

@Composable
fun StepsBlock(blockId: Long, vm: NoteViewModel) {
    val rows by remember(blockId) { vm.stepLogs(blockId) }.collectAsStateWithLifecycle(emptyList())
    val fmt = remember { DateTimeFormatter.ofPattern("HH:mm") }
    Column(Modifier.padding(12.dp)) {
        rows.forEach { s ->
            Text(
                "СТАРТ " + Instant.ofEpochMilli(s.startedAt).atZone(ZoneId.systemDefault()).toLocalTime().format(fmt),
                style = MaterialTheme.typography.labelSmall, color = Ambal.Ash,
            )
            Spacer(Modifier.height(6.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                StatCell("шаги", s.steps.toString(), size = 24.sp)
                StatCell("дистанция", s.distanceKm.fmt(2), "км", size = 24.sp)
                StatCell("время", s.durationMin.fmt(0), "мин", size = 24.sp)
                StatCell("расход", s.kcal.fmt(0), "ккал", size = 24.sp)
            }
            Spacer(Modifier.height(8.dp))
        }
        if (rows.isEmpty()) Text("Запустите прогулку на главном экране — шаги запишутся сюда.", color = Ambal.Ash, style = MaterialTheme.typography.bodySmall)
    }
}

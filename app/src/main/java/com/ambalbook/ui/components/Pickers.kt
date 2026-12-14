package com.ambalbook.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ambalbook.data.db.BodyPartEntity
import com.ambalbook.data.db.ExerciseEntity
import com.ambalbook.data.db.FoodEntity
import com.ambalbook.data.repo.FoodDraft
import com.ambalbook.data.repo.nutrients
import com.ambalbook.data.repo.per100
import com.ambalbook.domain.model.AiStatus
import com.ambalbook.domain.model.ExerciseKind
import com.ambalbook.domain.model.FoodUnit
import com.ambalbook.ui.theme.Ambal
import com.ambalbook.ui.theme.Cut
import com.ambalbook.ui.theme.NumberStyle
import com.ambalbook.util.fmt
import com.ambalbook.util.normalizeKey
import com.ambalbook.util.toDoubleOrNullLenient
import kotlinx.coroutines.launch

// ── Каркас листа ──────────────────────────────────────────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AmbalSheet(
    onDismiss: () -> Unit,
    title: String,
    content: @Composable () -> Unit,
) {
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = state,
        containerColor = Ambal.Graphite2,
        contentColor = Ambal.Marble,
        dragHandle = {
            Box(Modifier.padding(top = 10.dp, bottom = 6.dp).size(width = 44.dp, height = 3.dp).background(Ambal.Bronze))
        },
    ) {
        Column(Modifier.fillMaxWidth().imePadding().navigationBarsPadding().padding(horizontal = 20.dp)) {
            Text(title.uppercase(), style = MaterialTheme.typography.headlineMedium)
            Spacer(Modifier.height(6.dp))
            MeanderDivider()
            Spacer(Modifier.height(14.dp))
            content()
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
fun SearchField(value: String, onValueChange: (String) -> Unit, placeholder: String, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth().background(Ambal.Graphite3, Cut.M).padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Default.Search, null, tint = Ambal.Bronze, modifier = Modifier.size(18.dp))
        CellField(
            value, onValueChange, Modifier.weight(1f), numeric = false, placeholder = placeholder,
            align = androidx.compose.ui.text.style.TextAlign.Start,
        )
        if (value.isNotEmpty()) Icon(
            Icons.Default.Close, null, tint = Ambal.Ash,
            modifier = Modifier.size(18.dp).clickable { onValueChange("") },
        )
    }
}

@Composable
private fun PickRow(
    title: String,
    subtitle: String?,
    trailing: String? = null,
    star: Boolean = false,
    onClick: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (star) {
            Icon(Icons.Default.Star, null, tint = Ambal.Bronze, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(8.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = Ambal.Ash)
        }
        if (trailing != null) Text(trailing, style = NumberStyle.copy(fontSize = 14.sp, color = Ambal.Stone))
    }
    HorizontalDivider(color = Ambal.Graphite4)
}

// ── Упражнения ────────────────────────────────────────────────────────────

data class ExerciseValues(
    val sets: Int?, val reps: Int?, val weightKg: Double?, val durationMin: Double?, val distanceKm: Double?,
)

/**
 * Выбор упражнения из ранее введённых или создание нового.
 * Если [askValues] — второй шаг спрашивает подходы/повторы или время.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ExercisePickerSheet(
    exercises: List<ExerciseEntity>,
    onDismiss: () -> Unit,
    askValues: Boolean,
    lastValues: suspend (ExerciseEntity) -> ExerciseValues? = { null },
    onCreate: suspend (String, ExerciseKind) -> ExerciseEntity,
    onPick: (ExerciseEntity, ExerciseValues?) -> Unit,
) {
    var query by remember { mutableStateOf("") }
    var kind by remember { mutableStateOf<ExerciseKind?>(null) }
    var chosen by remember { mutableStateOf<ExerciseEntity?>(null) }
    val scope = rememberCoroutineScope()

    AmbalSheet(onDismiss, if (chosen == null) "Упражнение" else chosen!!.name) {
        AnimatedContent(
            targetState = chosen,
            transitionSpec = {
                (slideInHorizontally { it / 3 } + fadeIn()) togetherWith (slideOutHorizontally { -it / 3 } + fadeOut())
            },
            label = "exStep",
        ) { ex ->
            if (ex == null) {
                Column {
                    SearchField(query, { query = it }, "Найти или ввести новое")
                    val filtered = remember(query, exercises) {
                        val q = normalizeKey(query)
                        exercises.filter { q.isEmpty() || q in it.nameKey }
                    }
                    val exact = exercises.any { it.nameKey == normalizeKey(query) }
                    if (query.isNotBlank() && !exact) {
                        Spacer(Modifier.height(12.dp))
                        Plate(padding = androidx.compose.foundation.layout.PaddingValues(12.dp), marks = true) {
                            Text("Новое: «${query.trim()}»", style = MaterialTheme.typography.bodyLarge)
                            Spacer(Modifier.height(8.dp))
                            val guessed = kind ?: ExerciseKind.guess(query)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                ExerciseKind.entries.forEach { k ->
                                    SelectTag(k.title, guessed == k, { kind = k })
                                }
                            }
                            Spacer(Modifier.height(10.dp))
                            AmbalButton("Создать", {
                                scope.launch {
                                    val created = onCreate(query, guessed)
                                    if (askValues) chosen = created else onPick(created, null)
                                }
                            }, icon = Icons.Default.Add, compact = true)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "Нейросеть подготовит справку: мышцы, расход калорий, нормы подходов.",
                                style = MaterialTheme.typography.bodySmall, color = Ambal.Ash,
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    LazyColumn(Modifier.heightIn(max = 380.dp)) {
                        items(filtered, key = { it.id }) { e ->
                            PickRow(
                                e.name,
                                buildString {
                                    append(e.kind.title)
                                    if (e.muscles.isNotEmpty()) append(" · " + e.muscles.filter { it.load >= 1 }.joinToString { it.muscle.title })
                                    if (e.aiStatus == AiStatus.PENDING) append(" · ИИ готовит справку…")
                                },
                                star = e.isFavorite,
                            ) { if (askValues) chosen = e else onPick(e, null) }
                        }
                        if (filtered.isEmpty() && query.isBlank()) item {
                            Text(
                                "Пока пусто. Введите название — например, «Жим лёжа» или «Бег».",
                                color = Ambal.Ash, style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(vertical = 16.dp),
                            )
                        }
                    }
                }
            } else {
                ExerciseValuesStep(ex, lastValues, onBack = { chosen = null }) { v -> onPick(ex, v) }
            }
        }
    }
}

@Composable
private fun ExerciseValuesStep(
    ex: ExerciseEntity,
    lastValues: suspend (ExerciseEntity) -> ExerciseValues?,
    onBack: () -> Unit,
    onDone: (ExerciseValues) -> Unit,
) {
    var sets by remember { mutableStateOf("3") }
    var reps by remember { mutableStateOf("") }
    var weight by remember { mutableStateOf("") }
    var duration by remember { mutableStateOf("") }
    var distance by remember { mutableStateOf("") }
    LaunchedEffect(ex.id) {
        lastValues(ex)?.let { v ->
            v.sets?.let { sets = it.toString() }
            v.reps?.let { reps = it.toString() }
            v.weightKg?.let { weight = it.fmt(2) }
            v.durationMin?.let { duration = it.fmt() }
            v.distanceKm?.let { distance = it.fmt(2) }
        }
    }
    val k = ex.kind
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconSquare(Icons.AutoMirrored.Filled.ArrowBack, onBack, size = 32.dp)
            Spacer(Modifier.width(10.dp))
            Text(k.title.uppercase() + " · значения прошлого раза подставлены", style = MaterialTheme.typography.labelSmall, color = Ambal.Ash)
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (k.usesSets) AmbalTextField(sets, { sets = it }, "Подходы", Modifier.weight(1f), KeyboardType.Number)
            if (k.usesReps) AmbalTextField(reps, { reps = it }, "Повторы", Modifier.weight(1f), KeyboardType.Number)
            if (k.usesWeight) AmbalTextField(weight, { weight = it }, "Вес", Modifier.weight(1f), KeyboardType.Decimal, suffix = "кг")
        }
        if (k.usesDuration || k.usesDistance) {
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (k.usesDuration) AmbalTextField(duration, { duration = it }, "Время", Modifier.weight(1f), KeyboardType.Decimal, suffix = "мин")
                if (k.usesDistance) AmbalTextField(distance, { distance = it }, "Дистанция", Modifier.weight(1f), KeyboardType.Decimal, suffix = "км")
            }
        }
        Spacer(Modifier.height(16.dp))
        AmbalButton("Записать в сегодня", {
            onDone(
                ExerciseValues(
                    sets = sets.toIntOrNull().takeIf { k.usesSets },
                    reps = reps.toIntOrNull().takeIf { k.usesReps },
                    weightKg = weight.toDoubleOrNullLenient().takeIf { k.usesWeight },
                    durationMin = duration.toDoubleOrNullLenient().takeIf { k.usesDuration },
                    distanceKm = distance.toDoubleOrNullLenient().takeIf { k.usesDistance },
                )
            )
        }, Modifier.fillMaxWidth())
    }
}

// ── Еда ───────────────────────────────────────────────────────────────────

@Composable
fun UnitToggle(unit: FoodUnit, onChange: (FoodUnit) -> Unit, allowPiece: Boolean = true) {
    // сегментный переключатель: общая дорожка с рамкой, выбранный сегмент — молоко
    Row(
        Modifier.background(Ambal.Graphite3, Cut.S).border(1.dp, Ambal.Graphite4, Cut.S).padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        FoodUnit.entries.filter { allowPiece || it != FoodUnit.PIECE }.forEach { u ->
            val sel = u == unit
            Box(
                Modifier.background(if (sel) Ambal.Marble else Color.Transparent, Cut.XS)
                    .clickable { onChange(u) }
                    .padding(horizontal = 12.dp, vertical = 7.dp),
            ) { Text(u.short.uppercase(), style = MaterialTheme.typography.labelMedium, color = if (sel) Ambal.Graphite else Ambal.Stone) }
        }
    }
}

fun FoodEntity.defaultAmount(): Pair<Double, FoodUnit> = when {
    defaultUnit == FoodUnit.PIECE || (pieceGrams != null && defaultUnit != FoodUnit.GRAM && defaultUnit != FoodUnit.ML) -> 1.0 to FoodUnit.PIECE
    defaultUnit == FoodUnit.ML -> 250.0 to FoodUnit.ML
    else -> 100.0 to FoodUnit.GRAM
}

/**
 * Выбор еды: из «Моего питания» и истории — либо свободный текст, который распознаёт нейросеть
 * («Пюре со сметаной 300 г, 2 сосиски»). Количество пользователь указывает сам, в граммах или штуках.
 */
@Composable
fun FoodPickerSheet(
    foods: List<FoodEntity>,
    aiAvailable: Boolean,
    onDismiss: () -> Unit,
    resolve: suspend (String) -> List<FoodDraft>,
    onPick: (FoodEntity, Double, FoodUnit) -> Unit,
    onConfirmDrafts: (List<FoodDraft>) -> Unit,
) {
    var query by remember { mutableStateOf("") }
    var chosen by remember { mutableStateOf<FoodEntity?>(null) }
    var drafts by remember { mutableStateOf<List<FoodDraft>?>(null) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    val step = when {
        drafts != null -> 2
        chosen != null -> 1
        else -> 0
    }
    AmbalSheet(onDismiss, when (step) { 1 -> chosen!!.name; 2 -> "Распознано"; else -> "Что съели?" }) {
        AnimatedContent(
            targetState = step,
            transitionSpec = {
                (slideInHorizontally { it / 3 } + fadeIn()) togetherWith (slideOutHorizontally { -it / 3 } + fadeOut())
            },
            label = "foodStep",
        ) { s ->
            when (s) {
                0 -> Column {
                    SearchField(query, { query = it; error = null }, "Блюдо или «пюре 300 г, 2 сосиски»")
                    if (query.isNotBlank()) {
                        Spacer(Modifier.height(10.dp))
                        AmbalButton(
                            if (busy) "Нейросеть считает…" else if (aiAvailable) "Распознать КБЖУ через ИИ" else "Добавить как текст",
                            {
                                busy = true; error = null
                                scope.launch {
                                    runCatching { resolve(query) }
                                        .onSuccess { drafts = it }
                                        .onFailure { error = it.message ?: "Ошибка" }
                                    busy = false
                                }
                            },
                            Modifier.fillMaxWidth(), icon = Icons.Default.AutoAwesome, enabled = !busy,
                            kind = ButtonKind.Outline,
                        )
                        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth().height(2.dp), color = Ambal.Bronze, trackColor = Ambal.Graphite4)
                        error?.let { Text(it, color = Ambal.Stone, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 6.dp)) }
                    }
                    Spacer(Modifier.height(8.dp))
                    val filtered = remember(query, foods) {
                        val q = normalizeKey(query)
                        foods.filter { q.isEmpty() || q in it.nameKey }
                    }
                    LazyColumn(Modifier.heightIn(max = 360.dp)) {
                        items(filtered, key = { it.id }) { f ->
                            val p = f.per100()
                            PickRow(
                                f.name,
                                "${f.category.title} · Б ${p.protein.fmt()} Ж ${p.fat.fmt()} У ${p.carbs.fmt()}" +
                                    (f.pieceGrams?.let { " · 1 шт ≈ ${it.fmt()} г" } ?: ""),
                                trailing = "${p.kcal.fmt(0)} ккал",
                                star = f.isFavorite,
                            ) { chosen = f }
                        }
                    }
                }
                1 -> chosen?.let { f -> FoodAmountStep(f, onBack = { chosen = null }) { a, u -> onPick(f, a, u) } }
                else -> DraftsStep(
                    drafts.orEmpty(),
                    onBack = { drafts = null },
                    onChange = { drafts = it },
                    onConfirm = { onConfirmDrafts(drafts.orEmpty()) },
                )
            }
        }
    }
}

@Composable
private fun FoodAmountStep(food: FoodEntity, onBack: () -> Unit, onDone: (Double, FoodUnit) -> Unit) {
    val (a0, u0) = remember(food.id) { food.defaultAmount() }
    var amount by remember { mutableStateOf(a0.fmt()) }
    var unit by remember { mutableStateOf(u0) }
    val n = food.nutrients(amount.toDoubleOrNullLenient() ?: 0.0, unit)
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconSquare(Icons.AutoMirrored.Filled.ArrowBack, onBack, size = 32.dp)
            Spacer(Modifier.width(10.dp))
            Text(
                "НА 100 Г: ${food.per100().kcal.fmt(0)} ККАЛ" + (food.pieceGrams?.let { " · 1 ШТ ≈ ${it.fmt()} Г" } ?: ""),
                style = MaterialTheme.typography.labelSmall, color = Ambal.Ash,
            )
        }
        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            AmbalTextField(amount, { amount = it }, "Количество", Modifier.weight(1f), KeyboardType.Decimal)
            Spacer(Modifier.width(10.dp))
            UnitToggle(unit, { unit = it })
        }
        Spacer(Modifier.height(14.dp))
        MacroLine(n.kcal, n.protein, n.fat, n.carbs)
        if (unit == FoodUnit.PIECE && food.pieceGrams == null) {
            Text("Вес штуки неизвестен — считаем 100 г. Уточните в «Моём питании».", color = Ambal.Ash, style = MaterialTheme.typography.bodySmall)
        }
        Spacer(Modifier.height(16.dp))
        AmbalButton("Записать", { onDone(amount.toDoubleOrNullLenient() ?: a0, unit) }, Modifier.fillMaxWidth())
    }
}

@Composable
fun MacroLine(kcal: Double, p: Double, f: Double, c: Double) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        StatCell("ккал", kcal.fmt(0), size = 22.sp)
        StatCell("белки", p.fmt(), "г", size = 22.sp)
        StatCell("жиры", f.fmt(), "г", size = 22.sp)
        StatCell("углев", c.fmt(), "г", size = 22.sp)
    }
}

@Composable
private fun DraftsStep(
    drafts: List<FoodDraft>,
    onBack: () -> Unit,
    onChange: (List<FoodDraft>) -> Unit,
    onConfirm: () -> Unit,
) {
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconSquare(Icons.AutoMirrored.Filled.ArrowBack, onBack, size = 32.dp)
            Spacer(Modifier.width(10.dp))
            Text("ПРОВЕРЬТЕ КОЛИЧЕСТВО · КБЖУ МОЖНО ПОПРАВИТЬ В ЗАМЕТКЕ", style = MaterialTheme.typography.labelSmall, color = Ambal.Ash)
        }
        Spacer(Modifier.height(10.dp))
        LazyColumn(Modifier.heightIn(max = 380.dp)) {
            items(drafts.size) { i ->
                val d = drafts[i]
                val n = d.food.nutrients(d.amount, d.unit)
                Column(Modifier.padding(vertical = 8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(d.food.name, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                        Badge(if (d.fromCache) "из памяти" else d.food.source.title, inverted = !d.fromCache)
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        var text by remember(d.food.id) { mutableStateOf(d.amount.fmt()) }
                        Box(Modifier.width(80.dp).background(Ambal.Graphite3, Cut.S)) {
                            CellField(text, {
                                text = it
                                it.toDoubleOrNullLenient()?.let { v ->
                                    onChange(drafts.toMutableList().also { l -> l[i] = d.copy(amount = v) })
                                }
                            })
                        }
                        Spacer(Modifier.width(8.dp))
                        UnitToggle(d.unit, { u -> onChange(drafts.toMutableList().also { l -> l[i] = d.copy(unit = u) }) })
                        Spacer(Modifier.weight(1f))
                        Text("${n.kcal.fmt(0)} ккал", style = NumberStyle.copy(fontSize = 16.sp, color = Ambal.Marble))
                    }
                    if (d.food.kcal100 <= 0) Text(
                        "Не нашли данных — заполните КБЖУ в заметке.", color = Ambal.Stone, style = MaterialTheme.typography.bodySmall,
                    )
                }
                HorizontalDivider(color = Ambal.Graphite4)
            }
        }
        Spacer(Modifier.height(12.dp))
        val total = drafts.sumOf { it.food.nutrients(it.amount, it.unit).kcal }
        AmbalButton("Записать всё · ${total.fmt(0)} ккал", onConfirm, Modifier.fillMaxWidth())
    }
}

// ── Замеры ────────────────────────────────────────────────────────────────

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MeasurePickerSheet(
    parts: List<BodyPartEntity>,
    onDismiss: () -> Unit,
    lastValue: suspend (Long) -> Double?,
    onCreatePart: suspend (String, String) -> BodyPartEntity,
    onAdd: (BodyPartEntity, Double) -> Unit,
) {
    var chosen by remember { mutableStateOf<BodyPartEntity?>(null) }
    var value by remember { mutableStateOf("") }
    var last by remember { mutableStateOf<Double?>(null) }
    var newName by remember { mutableStateOf("") }
    var newUnit by remember { mutableStateOf("см") }
    val scope = rememberCoroutineScope()
    LaunchedEffect(chosen) {
        chosen?.let { p -> last = lastValue(p.id); value = last?.fmt() ?: "" }
    }
    AmbalSheet(onDismiss, "Замер") {
        Text("УЧАСТОК ТЕЛА", style = MaterialTheme.typography.labelSmall, color = Ambal.Ash)
        Spacer(Modifier.height(8.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            parts.forEach { p -> SelectTag(p.name, chosen?.id == p.id, { chosen = p }) }
        }
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f).background(Ambal.Graphite3, Cut.S)) {
                CellField(newName, { newName = it }, numeric = false, placeholder = "Новый участок…", align = androidx.compose.ui.text.style.TextAlign.Start, modifier = Modifier.padding(horizontal = 8.dp))
            }
            Spacer(Modifier.width(6.dp))
            listOf("см", "кг", "%").forEach { u ->
                SelectTag(u, newUnit == u, { newUnit = u })
                Spacer(Modifier.width(4.dp))
            }
            IconSquare(Icons.Default.Add, {
                if (newName.isNotBlank()) scope.launch { chosen = onCreatePart(newName, newUnit); newName = "" }
            }, size = 36.dp)
        }
        chosen?.let { p ->
            Spacer(Modifier.height(16.dp))
            AmbalTextField(
                value, { value = it }, p.name, keyboardType = KeyboardType.Decimal, suffix = p.unit,
                supporting = last?.let { "Прошлый замер: ${it.fmt()} ${p.unit}" + if (p.systemKey != null) " · обновит нормы КБЖУ" else "" }
                    ?: if (p.systemKey != null) "Этот замер пересчитает нормы КБЖУ" else null,
            )
            Spacer(Modifier.height(12.dp))
            AmbalButton("Записать", {
                value.toDoubleOrNullLenient()?.let { onAdd(p, it) }
            }, Modifier.fillMaxWidth(), enabled = value.toDoubleOrNullLenient() != null)
        }
    }
}

/** Удобный список для накопления строк в state (используется в диалогах). */
@Composable
fun <T> rememberMutableList(vararg items: T) = remember { mutableStateListOf(*items) }

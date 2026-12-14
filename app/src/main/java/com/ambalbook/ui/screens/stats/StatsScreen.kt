package com.ambalbook.ui.screens.stats

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.ambalbook.data.db.ExerciseEntity
import com.ambalbook.data.db.ExerciseLogEntity
import com.ambalbook.data.db.ProfileEntity
import com.ambalbook.data.db.StepLogEntity
import com.ambalbook.data.db.TargetEntity
import com.ambalbook.data.repo.ExerciseRepository
import com.ambalbook.data.repo.FoodRepository
import com.ambalbook.data.repo.MeasureRepository
import com.ambalbook.data.repo.ProfileRepository
import com.ambalbook.data.repo.StepRepository
import com.ambalbook.domain.Advice
import com.ambalbook.domain.Analytics
import com.ambalbook.domain.ExerciseMath
import com.ambalbook.domain.LoadStatus
import com.ambalbook.domain.NutritionSummary
import com.ambalbook.domain.PartTrend
import com.ambalbook.domain.Severity
import com.ambalbook.domain.TrainingSummary
import com.ambalbook.domain.model.ExerciseKind
import com.ambalbook.domain.model.Goal
import com.ambalbook.domain.model.Muscle
import com.ambalbook.ui.components.BodyMap
import com.ambalbook.ui.components.BodyMapLegend
import com.ambalbook.ui.components.DayColumnChart
import com.ambalbook.ui.components.EmptyState
import com.ambalbook.ui.components.MacroStackChart
import com.ambalbook.ui.components.NormBar
import com.ambalbook.ui.components.Plate
import com.ambalbook.ui.components.ProgressLineChart
import com.ambalbook.ui.components.ScreenTop
import com.ambalbook.ui.components.SectionHeader
import com.ambalbook.ui.components.SelectTag
import com.ambalbook.ui.components.StatCell
import com.ambalbook.ui.components.StickyEdge
import com.ambalbook.ui.components.pressable
import com.ambalbook.ui.components.staggeredEnter
import com.ambalbook.ui.theme.Ambal
import com.ambalbook.ui.theme.NumberStyle
import com.ambalbook.ui.theme.SectionStyle
import com.ambalbook.util.fmt
import com.ambalbook.util.today
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

data class StatsUi(
    val period: Int = 30,
    val days: List<Long> = emptyList(),
    val goal: Goal = Goal.MAINTAIN,
    val profile: ProfileEntity? = null,
    val latestTarget: TargetEntity? = null,
    val nutrition: NutritionSummary? = null,
    val training: TrainingSummary? = null,
    val tonnage: List<Double> = emptyList(),
    val steps: List<Double> = emptyList(),
    val stepsTotal: Int = 0,
    val usedExercises: List<ExerciseEntity> = emptyList(),
    val trends: List<PartTrend> = emptyList(),
    val targets: List<TargetEntity> = emptyList(),
    val weightAdvice: Advice? = null,
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class StatsViewModel @Inject constructor(
    profile: ProfileRepository,
    foods: FoodRepository,
    exercises: ExerciseRepository,
    steps: StepRepository,
    measures: MeasureRepository,
) : ViewModel() {
    val period = MutableStateFlow(30)
    val selectedExercise = MutableStateFlow<Long?>(null)

    private data class Raw(
        val p: Int, val food: List<com.ambalbook.data.db.FoodLogRow>,
        val ex: List<com.ambalbook.data.db.ExerciseLogRow>, val steps: List<StepLogEntity>,
    )

    private val raw: Flow<Raw> = period.flatMapLatest { p ->
        val to = today()
        val from = to - p + 1
        combine(foods.logsBetween(from, to), exercises.logsBetween(from, to), steps.logsBetween(from, to)) { f, e, s -> Raw(p, f, e, s) }
    }

    val ui = combine(raw, profile.profile, profile.targets, measures.allLogs) { r, prof, targets, measureLogs ->
        val to = today()
        val from = to - r.p + 1
        val goal = prof?.goal ?: Goal.MAINTAIN
        val days = (from..to).toList()
        val trends = Analytics.measureTrends(measureLogs)
        StatsUi(
            period = r.p,
            days = days,
            goal = goal,
            profile = prof,
            latestTarget = targets.lastOrNull(),
            nutrition = Analytics.nutrition(r.food, targets, from, to, goal),
            training = Analytics.training(r.ex, from, to, goal),
            tonnage = days.map { d -> r.ex.filter { it.log.epochDay == d }.sumOf { (it.log.sets ?: 0) * (it.log.reps ?: 0) * (it.log.weightKg ?: 0.0) } },
            steps = days.map { d -> r.steps.filter { it.epochDay == d }.sumOf { it.steps }.toDouble() },
            stepsTotal = r.steps.sumOf { it.steps },
            usedExercises = r.ex.groupBy { it.exercise.id }.values.sortedByDescending { it.size }.map { it.first().exercise },
            trends = trends,
            targets = targets,
            weightAdvice = Analytics.weightAdvice(trends.firstOrNull { it.name == "Вес" }, goal),
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), StatsUi())

    val exerciseLogs: Flow<List<ExerciseLogEntity>> = selectedExercise.flatMapLatest { id ->
        if (id == null) flowOf(emptyList()) else exercises.logsFor(id)
    }
}

private val tabs = listOf("Питание", "Тренировки", "Тело")

@Composable
fun StatsScreen(openExercise: (Long) -> Unit, vm: StatsViewModel = hiltViewModel()) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableStateOf(0) }

    Column(Modifier.fillMaxSize()) {
        ScreenTop("Статистика")
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp)) {
            tabs.forEachIndexed { i, t ->
                val sel = i == tab
                Column(Modifier.weight(1f).padding(end = 4.dp).pressable({ tab = i })) {
                    Text(t.uppercase(), style = SectionStyle, color = if (sel) Ambal.Marble else Ambal.Steel)
                    Spacer(Modifier.height(6.dp))
                    Box(Modifier.fillMaxWidth().height(3.dp).background(if (sel) Ambal.Bronze else Ambal.Graphite4))
                }
            }
        }
        Row(Modifier.padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(7, 30, 90).forEach { p -> SelectTag("$p дн", ui.period == p, { vm.period.value = p }) }
        }
        StickyEdge()
        AnimatedContent(
            targetState = tab,
            transitionSpec = {
                val d = if (targetState > initialState) 1 else -1
                (slideInHorizontally { d * it / 4 } + fadeIn()) togetherWith (slideOutHorizontally { -d * it / 4 } + fadeOut())
            },
            label = "statsTab",
        ) { t ->
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(top = 4.dp, bottom = 24.dp)) {
                when (t) {
                    0 -> NutritionTab(ui)
                    1 -> TrainingTab(ui, vm, openExercise)
                    else -> BodyTab(ui)
                }
            }
        }
    }
}

// ── Вердикты ──────────────────────────────────────────────────────────────

@Composable
fun AdviceCard(a: Advice, index: Int = 0) {
    val bad = a.severity == Severity.BAD
    // цветная полоса слева: бронза — хорошо, красный — проблема, серый — нейтрально
    val accent = when (a.severity) {
        Severity.GOOD -> Ambal.Bronze
        Severity.BAD -> Ambal.Red
        Severity.WARN -> Ambal.BronzeDark
        Severity.INFO -> Ambal.Iron
    }
    Row(
        Modifier.fillMaxWidth().padding(vertical = 4.dp).staggeredEnter(index, 40)
            .background(if (bad) Ambal.Red.copy(alpha = 0.16f) else Ambal.Graphite2)
            .height(androidx.compose.foundation.layout.IntrinsicSize.Min),
    ) {
        Box(Modifier.width(3.dp).fillMaxHeight().background(accent))
        Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp).weight(1f)) {
            Text(a.title, style = MaterialTheme.typography.titleSmall, color = if (bad) Ambal.RedLight else Ambal.Marble)
            Spacer(Modifier.height(4.dp))
            Text(a.text, style = MaterialTheme.typography.bodyMedium, color = Ambal.Stone)
        }
        // лавровая веточка — отметка выполненной цели
        if (a.severity == Severity.GOOD) {
            com.ambalbook.ui.components.Laurel(Modifier.padding(end = 12.dp).size(28.dp).align(Alignment.CenterVertically), leavesPerSide = 4)
        }
    }
}

// ── Питание ───────────────────────────────────────────────────────────────

@Composable
private fun NutritionTab(ui: StatsUi) {
    val n = ui.nutrition ?: return
    SectionHeader("Итоги", numeral = 1)
    n.advice.forEachIndexed { i, a -> AdviceCard(a, i) }

    SectionHeader("Средние за день", numeral = 2, modifier = Modifier.padding(top = 12.dp))
    Plate {
        Text("ЗАПИСАНО ДНЕЙ: ${n.loggedDays} ИЗ ${ui.period}", style = MaterialTheme.typography.labelSmall, color = Ambal.Ash)
        Spacer(Modifier.height(12.dp))
        MacroCompare("Калории", n.avgKcal, n.avgTargetKcal, "ккал")
        MacroCompare("Белки", n.avgProtein, n.avgTargetProtein, "г")
        MacroCompare("Жиры", n.avgFat, n.avgTargetFat, "г")
        MacroCompare("Углеводы", n.avgCarbs, n.avgTargetCarbs, "г")
        val totalKcal = n.avgProtein * 4 + n.avgFat * 9 + n.avgCarbs * 4
        if (totalKcal > 0) {
            Spacer(Modifier.height(6.dp))
            Text("РАСПРЕДЕЛЕНИЕ КАЛОРИЙ", style = MaterialTheme.typography.labelSmall, color = Ambal.Ash)
            Spacer(Modifier.height(6.dp))
            Row(Modifier.fillMaxWidth().height(22.dp)) {
                listOf(n.avgProtein * 4 to Ambal.Bronze, n.avgFat * 9 to Ambal.Red, n.avgCarbs * 4 to Ambal.Stone).forEach { (v, c) ->
                    if (v > 0) Box(Modifier.weight(v.toFloat()).height(22.dp).background(c))
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Б ${(n.avgProtein * 4 / totalKcal * 100).fmt(0)}%", style = MaterialTheme.typography.labelSmall)
                Text("Ж ${(n.avgFat * 9 / totalKcal * 100).fmt(0)}%", style = MaterialTheme.typography.labelSmall, color = Ambal.Stone)
                Text("У ${(n.avgCarbs * 4 / totalKcal * 100).fmt(0)}%", style = MaterialTheme.typography.labelSmall, color = Ambal.Ash)
            }
        }
    }

    SectionHeader("Калории по дням", numeral = 3, modifier = Modifier.padding(top = 12.dp))
    if (n.loggedDays == 0) EmptyState("Нет записей", "Добавьте еду в заметку дня.")
    else Plate {
        DayColumnChart(ui.days, n.days.map { it.kcal }, ui.latestTarget?.kcal?.toDouble())
    }

    SectionHeader("Состав по дням", numeral = 4, modifier = Modifier.padding(top = 12.dp))
    if (n.loggedDays > 0) Plate {
        MacroStackChart(ui.days, n.days.map { it.protein }, n.days.map { it.fat }, n.days.map { it.carbs })
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            LegendDot("белки", Ambal.Bronze); LegendDot("жиры", Ambal.Red); LegendDot("углеводы", Ambal.Stone)
        }
    }
}

@Composable
private fun LegendDot(text: String, color: androidx.compose.ui.graphics.Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(10.dp).background(color))
        Text(" ${text.uppercase()}", style = MaterialTheme.typography.labelSmall, color = Ambal.Ash)
    }
}

@Composable
private fun MacroCompare(label: String, value: Double, target: Double?, unit: String) {
    Column(Modifier.padding(bottom = 12.dp)) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(label.uppercase(), style = SectionStyle, modifier = Modifier.weight(1f))
            Text(value.fmt(0), style = NumberStyle.copy(fontSize = 20.sp, color = Ambal.Marble))
            Text(" / ${target?.fmt(0) ?: "—"} $unit", style = NumberStyle.copy(fontSize = 13.sp, color = Ambal.Ash))
        }
        Spacer(Modifier.height(6.dp))
        NormBar(if (target != null && target > 0) (value / target).toFloat() else 0f)
    }
}

// ── Тренировки ────────────────────────────────────────────────────────────

@Composable
private fun TrainingTab(ui: StatsUi, vm: StatsViewModel, openExercise: (Long) -> Unit) {
    val t = ui.training ?: return
    var selected by remember { mutableStateOf<Muscle?>(null) }

    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        StatCell("тренировок", t.trainingDays.toString())
        StatCell("подходов", t.totalSets.toString())
        StatCell("тоннаж", (t.tonnage / 1000).fmt(1), "т")
        StatCell("шагов", (ui.stepsTotal / 1000.0).fmt(1), "тыс")
    }

    SectionHeader("Карта нагрузки", numeral = 1, modifier = Modifier.padding(top = 16.dp))
    Plate(marks = true) {
        Text("ПОДХОДОВ В НЕДЕЛЮ НА МЫШЦУ · НОРМА ДЛЯ ЦЕЛИ «${ui.goal.title.uppercase()}»", style = MaterialTheme.typography.labelSmall, color = Ambal.Ash)
        Spacer(Modifier.height(8.dp))
        BodyMap(t.muscles, selected, { selected = it }, Modifier.fillMaxWidth())
        Spacer(Modifier.height(10.dp))
        BodyMapLegend()
        AnimatedVisibility(selected != null) {
            val s = t.muscles.firstOrNull { it.muscle == selected }
            if (s != null) Column(Modifier.padding(top = 12.dp)) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(s.muscle.title.uppercase(), style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f))
                    Text("${s.weeklySets.fmt()} / ${s.low}–${s.high}", style = NumberStyle.copy(fontSize = 18.sp, color = Ambal.Marble))
                }
                Spacer(Modifier.height(6.dp))
                NormBar(s.weeklySets.toFloat() / s.high)
                Text(s.status.title.uppercase(), style = MaterialTheme.typography.labelSmall, color = Ambal.Ash, modifier = Modifier.padding(top = 4.dp))
            }
        }
    }

    SectionHeader("Распределение", numeral = 2, modifier = Modifier.padding(top = 12.dp))
    Plate {
        t.muscles.sortedByDescending { it.weeklySets }.forEach { s ->
            Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(s.muscle.title, style = MaterialTheme.typography.bodySmall, modifier = Modifier.width(100.dp))
                Box(Modifier.weight(1f)) { NormBar(s.weeklySets.toFloat() / s.high, height = 6.dp) }
                Text(
                    s.weeklySets.fmt(), style = NumberStyle.copy(fontSize = 13.sp, color = if (s.status == LoadStatus.OPTIMAL) Ambal.Marble else Ambal.Stone),
                    modifier = Modifier.width(40.dp), textAlign = TextAlign.End,
                )
            }
        }
    }

    SectionHeader("Рекомендации", numeral = 3, modifier = Modifier.padding(top = 12.dp))
    t.advice.forEachIndexed { i, a -> AdviceCard(a, i) }

    SectionHeader("Прогресс в упражнении", numeral = 4, modifier = Modifier.padding(top = 12.dp))
    if (ui.usedExercises.isEmpty()) {
        Text("Нет упражнений за период.", color = Ambal.Ash, style = MaterialTheme.typography.bodyMedium)
    } else {
        val sel by vm.selectedExercise.collectAsStateWithLifecycle()
        val current = ui.usedExercises.firstOrNull { it.id == sel } ?: ui.usedExercises.first()
        androidx.compose.runtime.LaunchedEffect(current.id) { if (sel != current.id) vm.selectedExercise.value = current.id }
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            ui.usedExercises.forEach { e -> SelectTag(e.name, e.id == current.id, { vm.selectedExercise.value = e.id }) }
        }
        Spacer(Modifier.height(10.dp))
        val logs by vm.exerciseLogs.collectAsStateWithLifecycle(emptyList())
        ExerciseProgress(current, logs, onOpen = { openExercise(current.id) })
    }

    SectionHeader("Тоннаж по дням", numeral = 5, modifier = Modifier.padding(top = 12.dp))
    Plate { DayColumnChart(ui.days, ui.tonnage) }

    SectionHeader("Шаги", numeral = 6, modifier = Modifier.padding(top = 12.dp))
    Plate { DayColumnChart(ui.days, ui.steps, 8000.0) }
}

/** Метрика прогресса зависит от типа: силовые — расчётный 1ПМ, кардио — время, свой вес — повторы. */
fun progressSeries(e: ExerciseEntity, logs: List<ExerciseLogEntity>): Triple<String, List<Long>, List<Double>> {
    val byDay = logs.groupBy { it.epochDay }.toSortedMap()
    val (label, values) = when (e.kind) {
        ExerciseKind.STRENGTH -> "Расчётный 1ПМ, кг" to byDay.mapValues { (_, l) -> l.mapNotNull { ExerciseMath.oneRepMax(it.weightKg, it.reps) }.maxOrNull() ?: 0.0 }
        ExerciseKind.BODYWEIGHT -> "Повторы за тренировку" to byDay.mapValues { (_, l) -> l.sumOf { (it.sets ?: 1) * (it.reps ?: 0) }.toDouble() }
        ExerciseKind.CARDIO -> "Время, мин" to byDay.mapValues { (_, l) -> l.sumOf { it.durationMin ?: 0.0 } }
        ExerciseKind.TIMED -> "Время, мин" to byDay.mapValues { (_, l) -> l.sumOf { (it.sets ?: 1) * (it.durationMin ?: 0.0) } }
    }
    return Triple(label, values.keys.toList(), values.values.toList())
}

@Composable
fun ExerciseProgress(e: ExerciseEntity, logs: List<ExerciseLogEntity>, onOpen: (() -> Unit)? = null) {
    val (label, days, values) = remember(e, logs) { progressSeries(e, logs) }
    Plate(onClick = onOpen) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(label.uppercase(), style = MaterialTheme.typography.labelSmall, color = Ambal.Ash, modifier = Modifier.weight(1f))
            if (values.size >= 2) {
                val d = values.last() - values.first()
                Text(
                    (if (d >= 0) "▲ +" else "▼ ") + d.fmt(),
                    style = NumberStyle.copy(fontSize = 16.sp, color = Ambal.Marble),
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        if (days.size < 2) Text("Нужно хотя бы две тренировки с этим упражнением.", color = Ambal.Ash, style = MaterialTheme.typography.bodySmall)
        else ProgressLineChart(days, values)
    }
}

// ── Тело ──────────────────────────────────────────────────────────────────

@Composable
private fun BodyTab(ui: StatsUi) {
    val t = ui.latestTarget
    if (t != null) {
        Plate(marks = true) {
            Text("ТЕКУЩАЯ ФОРМА", style = MaterialTheme.typography.labelSmall, color = Ambal.Ash)
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                StatCell("вес", t.weightKg.fmt(), "кг")
                StatCell("жир", t.bodyFatPct.fmt(), "%")
                StatCell("мышцы", t.musclePct.fmt(), "%")
                StatCell("норма", t.kcal.toString(), "ккал", size = 20.sp)
            }
        }
    }
    ui.weightAdvice?.let { Spacer(Modifier.height(8.dp)); AdviceCard(it) }

    if (ui.targets.size >= 2) {
        SectionHeader("Процент жира", numeral = 1, modifier = Modifier.padding(top = 12.dp))
        Plate {
            val byDay = ui.targets.groupBy { it.epochDay }.mapValues { it.value.last() }.toSortedMap()
            ProgressLineChart(byDay.keys.toList(), byDay.values.map { it.bodyFatPct })
        }
    }

    SectionHeader("Замеры", numeral = 2, modifier = Modifier.padding(top = 12.dp))
    if (ui.trends.isEmpty()) {
        EmptyState("Нет замеров", "Добавьте блок «Замеры» в заметку или сделайте замер с главного экрана.")
        return
    }
    var sel by remember { mutableStateOf(ui.trends.first().partId) }
    val current = ui.trends.firstOrNull { it.partId == sel } ?: ui.trends.first()
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        ui.trends.forEach { tr -> SelectTag(tr.name, tr.partId == current.partId, { sel = tr.partId }) }
    }
    Spacer(Modifier.height(10.dp))
    Plate {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            StatCell("первый", current.first.fmt(), current.unit, size = 22.sp)
            StatCell("последний", current.last.fmt(), current.unit, size = 22.sp)
            StatCell("изменение", (if (current.delta > 0) "+" else "") + current.delta.fmt(), current.unit, size = 22.sp)
        }
        Spacer(Modifier.height(10.dp))
        if (current.points.size >= 2) ProgressLineChart(current.points.map { it.first }, current.points.map { it.second })
    }
    SectionHeader("Динамика по всем замерам", numeral = 3, modifier = Modifier.padding(top = 12.dp))
    ui.trends.forEachIndexed { i, tr -> AdviceCard(Analytics.trendVerdict(tr, ui.goal), i) }
}

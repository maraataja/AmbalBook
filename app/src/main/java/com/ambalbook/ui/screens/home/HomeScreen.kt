package com.ambalbook.ui.screens.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.ambalbook.data.db.BodyPartEntity
import com.ambalbook.data.db.ExerciseEntity
import com.ambalbook.data.db.FoodEntity
import com.ambalbook.data.repo.ExerciseRepository
import com.ambalbook.data.repo.FoodDraft
import com.ambalbook.data.repo.FoodRepository
import com.ambalbook.data.repo.JournalRepository
import com.ambalbook.data.repo.MeasureRepository
import com.ambalbook.data.repo.ProfileRepository
import com.ambalbook.data.repo.ProgramRepository
import com.ambalbook.data.repo.StepRepository
import com.ambalbook.domain.ExerciseMath
import com.ambalbook.domain.model.BlockData
import com.ambalbook.domain.model.BlockType
import com.ambalbook.domain.model.ExerciseKind
import com.ambalbook.domain.model.FoodUnit
import com.ambalbook.service.steps.WalkTracker
import com.ambalbook.ui.components.AmbalButton
import com.ambalbook.ui.components.AspisGauge
import com.ambalbook.ui.components.ButtonKind
import com.ambalbook.ui.components.Chevron
import com.ambalbook.ui.components.EmptyState
import com.ambalbook.ui.components.ExerciseValues
import com.ambalbook.ui.components.IconSquare
import com.ambalbook.ui.components.MeanderDivider
import com.ambalbook.ui.components.NormBar
import com.ambalbook.ui.components.Plate
import com.ambalbook.ui.components.SectionHeader
import com.ambalbook.ui.components.StatCell
import com.ambalbook.ui.components.pressable
import com.ambalbook.ui.components.staggeredEnter
import com.ambalbook.ui.theme.Ambal
import com.ambalbook.ui.theme.Cut
import com.ambalbook.ui.theme.NumberStyle
import com.ambalbook.util.RU
import com.ambalbook.util.fmt
import com.ambalbook.util.toDate
import com.ambalbook.util.today
import com.ambalbook.util.weekday
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.format.DateTimeFormatter
import javax.inject.Inject

@HiltViewModel
class HomeViewModel @Inject constructor(
    profileRepo: ProfileRepository,
    private val journal: JournalRepository,
    private val exercises: ExerciseRepository,
    private val foods: FoodRepository,
    private val measures: MeasureRepository,
    private val programs: ProgramRepository,
    steps: StepRepository,
    tracker: WalkTracker,
) : ViewModel() {
    private val day = today()
    private fun <T> Flow<T>.state(i: T) = stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), i)

    val profile = profileRepo.profile.state(null)
    val target = profileRepo.latestTarget.state(null)
    val food = foods.logsBetween(day, day).state(emptyList())
    val exerciseLogs = exercises.logsBetween(day, day).state(emptyList())
    val stepLogs = steps.logsBetween(day, day).state(emptyList())
    val walk = tracker.state
    val foodList = foods.all.state(emptyList())
    val exerciseList = exercises.all.state(emptyList())
    val parts = measures.parts.state(emptyList())
    val programList = programs.programs.state(emptyList())
    val aiAvailable get() = foods.aiAvailable

    /** «Фаланга» — сколько дней подряд (по сегодня или вчера) в дневнике есть записи. */
    val streak = journal.summaries.map { list ->
        val days = list.filter { it.blocks > 0 }.map { it.epochDay }.toSet()
        var d = today()
        if (d !in days) d -= 1
        var n = 0
        while (d in days) { n++; d-- }
        n
    }.state(0)

    // Запись всегда идёт в «сегодня» на момент действия — ViewModel может пережить полночь.
    suspend fun resolve(text: String) = foods.resolve(text)
    fun addFood(f: FoodEntity, a: Double, u: FoodUnit) = viewModelScope.launch { foods.addToDay(today(), f, a, u) }
    fun addDrafts(d: List<FoodDraft>) = viewModelScope.launch { d.forEach { foods.addToDay(today(), it.food, it.amount, it.unit) } }

    suspend fun createExercise(name: String, kind: ExerciseKind) = exercises.getOrCreate(name, kind)
    suspend fun lastValues(e: ExerciseEntity) = exercises.lastLogFor(e.id)?.let {
        ExerciseValues(it.sets, it.reps, it.weightKg, it.durationMin, it.distanceKm)
    }
    fun addExercise(e: ExerciseEntity, v: ExerciseValues?) = viewModelScope.launch {
        exercises.addToDay(today(), e, v?.sets, v?.reps, v?.weightKg, v?.durationMin, v?.distanceKm)
    }

    suspend fun lastMeasure(id: Long) = measures.lastValue(id)
    suspend fun createPart(n: String, u: String) = measures.getOrCreatePart(n, u)
    fun addMeasure(p: BodyPartEntity, v: Double) = viewModelScope.launch { measures.addToDay(today(), p, v) }

    fun addText(text: String) = viewModelScope.launch {
        val html = text.trim().split("\n").joinToString("") { "<p>${android.text.TextUtils.htmlEncode(it)}</p>" }
        journal.addBlockToDay(today(), BlockType.TEXT, BlockData.Text(html))
    }

    fun applyProgram(id: Long) = viewModelScope.launch { programs.applyToDay(id, today()) }
}

private fun greeting(): String = when (java.time.LocalTime.now().hour) {
    in 5..11 -> "Доброе утро"
    in 12..17 -> "Добрый день"
    in 18..22 -> "Добрый вечер"
    else -> "Доброй ночи"
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeScreen(
    openNote: (Long) -> Unit,
    openSettings: () -> Unit,
    openStats: () -> Unit,
    vm: HomeViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    val profile by vm.profile.collectAsStateWithLifecycle()
    val target by vm.target.collectAsStateWithLifecycle()
    val food by vm.food.collectAsStateWithLifecycle()
    val ex by vm.exerciseLogs.collectAsStateWithLifecycle()
    val steps by vm.stepLogs.collectAsStateWithLifecycle()
    val walk by vm.walk.collectAsStateWithLifecycle()
    val streak by vm.streak.collectAsStateWithLifecycle()
    var sheet by remember { mutableStateOf<Quick?>(null) }
    val startWalk = rememberWalkStarter()

    val date = today().toDate()
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        // ── Шапка: дата и приветствие ──
        Column(Modifier.statusBarsPadding().padding(horizontal = 20.dp).padding(top = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        "${date.weekday()}, ${date.dayOfMonth} ${date.format(DateTimeFormatter.ofPattern("MMMM", RU))}".uppercase(RU),
                        style = MaterialTheme.typography.labelMedium, color = Ambal.Bronze,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        (greeting() + (profile?.name?.takeIf { it.isNotBlank() }?.let { ", $it" } ?: "")).uppercase(RU),
                        style = MaterialTheme.typography.headlineLarge, maxLines = 2,
                    )
                }
                IconSquare(Icons.Default.Settings, openSettings)
            }
            Spacer(Modifier.height(14.dp))
            MeanderDivider()
        }

        // ── Итоги дня ──
        val kcal = food.sumOf { it.log.kcal }
        val p = food.sumOf { it.log.protein }
        val f = food.sumOf { it.log.fat }
        val c = food.sumOf { it.log.carbs }
        val weight = profile?.weightKg ?: 70.0
        val burned = ex.sumOf { ExerciseMath.kcal(it.exercise.met, weight, it.log.sets, it.log.durationMin) } + steps.sumOf { it.kcal }
        Plate(Modifier.padding(horizontal = 20.dp, vertical = 16.dp).staggeredEnter(1), marks = true, onClick = openStats) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AspisGauge(
                    progress = target?.let { (kcal / it.kcal).toFloat() } ?: 0f,
                    modifier = Modifier.size(150.dp),
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(kcal.fmt(0), style = NumberStyle.copy(fontSize = 40.sp, color = Ambal.Marble, lineHeight = 40.sp))
                        Text("из ${target?.kcal ?: "—"}", style = MaterialTheme.typography.labelSmall, color = Ambal.Bronze)
                        Text("ккал", style = MaterialTheme.typography.labelSmall, color = Ambal.Steel)
                    }
                }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    MacroRow("Белки", p, target?.protein)
                    MacroRow("Жиры", f, target?.fat)
                    MacroRow("Углеводы", c, target?.carbs)
                }
            }
            Spacer(Modifier.height(14.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                StatCell("осталось", target?.let { (it.kcal - kcal).fmt(0) } ?: "—", "ккал", size = 20.sp)
                StatCell("сожжено", burned.fmt(0), "ккал", size = 20.sp)
                StatCell("шаги", steps.sumOf { it.steps }.toString(), size = 20.sp)
                StatCell("подходы", ex.sumOf { it.log.sets ?: 0 }.toString(), size = 20.sp)
            }
        }

        // ── Серия дней с записями ──
        StreakBar(streak, Modifier.padding(horizontal = 20.dp).staggeredEnter(2))

        // ── Прогулка ──
        AnimatedVisibility(walk.running, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
            WalkCard(walk.steps, walk.startedAt, walk.sensorAvailable, profile?.heightCm ?: 175.0) {
                WalkTracker.finish(context)
            }
        }

        // ── Конструктор ──
        Column(Modifier.padding(horizontal = 20.dp)) {
            SectionHeader("Быстрая запись")
            FlowRow(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                maxItemsInEachRow = 3,
            ) {
                QuickAction.entries.forEachIndexed { i, a ->
                    val label = if (a == QuickAction.WALK && walk.running) "Идёт прогулка" else a.title
                    Tile(label, a.icon, i, Modifier.weight(1f)) {
                        when (val q = a.quick) {
                            null -> if (!walk.running) startWalk()
                            else -> sheet = q
                        }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            AmbalButton("Открыть заметку дня", { openNote(today()) }, Modifier.fillMaxWidth(), icon = Icons.AutoMirrored.Filled.ArrowForward, kind = ButtonKind.Outline)

            SectionHeader("Сегодня", modifier = Modifier.padding(top = 12.dp))
            if (food.isEmpty() && ex.isEmpty() && steps.isEmpty()) {
                EmptyState("Пока нет записей", "Добавьте приём пищи или тренировку.")
            } else {
                ex.groupBy { it.exercise.id }.values.forEach { group ->
                    val e = group.first().exercise
                    FeedRow(e.name, group.joinToString(" · ") { r ->
                        val l = r.log
                        when {
                            l.durationMin != null -> "${l.durationMin.fmt()} мин" + (l.distanceKm?.let { " / ${it.fmt(2)} км" } ?: "")
                            else -> "${l.sets ?: "?"}×${l.reps ?: "?"}" + (l.weightKg?.let { " · ${it.fmt()} кг" } ?: "")
                        }
                    })
                }
                food.forEach { r -> FeedRow(r.food.name, "${r.log.amount.fmt()} ${r.log.unit.short} · ${r.log.kcal.fmt(0)} ккал") }
                steps.forEach { s -> FeedRow("Прогулка", "${s.steps} шагов · ${s.distanceKm.fmt(2)} км") }
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    QuickAddHost(vm, sheet) { sheet = null }
}

@Composable
private fun StreakBar(streak: Int, modifier: Modifier) {
    Row(
        modifier.fillMaxWidth().background(Ambal.Graphite2, Cut.L).padding(horizontal = 18.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text("Серия".uppercase(), style = MaterialTheme.typography.labelSmall, color = Ambal.Ash)
            Spacer(Modifier.height(2.dp))
            Text(
                if (streak == 0) "Сделайте запись сегодня, чтобы начать серию" else "$streak ${dayWord(streak)} подряд с записями",
                style = MaterialTheme.typography.bodyMedium, color = Ambal.Marble,
            )
            Spacer(Modifier.height(10.dp))
            // последние 7 дней: заполненные отрезки — дни серии
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                repeat(7) { i ->
                    Box(Modifier.weight(1f).height(4.dp).background(if (i < streak) Ambal.Bronze else Ambal.Graphite4))
                }
            }
        }
        Spacer(Modifier.width(18.dp))
        Text(streak.toString(), style = NumberStyle.copy(fontSize = 34.sp, color = if (streak > 0) Ambal.Bronze else Ambal.Steel))
    }
}

private fun dayWord(n: Int): String {
    val m10 = n % 10
    val m100 = n % 100
    return when {
        m10 == 1 && m100 != 11 -> "день"
        m10 in 2..4 && m100 !in 12..14 -> "дня"
        else -> "дней"
    }
}

@Composable
private fun MacroRow(label: String, value: Double, target: Int?) {
    Column {
        Row {
            Text(label.uppercase(), style = MaterialTheme.typography.labelSmall, color = Ambal.Ash, modifier = Modifier.weight(1f))
            Text("${value.fmt(0)}${target?.let { " / $it" } ?: ""} г", style = NumberStyle.copy(fontSize = 13.sp, color = Ambal.Stone))
        }
        Spacer(Modifier.height(4.dp))
        NormBar(if (target != null && target > 0) (value / target).toFloat() else 0f, height = 6.dp)
    }
}

@Composable
private fun Tile(label: String, icon: ImageVector, index: Int, modifier: Modifier, onClick: () -> Unit) {
    Column(
        modifier.aspectRatio(1.05f).staggeredEnter(index + 2)
            .background(Ambal.Graphite2, Cut.M)
            .pressable(onClick).padding(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(icon, null, tint = Ambal.Bronze, modifier = Modifier.size(26.dp))
        Spacer(Modifier.height(10.dp))
        Text(label, style = MaterialTheme.typography.bodyMedium, color = Ambal.Marble, maxLines = 1, textAlign = TextAlign.Center)
    }
}

@Composable
private fun WalkCard(steps: Int, startedAt: Long, sensor: Boolean, heightCm: Double, onFinish: () -> Unit) {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(startedAt) { while (true) { now = System.currentTimeMillis(); delay(1000) } }
    val pulse = rememberInfiniteTransition(label = "walk")
    val a by pulse.animateFloat(0.25f, 1f, infiniteRepeatable(tween(900), RepeatMode.Reverse), label = "pulse")
    val elapsed = ((now - startedAt) / 1000).coerceAtLeast(0)
    Plate(Modifier.padding(horizontal = 20.dp).padding(top = 12.dp), background = Ambal.Red) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Canvas(Modifier.size(10.dp).graphicsLayer { alpha = a }) { drawCircle(Ambal.BronzeLight) }
            Spacer(Modifier.width(8.dp))
            Text("ПРОГУЛКА", style = MaterialTheme.typography.labelMedium, color = Ambal.BronzeLight, modifier = Modifier.weight(1f))
            Text("%02d:%02d:%02d".format(elapsed / 3600, elapsed / 60 % 60, elapsed % 60), style = NumberStyle.copy(fontSize = 16.sp, color = Ambal.White))
        }
        Row(verticalAlignment = Alignment.Bottom) {
            Text(steps.toString(), style = NumberStyle.copy(fontSize = 64.sp, color = Ambal.White, lineHeight = 64.sp))
            Spacer(Modifier.width(8.dp))
            Text("ШАГОВ · ${ExerciseMath.stepsKm(steps, heightCm).fmt(2)} КМ", style = MaterialTheme.typography.labelMedium, color = Ambal.Marble, modifier = Modifier.padding(bottom = 10.dp))
        }
        if (!sensor) Text("На устройстве нет датчика шагов.", color = Ambal.Marble, style = MaterialTheme.typography.bodySmall)
        Spacer(Modifier.height(8.dp))
        Box(
            Modifier.fillMaxWidth().background(Ambal.Graphite, Cut.S).pressable(onFinish).padding(14.dp),
            contentAlignment = Alignment.Center,
        ) { Text("ЗАВЕРШИТЬ ПРОГУЛКУ", style = MaterialTheme.typography.labelLarge, color = Ambal.BronzeLight) }
    }
}

@Composable
private fun FeedRow(title: String, detail: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Chevron(Modifier.size(width = 7.dp, height = 10.dp), Ambal.Bronze)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium)
            Text(detail, style = MaterialTheme.typography.bodySmall, color = Ambal.Ash)
        }
    }
    Box(Modifier.fillMaxWidth().height(1.dp).background(Ambal.Graphite3))
}

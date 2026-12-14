package com.ambalbook.ui.screens.home

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.automirrored.filled.Notes
import androidx.compose.material.icons.filled.DirectionsWalk
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.ListAlt
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Straighten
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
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
import com.ambalbook.ui.components.AmbalSheet
import com.ambalbook.ui.components.AmbalTextField
import com.ambalbook.ui.components.ButtonKind
import com.ambalbook.ui.components.EmptyState
import com.ambalbook.ui.components.ExercisePickerSheet
import com.ambalbook.ui.components.ExerciseValues
import com.ambalbook.ui.components.FoodPickerSheet
import com.ambalbook.ui.components.IconSquare
import com.ambalbook.ui.components.MeanderDivider
import com.ambalbook.ui.components.MeasurePickerSheet
import com.ambalbook.ui.components.NormBar
import com.ambalbook.ui.components.Plate
import com.ambalbook.ui.components.SectionHeader
import com.ambalbook.ui.components.SquareGauge
import com.ambalbook.ui.components.StatCell
import com.ambalbook.ui.components.cornerMarks
import com.ambalbook.ui.components.pressable
import com.ambalbook.ui.components.staggeredEnter
import com.ambalbook.ui.theme.Ambal
import com.ambalbook.ui.theme.NumberStyle
import com.ambalbook.util.RU
import com.ambalbook.util.fmt
import com.ambalbook.util.roman
import com.ambalbook.util.today
import com.ambalbook.util.toDate
import com.ambalbook.util.weekday
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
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
    private fun <T> kotlinx.coroutines.flow.Flow<T>.state(i: T) = stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), i)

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

    suspend fun resolve(text: String) = foods.resolve(text)
    fun addFood(f: FoodEntity, a: Double, u: FoodUnit) = viewModelScope.launch { foods.addToDay(day, f, a, u) }
    fun addDrafts(d: List<FoodDraft>) = viewModelScope.launch { d.forEach { foods.addToDay(day, it.food, it.amount, it.unit) } }

    suspend fun createExercise(name: String, kind: ExerciseKind) = exercises.getOrCreate(name, kind)
    suspend fun lastValues(e: ExerciseEntity) = exercises.lastLogFor(e.id)?.let {
        ExerciseValues(it.sets, it.reps, it.weightKg, it.durationMin, it.distanceKm)
    }
    fun addExercise(e: ExerciseEntity, v: ExerciseValues?) = viewModelScope.launch {
        exercises.addToDay(day, e, v?.sets, v?.reps, v?.weightKg, v?.durationMin, v?.distanceKm)
    }

    suspend fun lastMeasure(id: Long) = measures.lastValue(id)
    suspend fun createPart(n: String, u: String) = measures.getOrCreatePart(n, u)
    fun addMeasure(p: BodyPartEntity, v: Double) = viewModelScope.launch { measures.addToDay(day, p, v) }

    fun addText(text: String) = viewModelScope.launch {
        val html = text.trim().split("\n").joinToString("") { "<p>${android.text.TextUtils.htmlEncode(it)}</p>" }
        journal.addBlockToDay(day, BlockType.TEXT, BlockData.Text(html))
    }

    fun applyProgram(id: Long) = viewModelScope.launch { programs.applyToDay(id, day) }
}

private enum class Quick { FOOD, EXERCISE, MEASURE, TEXT, PROGRAM }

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
    var sheet by remember { mutableStateOf<Quick?>(null) }

    val permissions = buildList {
        add(Manifest.permission.ACTIVITY_RECOGNITION)
        if (Build.VERSION.SDK_INT >= 33) add(Manifest.permission.POST_NOTIFICATIONS)
    }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { res ->
        if (res[Manifest.permission.ACTIVITY_RECOGNITION] == true) WalkTracker.start(context)
    }
    fun startWalk() {
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.ACTIVITY_RECOGNITION) == PackageManager.PERMISSION_GRANTED
        if (granted) WalkTracker.start(context) else launcher.launch(permissions.toTypedArray())
    }

    val date = today().toDate()
    Column(Modifier.fillMaxSize().background(Ambal.Graphite).verticalScroll(rememberScrollState())) {
        // Шапка
        Column(Modifier.statusBarsPadding().padding(horizontal = 20.dp).padding(top = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        "${date.weekday()} · ${roman(date.dayOfMonth)} ${date.format(DateTimeFormatter.ofPattern("MMMM", RU))}".uppercase(RU),
                        style = MaterialTheme.typography.labelSmall, color = Ambal.Ash,
                    )
                    Text(
                        "AVE" + (profile?.name?.takeIf { it.isNotBlank() }?.let { ", ${it.uppercase(RU)}" } ?: ""),
                        style = MaterialTheme.typography.displaySmall,
                    )
                }
                IconSquare(Icons.Default.Settings, openSettings)
            }
            Spacer(Modifier.height(10.dp))
            MeanderDivider()
        }

        // Табло дня
        val kcal = food.sumOf { it.log.kcal }
        val p = food.sumOf { it.log.protein }
        val f = food.sumOf { it.log.fat }
        val c = food.sumOf { it.log.carbs }
        val weight = profile?.weightKg ?: 70.0
        val burned = ex.sumOf { ExerciseMath.kcal(it.exercise.met, weight, it.log.sets, it.log.durationMin) } + steps.sumOf { it.kcal }
        Plate(Modifier.padding(20.dp).staggeredEnter(0), marks = true, onClick = openStats) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SquareGauge(
                    progress = target?.let { (kcal / it.kcal).toFloat() } ?: 0f,
                    modifier = Modifier.size(132.dp),
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(kcal.fmt(0), style = NumberStyle.copy(fontSize = 34.sp, color = Ambal.Marble))
                        Text("ИЗ ${target?.kcal ?: "—"}", style = MaterialTheme.typography.labelSmall, color = Ambal.Ash)
                        Text("ККАЛ", style = MaterialTheme.typography.labelSmall, color = Ambal.Steel)
                    }
                }
                Spacer(Modifier.width(18.dp))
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

        // Прогулка
        AnimatedVisibility(walk.running, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
            WalkCard(walk.steps, walk.startedAt, walk.sensorAvailable, profile?.heightCm ?: 175.0) {
                WalkTracker.finish(context)
            }
        }

        // Конструктор
        Column(Modifier.padding(horizontal = 20.dp)) {
            SectionHeader("Конструктор", numeral = 1)
            Text(
                "Запишите в пару касаний — всё попадёт в сегодняшнюю заметку.",
                style = MaterialTheme.typography.bodySmall, color = Ambal.Ash,
            )
            Spacer(Modifier.height(12.dp))
            val tiles = listOf(
                Triple("Еда", Icons.Default.Restaurant) { sheet = Quick.FOOD },
                Triple("Упражнение", Icons.Default.FitnessCenter) { sheet = Quick.EXERCISE },
                Triple(if (walk.running) "Идёт прогулка" else "Прогулка", Icons.Default.DirectionsWalk) {
                    if (!walk.running) startWalk()
                },
                Triple("Замер", Icons.Default.Straighten) { sheet = Quick.MEASURE },
                Triple("Запись", Icons.AutoMirrored.Filled.Notes) { sheet = Quick.TEXT },
                Triple("Программа", Icons.Default.ListAlt) { sheet = Quick.PROGRAM },
            )
            FlowRow(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                maxItemsInEachRow = 3,
            ) {
                tiles.forEachIndexed { i, (label, icon, action) ->
                    Tile(label, icon, i, Modifier.weight(1f), action)
                }
            }
            Spacer(Modifier.height(16.dp))
            AmbalButton("Открыть заметку дня", { openNote(today()) }, Modifier.fillMaxWidth(), icon = Icons.AutoMirrored.Filled.ArrowForward, kind = ButtonKind.Outline)

            // Записано сегодня
            SectionHeader("Сегодня на арене", numeral = 2, modifier = Modifier.padding(top = 12.dp))
            if (food.isEmpty() && ex.isEmpty() && steps.isEmpty()) {
                EmptyState("Пока тихо", "Начните день: запишите завтрак или первую тренировку.")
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

    when (sheet) {
        Quick.FOOD -> {
            val foods by vm.foodList.collectAsStateWithLifecycle()
            FoodPickerSheet(
                foods, vm.aiAvailable, { sheet = null },
                resolve = { vm.resolve(it) },
                onPick = { fd, a, u -> sheet = null; vm.addFood(fd, a, u) },
                onConfirmDrafts = { sheet = null; vm.addDrafts(it) },
            )
        }
        Quick.EXERCISE -> {
            val list by vm.exerciseList.collectAsStateWithLifecycle()
            ExercisePickerSheet(
                list, { sheet = null }, askValues = true,
                lastValues = { vm.lastValues(it) },
                onCreate = { n, k -> vm.createExercise(n, k) },
                onPick = { e, v -> sheet = null; vm.addExercise(e, v) },
            )
        }
        Quick.MEASURE -> {
            val parts by vm.parts.collectAsStateWithLifecycle()
            MeasurePickerSheet(
                parts, { sheet = null },
                lastValue = { vm.lastMeasure(it) },
                onCreatePart = { n, u -> vm.createPart(n, u) },
                onAdd = { pp, v -> sheet = null; vm.addMeasure(pp, v) },
            )
        }
        Quick.TEXT -> {
            var text by remember { mutableStateOf("") }
            AmbalSheet({ sheet = null }, "Запись") {
                AmbalTextField(text, { text = it }, "Мысли, самочувствие, планы", singleLine = false, minLines = 4)
                Spacer(Modifier.height(12.dp))
                AmbalButton("Записать", { vm.addText(text); sheet = null }, Modifier.fillMaxWidth(), enabled = text.isNotBlank())
            }
        }
        Quick.PROGRAM -> {
            val programs by vm.programList.collectAsStateWithLifecycle()
            AmbalSheet({ sheet = null }, "Программа на сегодня") {
                if (programs.isEmpty()) Text(
                    "Создайте программу во вкладке «Тренировки» — и вносите её в день одним касанием.",
                    color = Ambal.Ash, style = MaterialTheme.typography.bodyMedium,
                )
                programs.forEachIndexed { i, pr ->
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 4.dp).background(Ambal.Graphite3)
                            .pressable({ vm.applyProgram(pr.id); sheet = null }).padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(roman(i + 1), style = MaterialTheme.typography.headlineSmall, color = Ambal.Steel, modifier = Modifier.width(48.dp))
                        Text(pr.name.uppercase(RU), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                        Icon(Icons.AutoMirrored.Filled.ArrowForward, null, tint = Ambal.Ash)
                    }
                }
            }
        }
        null -> Unit
    }
}

@Composable
private fun MacroRow(label: String, value: Double, target: Int?) {
    Column {
        Row {
            Text(label.uppercase(), style = MaterialTheme.typography.labelSmall, color = Ambal.Ash, modifier = Modifier.weight(1f))
            Text("${value.fmt(0)}${target?.let { " / $it" } ?: ""} г", style = NumberStyle.copy(fontSize = 12.sp, color = Ambal.Stone))
        }
        Spacer(Modifier.height(4.dp))
        NormBar(if (target != null && target > 0) (value / target).toFloat() else 0f, height = 5.dp)
    }
}

@Composable
private fun Tile(label: String, icon: ImageVector, index: Int, modifier: Modifier, onClick: () -> Unit) {
    Column(
        modifier.aspectRatio(1f).staggeredEnter(index + 1)
            .background(Ambal.Graphite2).border(1.dp, Ambal.Graphite4)
            .cornerMarks(Ambal.Iron, 6.dp, 1.dp)
            .pressable(onClick).padding(12.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(roman(index + 1), style = MaterialTheme.typography.labelSmall, color = Ambal.Steel)
        Icon(icon, null, tint = Ambal.Marble, modifier = Modifier.size(26.dp).align(Alignment.CenterHorizontally))
        Text(label.uppercase(), style = MaterialTheme.typography.labelSmall, maxLines = 1, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
    }
}

@Composable
private fun WalkCard(steps: Int, startedAt: Long, sensor: Boolean, heightCm: Double, onFinish: () -> Unit) {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(startedAt) { while (true) { now = System.currentTimeMillis(); delay(1000) } }
    val pulse = rememberInfiniteTransition(label = "walk")
    val a by pulse.animateFloat(0.25f, 1f, infiniteRepeatable(tween(900), RepeatMode.Reverse), label = "pulse")
    val elapsed = ((now - startedAt) / 1000).coerceAtLeast(0)
    Plate(Modifier.padding(horizontal = 20.dp).padding(bottom = 16.dp), background = Ambal.Marble, border = Ambal.Marble) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Canvas(Modifier.size(10.dp).graphicsLayer { alpha = a }) { drawRect(Ambal.Graphite) }
            Spacer(Modifier.width(8.dp))
            Text("ПРОГУЛКА ИДЁТ", style = MaterialTheme.typography.labelMedium, color = Ambal.Graphite, modifier = Modifier.weight(1f))
            Text("%02d:%02d:%02d".format(elapsed / 3600, elapsed / 60 % 60, elapsed % 60), style = NumberStyle.copy(fontSize = 16.sp, color = Ambal.Graphite))
        }
        Row(verticalAlignment = Alignment.Bottom) {
            Text(steps.toString(), style = NumberStyle.copy(fontSize = 64.sp, color = Ambal.Graphite, lineHeight = 64.sp))
            Spacer(Modifier.width(8.dp))
            Text("ШАГОВ · ${ExerciseMath.stepsKm(steps, heightCm).fmt(2)} КМ", style = MaterialTheme.typography.labelMedium, color = Ambal.Iron, modifier = Modifier.padding(bottom = 10.dp))
        }
        if (!sensor) Text("На устройстве нет датчика шагов.", color = Ambal.Iron, style = MaterialTheme.typography.bodySmall)
        Spacer(Modifier.height(8.dp))
        Box(
            Modifier.fillMaxWidth().background(Ambal.Graphite).pressable(onFinish).padding(14.dp),
            contentAlignment = Alignment.Center,
        ) { Text("ЗАВЕРШИТЬ ПРОГУЛКУ", style = MaterialTheme.typography.labelLarge, color = Ambal.Marble) }
    }
}

@Composable
private fun FeedRow(title: String, detail: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Canvas(Modifier.size(6.dp)) { drawRect(Ambal.Stone, topLeft = Offset.Zero) }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium)
            Text(detail, style = MaterialTheme.typography.bodySmall, color = Ambal.Ash)
        }
    }
    Box(Modifier.fillMaxWidth().height(1.dp).background(Ambal.Graphite3))
}

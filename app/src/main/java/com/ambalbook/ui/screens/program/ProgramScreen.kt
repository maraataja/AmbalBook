package com.ambalbook.ui.screens.program

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DragIndicator
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.ambalbook.data.db.ExerciseEntity
import com.ambalbook.data.db.ProgramEntity
import com.ambalbook.data.db.ProgramItemEntity
import com.ambalbook.data.db.ProgramItemRow
import com.ambalbook.data.repo.ExerciseRepository
import com.ambalbook.data.repo.ProgramRepository
import com.ambalbook.domain.model.ExerciseKind
import com.ambalbook.ui.components.AmbalButton
import com.ambalbook.ui.components.ButtonKind
import com.ambalbook.ui.components.CellField
import com.ambalbook.ui.components.ExercisePickerSheet
import com.ambalbook.ui.components.IconSquare
import com.ambalbook.ui.components.ScreenTop
import com.ambalbook.ui.components.SectionHeader
import com.ambalbook.ui.navigation.ProgramRoute
import com.ambalbook.ui.theme.Ambal
import com.ambalbook.util.fmt
import com.ambalbook.util.roman
import com.ambalbook.util.toDoubleOrNullLenient
import com.ambalbook.util.today
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState
import javax.inject.Inject

@HiltViewModel
class ProgramViewModel @Inject constructor(
    savedState: SavedStateHandle,
    private val programs: ProgramRepository,
    private val exercises: ExerciseRepository,
) : ViewModel() {
    val id = savedState.toRoute<ProgramRoute>().id
    val program = MutableStateFlow<ProgramEntity?>(null)
    val items = programs.items(id).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val exerciseList = exercises.all.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val applied = MutableStateFlow(false)

    init {
        viewModelScope.launch { program.value = programs.get(id) }
    }

    fun rename(name: String) = viewModelScope.launch {
        program.value?.let { val p = it.copy(name = name); program.value = p; programs.update(p) }
    }

    suspend fun createExercise(name: String, kind: ExerciseKind) = exercises.getOrCreate(name, kind)

    fun add(e: ExerciseEntity) = viewModelScope.launch {
        val last = exercises.lastLogFor(e.id)
        programs.addItem(
            id, e.id,
            sets = last?.sets ?: if (e.kind.usesSets) 3 else null,
            reps = last?.reps ?: if (e.kind.usesReps) 10 else null,
            weight = last?.weightKg,
            duration = last?.durationMin ?: if (e.kind.usesDuration) 30.0 else null,
        )
    }

    fun update(i: ProgramItemEntity) = viewModelScope.launch { programs.updateItem(i) }
    fun remove(id: Long) = viewModelScope.launch { programs.deleteItem(id) }
    fun reorder(list: List<ProgramItemRow>) = viewModelScope.launch { programs.reorder(list.map { it.item }) }
    fun delete(done: () -> Unit) = viewModelScope.launch { programs.delete(id); done() }
    fun applyToday() = viewModelScope.launch { programs.applyToDay(id, today()); applied.value = true }
}

@Composable
fun ProgramScreen(onBack: () -> Unit, openExercise: (Long) -> Unit, vm: ProgramViewModel = hiltViewModel()) {
    val program by vm.program.collectAsStateWithLifecycle()
    val items by vm.items.collectAsStateWithLifecycle()
    val exercises by vm.exerciseList.collectAsStateWithLifecycle()
    val applied by vm.applied.collectAsStateWithLifecycle()
    var pick by remember { mutableStateOf(false) }

    var local by remember { mutableStateOf(items) }
    var dragging by remember { mutableStateOf(false) }
    LaunchedEffect(items) { if (!dragging) local = items }
    val listState = rememberLazyListState()
    val reorder = rememberReorderableLazyListState(listState) { from, to ->
        val a = local.indexOfFirst { it.item.id == from.key }
        val b = local.indexOfFirst { it.item.id == to.key }
        if (a >= 0 && b >= 0) local = local.toMutableList().apply { add(b, removeAt(a)) }
    }

    LazyColumn(Modifier.fillMaxSize().background(Ambal.Graphite), state = listState, contentPadding = PaddingValues(bottom = 32.dp)) {
        item {
            ScreenTop(program?.name ?: "Программа", overline = "Программа тренировки", onBack = onBack) {
                IconSquare(Icons.Default.Delete, { vm.delete(onBack) }, contentDescription = "Удалить")
            }
        }
        item {
            Column(Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
                var name by remember(program?.id) { mutableStateOf(program?.name ?: "") }
                CellField(
                    name, { name = it; vm.rename(it) }, Modifier.fillMaxWidth(), numeric = false,
                    placeholder = "Название", align = androidx.compose.ui.text.style.TextAlign.Start,
                    style = MaterialTheme.typography.headlineSmall, fontSize = 20.sp,
                )
                Spacer(Modifier.padding(4.dp))
                AmbalButton(
                    if (applied) "Внесено в сегодняшнюю заметку" else "Начать — внести в сегодня",
                    { vm.applyToday() }, Modifier.fillMaxWidth(), icon = Icons.Default.PlayArrow,
                    enabled = !applied && items.isNotEmpty(),
                )
                SectionHeader("Упражнения", numeral = 1, modifier = Modifier.padding(top = 12.dp))
            }
        }
        items(local, key = { it.item.id }) { row ->
            ReorderableItem(reorder, key = row.item.id) { isDragging ->
                val elev by animateDpAsState(if (isDragging) 12.dp else 0.dp, label = "e")
                val i = local.indexOf(row)
                val it = row.item
                val k = row.exercise.kind
                Row(
                    Modifier.padding(horizontal = 20.dp, vertical = 3.dp).fillMaxWidth().shadow(elev)
                        .background(Ambal.Graphite2).border(1.dp, Ambal.Graphite4).padding(start = 4.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.size(32.dp).draggableHandle(
                        onDragStarted = { dragging = true },
                        onDragStopped = { dragging = false; vm.reorder(local) },
                    ), contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.DragIndicator, null, tint = Ambal.Steel, modifier = Modifier.size(18.dp))
                    }
                    Text(roman(i + 1), style = MaterialTheme.typography.labelMedium, color = Ambal.Ash, modifier = Modifier.width(28.dp))
                    Column(Modifier.weight(1f).clickable { openExercise(row.exercise.id) }) {
                        Text(row.exercise.name, style = MaterialTheme.typography.bodyMedium, maxLines = 2)
                        Text(k.title.uppercase(), style = MaterialTheme.typography.labelSmall, color = Ambal.Steel)
                    }
                    if (k.usesSets) Num(it.sets?.toString() ?: "", "подх") { s -> vm.update(it.copy(sets = s.toIntOrNull())) }
                    if (k.usesReps) Num(it.reps?.toString() ?: "", "повт") { s -> vm.update(it.copy(reps = s.toIntOrNull())) }
                    if (k.usesWeight) Num(it.weightKg?.fmt(2) ?: "", "кг") { s -> vm.update(it.copy(weightKg = s.toDoubleOrNullLenient())) }
                    if (k.usesDuration) Num(it.durationMin?.fmt() ?: "", "мин") { s -> vm.update(it.copy(durationMin = s.toDoubleOrNullLenient())) }
                    Box(Modifier.size(28.dp).clickable { vm.remove(it.id) }, contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.Close, null, tint = Ambal.Steel, modifier = Modifier.size(14.dp))
                    }
                }
            }
        }
        item {
            Box(Modifier.padding(20.dp)) {
                AmbalButton("Добавить упражнение", { pick = true }, Modifier.fillMaxWidth(), icon = Icons.Default.Add, kind = ButtonKind.Outline)
            }
        }
    }

    if (pick) ExercisePickerSheet(
        exercises = exercises,
        onDismiss = { pick = false },
        askValues = false,
        onCreate = { n, k -> vm.createExercise(n, k) },
        onPick = { e, _ -> pick = false; vm.add(e) },
    )
}

@Composable
private fun Num(value: String, unit: String, onChange: (String) -> Unit) {
    var text by remember(value) { mutableStateOf(value) }
    Column(Modifier.width(46.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        CellField(text, { text = it; onChange(it) }, Modifier.fillMaxWidth())
        Text(unit, style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp), color = Ambal.Steel)
    }
}

package com.ambalbook.ui.screens.workouts

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.ambalbook.data.db.ExerciseEntity
import com.ambalbook.data.repo.ExerciseRepository
import com.ambalbook.data.repo.ProgramRepository
import com.ambalbook.domain.model.AiStatus
import com.ambalbook.domain.model.ExerciseKind
import com.ambalbook.ui.components.AmbalButton
import com.ambalbook.ui.components.AmbalSheet
import com.ambalbook.ui.components.AmbalTextField
import com.ambalbook.ui.components.EmptyState
import com.ambalbook.ui.components.ExercisePickerSheet
import com.ambalbook.ui.components.IconSquare
import com.ambalbook.ui.components.ScreenTop
import com.ambalbook.ui.components.SectionHeader
import com.ambalbook.ui.components.cornerMarks
import com.ambalbook.ui.components.pressable
import com.ambalbook.ui.components.staggeredEnter
import com.ambalbook.ui.theme.Ambal
import com.ambalbook.util.RU
import com.ambalbook.util.roman
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class WorkoutsViewModel @Inject constructor(
    private val programs: ProgramRepository,
    private val exercises: ExerciseRepository,
) : ViewModel() {
    val programList = programs.programs.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val itemsByProgram = programs.allItems.map { l -> l.groupBy { it.item.programId } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())
    val exerciseList = exercises.all.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val usage = exercises.usage.map { l -> l.associate { it.exerciseId to it.cnt } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())
    val enriching = exercises.enriching

    suspend fun createProgram(name: String) = programs.create(name)
    suspend fun createExercise(name: String, kind: ExerciseKind) = exercises.getOrCreate(name, kind)
    fun toggleFavorite(e: ExerciseEntity) = viewModelScope.launch { exercises.update(e.copy(isFavorite = !e.isFavorite)) }
}

@Composable
fun WorkoutsScreen(
    openExercise: (Long) -> Unit,
    openProgram: (Long) -> Unit,
    openSettings: () -> Unit,
    vm: WorkoutsViewModel = hiltViewModel(),
) {
    val programs by vm.programList.collectAsStateWithLifecycle()
    val items by vm.itemsByProgram.collectAsStateWithLifecycle()
    val exercises by vm.exerciseList.collectAsStateWithLifecycle()
    val usage by vm.usage.collectAsStateWithLifecycle()
    val enriching by vm.enriching.collectAsStateWithLifecycle()
    var newProgram by remember { mutableStateOf(false) }
    var newExercise by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    LazyColumn(Modifier.fillMaxSize().background(Ambal.Graphite), contentPadding = PaddingValues(bottom = 24.dp)) {
        item {
            ScreenTop("Мои тренировки", overline = "Ludus · школа гладиаторов") {
                IconSquare(Icons.Default.NotificationsActive, openSettings, contentDescription = "Напоминания")
            }
        }
        item {
            Column(Modifier.padding(horizontal = 20.dp)) {
                SectionHeader("Программы", numeral = 1) {
                    IconSquare(Icons.Default.Add, { newProgram = true }, size = 32.dp)
                }
                if (programs.isEmpty()) Text(
                    "Соберите программу из своих упражнений — например, «Грудь и трицепс» — и вносите её в день одним касанием.",
                    style = MaterialTheme.typography.bodyMedium, color = Ambal.Ash,
                )
            }
        }
        itemsIndexed(programs, key = { _, p -> "p${p.id}" }) { i, p ->
            val list = items[p.id].orEmpty()
            Row(
                Modifier.padding(horizontal = 20.dp, vertical = 4.dp).fillMaxWidth().staggeredEnter(i).animateItem()
                    .background(Ambal.Graphite2).border(1.dp, Ambal.Graphite4).cornerMarks(Ambal.Iron, 6.dp, 1.dp)
                    .pressable({ openProgram(p.id) }).padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(roman(i + 1), style = MaterialTheme.typography.headlineMedium, color = Ambal.Steel, modifier = Modifier.width(56.dp))
                Column(Modifier.weight(1f)) {
                    Text(p.name.uppercase(RU), style = MaterialTheme.typography.titleMedium)
                    Text(
                        if (list.isEmpty()) "Пустая программа" else list.joinToString(" · ") { it.exercise.name },
                        style = MaterialTheme.typography.bodySmall, color = Ambal.Ash, maxLines = 2,
                    )
                }
                Icon(Icons.AutoMirrored.Filled.ArrowForward, null, tint = Ambal.Ash)
            }
        }
        item {
            Column(Modifier.padding(horizontal = 20.dp).padding(top = 16.dp)) {
                SectionHeader("Арсенал упражнений", numeral = 2) {
                    IconSquare(Icons.Default.Add, { newExercise = true }, size = 32.dp)
                }
                if (exercises.isEmpty()) EmptyState(
                    "Арсенал пуст",
                    "Добавьте упражнения, которые делаете. Нейросеть расскажет, какие мышцы они нагружают и сколько подходов нужно.",
                )
            }
        }
        itemsIndexed(exercises, key = { _, e -> "e${e.id}" }) { _, e ->
            Row(
                Modifier.padding(horizontal = 20.dp).fillMaxWidth().animateItem().clickable { openExercise(e.id) }.padding(vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(e.name, style = MaterialTheme.typography.bodyLarge)
                    Text(
                        buildString {
                            append(e.kind.title)
                            usage[e.id]?.let { append(" · записей: $it") }
                            when {
                                e.id in enriching || e.aiStatus == AiStatus.PENDING -> append(" · ИИ готовит справку…")
                                e.aiStatus == AiStatus.FAILED -> append(" · справка не загружена")
                                e.muscles.isNotEmpty() -> append(" · " + e.muscles.filter { it.load >= 1 }.joinToString { it.muscle.title })
                            }
                        },
                        style = MaterialTheme.typography.bodySmall, color = Ambal.Ash, maxLines = 1,
                    )
                }
                Box(Modifier.size(36.dp).clickable { vm.toggleFavorite(e) }, contentAlignment = Alignment.Center) {
                    Icon(if (e.isFavorite) Icons.Default.Star else Icons.Default.StarBorder, null, tint = if (e.isFavorite) Ambal.Marble else Ambal.Steel)
                }
            }
            Box(Modifier.padding(horizontal = 20.dp).fillMaxWidth().height(1.dp).background(Ambal.Graphite3))
        }
    }

    if (newProgram) {
        var name by remember { mutableStateOf("") }
        AmbalSheet({ newProgram = false }, "Новая программа") {
            AmbalTextField(name, { name = it }, "Название", placeholder = "Например, «День ног»")
            Spacer(Modifier.height(12.dp))
            AmbalButton("Создать", {
                scope.launch { val id = vm.createProgram(name); newProgram = false; openProgram(id) }
            }, Modifier.fillMaxWidth(), enabled = name.isNotBlank())
        }
    }
    if (newExercise) ExercisePickerSheet(
        exercises = exercises,
        onDismiss = { newExercise = false },
        askValues = false,
        onCreate = { n, k -> vm.createExercise(n, k) },
        onPick = { e, _ -> newExercise = false; openExercise(e.id) },
    )
}

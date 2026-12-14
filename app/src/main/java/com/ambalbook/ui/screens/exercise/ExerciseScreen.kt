package com.ambalbook.ui.screens.exercise

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.ambalbook.data.db.ExerciseEntity
import com.ambalbook.data.repo.ExerciseRepository
import com.ambalbook.data.repo.ProfileRepository
import com.ambalbook.domain.ExerciseMath
import com.ambalbook.domain.model.AiStatus
import com.ambalbook.domain.model.ExerciseKind
import com.ambalbook.domain.model.Goal
import com.ambalbook.ui.components.AmbalButton
import com.ambalbook.ui.components.ButtonKind
import com.ambalbook.ui.components.CellField
import com.ambalbook.ui.components.IconSquare
import com.ambalbook.ui.components.NormBar
import com.ambalbook.ui.components.Plate
import com.ambalbook.ui.components.ScreenTop
import com.ambalbook.ui.components.SectionHeader
import com.ambalbook.ui.components.SelectTag
import com.ambalbook.ui.components.StatCell
import com.ambalbook.ui.navigation.ExerciseRoute
import com.ambalbook.ui.screens.stats.ExerciseProgress
import com.ambalbook.ui.theme.Ambal
import com.ambalbook.ui.theme.Cut
import com.ambalbook.ui.theme.NumberStyle
import com.ambalbook.util.fmt
import com.ambalbook.util.short
import com.ambalbook.util.toDate
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class ExerciseViewModel @Inject constructor(
    savedState: SavedStateHandle,
    private val repo: ExerciseRepository,
    profile: ProfileRepository,
) : ViewModel() {
    val id = savedState.toRoute<ExerciseRoute>().id
    val exercise = repo.observe(id).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)
    val logs = repo.logsFor(id).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val profile = profile.profile.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)
    val enriching = repo.enriching

    fun rename(e: ExerciseEntity, n: String) = viewModelScope.launch { repo.rename(e, n) }
    fun setKind(e: ExerciseEntity, k: ExerciseKind) = viewModelScope.launch { repo.update(e.copy(kind = k)) }
    fun regenerate() = repo.enrich(id)
    fun delete(e: ExerciseEntity, done: (Boolean) -> Unit) = viewModelScope.launch { done(repo.delete(e)) }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ExerciseScreen(onBack: () -> Unit, vm: ExerciseViewModel = hiltViewModel()) {
    val e by vm.exercise.collectAsStateWithLifecycle()
    val logs by vm.logs.collectAsStateWithLifecycle()
    val profile by vm.profile.collectAsStateWithLifecycle()
    val enriching by vm.enriching.collectAsStateWithLifecycle()
    val context = androidx.compose.ui.platform.LocalContext.current
    val ex = e ?: return
    val busy = ex.id in enriching || ex.aiStatus == AiStatus.PENDING
    val weight = profile?.weightKg ?: 70.0
    val goal = profile?.goal ?: Goal.MAINTAIN

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        ScreenTop(ex.name, overline = "Упражнение · ${ex.kind.title}", onBack = onBack) {
            IconSquare(Icons.Default.Delete, {
                vm.delete(ex) { ok ->
                    if (ok) onBack()
                    else android.widget.Toast.makeText(context, "Упражнение есть в записях — сначала удалите их", android.widget.Toast.LENGTH_LONG).show()
                }
            }, contentDescription = "Удалить")
        }
        Column(Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
            var name by remember(ex.id) { mutableStateOf(ex.name) }
            CellField(
                name, { name = it }, Modifier.fillMaxWidth(), numeric = false, align = TextAlign.Start,
                style = MaterialTheme.typography.titleLarge, fontSize = 20.sp, placeholder = "Название",
            )
            if (name != ex.name && name.isNotBlank()) AmbalButton("Переименовать", { vm.rename(ex, name) }, compact = true, kind = ButtonKind.Outline)
            Spacer(Modifier.height(8.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                ExerciseKind.entries.forEach { k -> SelectTag(k.title, ex.kind == k, { vm.setKind(ex, k) }) }
            }

            SectionHeader("Справка нейросети", numeral = 1, modifier = Modifier.padding(top = 16.dp))
            if (busy) {
                Text("gpt-oss-120b изучает упражнение…", color = Ambal.Stone, style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(6.dp))
                LinearProgressIndicator(Modifier.fillMaxWidth().height(2.dp), color = Ambal.Bronze, trackColor = Ambal.Graphite4)
            } else if (ex.aiStatus == AiStatus.FAILED) {
                Text("Не удалось получить справку (нет сети или ключа).", color = Ambal.Ash, style = MaterialTheme.typography.bodyMedium)
            }
            ex.description?.let {
                Text(it, style = MaterialTheme.typography.bodyLarge, color = Ambal.Stone)
                Spacer(Modifier.height(12.dp))
            }
            if (ex.met != null) Plate(marks = true) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    StatCell("MET", ex.met.fmt())
                    StatCell("расход/час", ExerciseMath.kcal(ex.met, weight, null, 60.0).fmt(0), "ккал")
                    StatCell("подх/нед", (if (goal == Goal.GAIN) ex.weeklySetsGain else ex.weeklySetsLose)?.toString() ?: "—")
                }
                Spacer(Modifier.height(10.dp))
                Row(Modifier.fillMaxWidth()) {
                    Column(Modifier.weight(1f)) {
                        Text("ПОХУДЕНИЕ", style = MaterialTheme.typography.labelSmall, color = Ambal.Ash)
                        Text("${ex.weeklySetsLose ?: "—"} подх/нед · ${ex.repsLose ?: "—"}", style = MaterialTheme.typography.bodyMedium)
                    }
                    Column(Modifier.weight(1f)) {
                        Text("НАБОР", style = MaterialTheme.typography.labelSmall, color = Ambal.Ash)
                        Text("${ex.weeklySetsGain ?: "—"} подх/нед · ${ex.repsGain ?: "—"}", style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
            if (ex.muscles.isNotEmpty()) {
                SectionHeader("Мышцы", numeral = 2, modifier = Modifier.padding(top = 12.dp))
                ex.muscles.sortedByDescending { it.load }.forEach { m ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(m.muscle.title, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.width(110.dp))
                        Box(Modifier.weight(1f)) { NormBar((m.load * 0.8).toFloat(), height = 6.dp) }
                        Text(
                            when { m.load >= 1 -> "основная"; m.load >= 0.5 -> "вспомог."; else -> "стабилиз." }.uppercase(),
                            style = MaterialTheme.typography.labelSmall, color = Ambal.Ash,
                            modifier = Modifier.width(80.dp), textAlign = TextAlign.End,
                        )
                    }
                }
            }
            ex.tips?.let { tips ->
                SectionHeader("Техника", numeral = 3, modifier = Modifier.padding(top = 12.dp))
                tips.split(";").map { it.trim() }.filter { it.isNotBlank() }.forEach { t ->
                    Row(Modifier.padding(vertical = 3.dp)) {
                        Text("—  ", color = Ambal.Steel)
                        Text(t, style = MaterialTheme.typography.bodyMedium, color = Ambal.Stone)
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            AmbalButton(
                "Обновить справку ИИ", { vm.regenerate() }, Modifier.fillMaxWidth(),
                icon = Icons.Default.AutoAwesome, kind = ButtonKind.Outline, enabled = !busy,
            )

            SectionHeader("Прогресс", numeral = 4, modifier = Modifier.padding(top = 16.dp))
            ExerciseProgress(ex, logs)

            SectionHeader("История", numeral = 5, modifier = Modifier.padding(top = 12.dp))
            if (logs.isEmpty()) Text("Ещё не выполнялось.", color = Ambal.Ash, style = MaterialTheme.typography.bodyMedium)
            logs.reversed().take(30).forEach { l ->
                Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(l.epochDay.toDate().short(), style = NumberStyle.copy(fontSize = 14.sp, color = Ambal.Ash), modifier = Modifier.width(60.dp))
                    Text(
                        when {
                            ex.kind.usesDuration -> "${l.sets?.let { "$it × " } ?: ""}${l.durationMin.fmtOr()} мин" + (l.distanceKm?.let { " · ${it.fmt(2)} км" } ?: "")
                            else -> "${l.sets ?: "?"} × ${l.reps ?: "?"}" + (l.weightKg?.let { " · ${it.fmt(2)} кг" } ?: "")
                        },
                        style = NumberStyle.copy(fontSize = 16.sp, color = Ambal.Marble),
                        modifier = Modifier.weight(1f),
                    )
                    ExerciseMath.oneRepMax(l.weightKg, l.reps)?.let {
                        Text("1ПМ ≈ ${it.fmt()}", style = MaterialTheme.typography.labelSmall, color = Ambal.Steel)
                    }
                }
                Box(Modifier.fillMaxWidth().height(1.dp).background(Ambal.Graphite3))
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

private fun Double?.fmtOr() = this?.fmt() ?: "?"

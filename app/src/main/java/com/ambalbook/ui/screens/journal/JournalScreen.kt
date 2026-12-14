package com.ambalbook.ui.screens.journal

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.ambalbook.data.db.NoteSummary
import com.ambalbook.data.repo.JournalRepository
import com.ambalbook.data.repo.ProfileRepository
import com.ambalbook.ui.components.AmbalButton
import com.ambalbook.ui.components.EmptyState
import com.ambalbook.ui.components.IconSquare
import com.ambalbook.ui.components.NormBar
import com.ambalbook.ui.components.ScreenTop
import com.ambalbook.ui.components.cornerMarks
import com.ambalbook.ui.components.pressable
import com.ambalbook.ui.components.staggeredEnter
import com.ambalbook.ui.theme.Ambal
import com.ambalbook.ui.theme.NumberStyle
import com.ambalbook.util.RU
import com.ambalbook.util.fmt
import com.ambalbook.util.human
import com.ambalbook.util.roman
import com.ambalbook.util.toDate
import com.ambalbook.util.today
import com.ambalbook.util.weekday
import com.ambalbook.util.weekdayShort
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import javax.inject.Inject

data class JournalUi(val notes: List<NoteSummary> = emptyList(), val kcalTarget: Int? = null)

@HiltViewModel
class JournalViewModel @Inject constructor(journal: JournalRepository, profile: ProfileRepository) : ViewModel() {
    val ui = combine(journal.summaries, profile.latestTarget) { notes, t ->
        JournalUi(notes.filter { it.blocks > 0 || it.title.isNotBlank() }, t?.kcal)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), JournalUi())
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun JournalScreen(openNote: (Long) -> Unit, vm: JournalViewModel = hiltViewModel()) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    var picker by remember { mutableStateOf(false) }
    val filled = remember(ui.notes) { ui.notes.map { it.epochDay }.toSet() }

    LazyColumn(Modifier.fillMaxSize().background(Ambal.Graphite), contentPadding = PaddingValues(bottom = 24.dp)) {
        item {
            ScreenTop("Дневник", overline = "Liber dierum · книга дней") {
                IconSquare(Icons.Default.CalendarMonth, { picker = true })
            }
        }
        item { WeekStrip(filled, openNote) }
        item {
            Box(Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
                AmbalButton("Заметка на сегодня", { openNote(today()) }, Modifier.fillMaxWidth(), icon = Icons.Default.Edit)
            }
        }
        if (ui.notes.isEmpty()) item {
            EmptyState("Свиток пуст", "Создайте первую заметку — тренировка, еда, замеры и мысли дня.")
        }
        itemsIndexed(ui.notes, key = { _, n -> n.id }) { i, n ->
            NoteCard(n, ui.kcalTarget, Modifier.padding(horizontal = 20.dp, vertical = 5.dp).staggeredEnter(i.coerceAtMost(8)).animateItem()) {
                openNote(n.epochDay)
            }
        }
    }

    if (picker) {
        val state = rememberDatePickerState(initialSelectedDateMillis = System.currentTimeMillis())
        DatePickerDialog(
            onDismissRequest = { picker = false },
            confirmButton = {
                TextButton({
                    picker = false
                    state.selectedDateMillis?.let {
                        openNote(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate().toEpochDay())
                    }
                }) { Text("ОТКРЫТЬ", color = Ambal.Marble) }
            },
            dismissButton = { TextButton({ picker = false }) { Text("ОТМЕНА", color = Ambal.Ash) } },
            colors = DatePickerDefaults.colors(containerColor = Ambal.Graphite2),
        ) {
            DatePicker(
                state,
                colors = DatePickerDefaults.colors(
                    containerColor = Ambal.Graphite2,
                    selectedDayContainerColor = Ambal.Marble,
                    selectedDayContentColor = Ambal.Graphite,
                    todayDateBorderColor = Ambal.Marble,
                    todayContentColor = Ambal.Marble,
                ),
            )
        }
    }
}

@Composable
private fun WeekStrip(filled: Set<Long>, openNote: (Long) -> Unit) {
    val t = today()
    val days = remember(t) { (-27L..0L).map { t + it } }
    val state = rememberLazyListState()
    LaunchedEffect(Unit) { state.scrollToItem(days.size - 1) }
    LazyRow(
        state = state,
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        itemsIndexed(days) { _, d ->
            val date = d.toDate()
            val isToday = d == t
            val has = d in filled
            Column(
                Modifier.width(48.dp)
                    .background(if (isToday) Ambal.Marble else Ambal.Graphite2)
                    .border(1.dp, if (has && !isToday) Ambal.Stone else Ambal.Graphite4)
                    .pressable({ openNote(d) })
                    .padding(vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                val fg = if (isToday) Ambal.Graphite else Ambal.Marble
                Text(date.weekdayShort(), style = MaterialTheme.typography.labelSmall, color = if (isToday) Ambal.Iron else Ambal.Ash)
                Text(date.dayOfMonth.toString(), style = NumberStyle.copy(fontSize = 20.sp, color = fg))
                Spacer(Modifier.height(4.dp))
                Box(Modifier.size(width = 14.dp, height = 2.dp).background(if (has) fg else androidx.compose.ui.graphics.Color.Transparent))
            }
        }
    }
}

@Composable
private fun NoteCard(n: NoteSummary, kcalTarget: Int?, modifier: Modifier, onClick: () -> Unit) {
    val date = n.epochDay.toDate()
    Row(
        modifier.fillMaxWidth().background(Ambal.Graphite2).border(1.dp, Ambal.Graphite4)
            .cornerMarks(Ambal.Iron, 6.dp, 1.dp).pressable(onClick).padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.width(64.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(roman(date.dayOfMonth), style = MaterialTheme.typography.headlineMedium)
            Text(date.format(DateTimeFormatter.ofPattern("LLL", RU)).uppercase(RU), style = MaterialTheme.typography.labelSmall, color = Ambal.Ash)
        }
        Box(Modifier.width(1.dp).height(56.dp).background(Ambal.Graphite4))
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(n.title.ifBlank { date.human() }.uppercase(RU), style = MaterialTheme.typography.titleMedium, maxLines = 1)
            Text(date.weekday(), style = MaterialTheme.typography.bodySmall, color = Ambal.Ash)
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                n.kcal?.let { Meta("${it.fmt(0)} ккал") }
                if (n.exercises > 0) Meta("${n.exercises} упр.")
                n.steps?.let { Meta("$it шаг.") }
                Meta("${n.blocks} бл.")
            }
            if (n.kcal != null && kcalTarget != null) {
                Spacer(Modifier.height(6.dp))
                NormBar((n.kcal / kcalTarget).toFloat(), height = 3.dp)
            }
        }
    }
}

@Composable
private fun Meta(text: String) = Text(text.uppercase(RU), style = MaterialTheme.typography.labelSmall, color = Ambal.Stone)

package com.ambalbook.ui.screens.settings

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDefaults
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.ambalbook.BuildConfig
import com.ambalbook.data.db.ReminderEntity
import com.ambalbook.data.repo.ProfileRepository
import com.ambalbook.data.repo.ReminderRepository
import com.ambalbook.domain.model.Goal
import com.ambalbook.service.reminders.AlarmScheduler
import com.ambalbook.ui.components.AmbalButton
import com.ambalbook.ui.components.AmbalSheet
import com.ambalbook.ui.components.AmbalTextField
import com.ambalbook.ui.components.ButtonKind
import com.ambalbook.ui.components.IconSquare
import com.ambalbook.ui.components.Plate
import com.ambalbook.ui.components.ScreenTop
import com.ambalbook.ui.components.SectionHeader
import com.ambalbook.ui.components.SelectTag
import com.ambalbook.ui.components.StatCell
import com.ambalbook.ui.theme.Ambal
import com.ambalbook.ui.theme.NumberStyle
import com.ambalbook.util.fmt
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val profile: ProfileRepository,
    private val reminders: ReminderRepository,
    val scheduler: AlarmScheduler,
) : ViewModel() {
    val p = profile.profile.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)
    val target = profile.latestTarget.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)
    val list = reminders.all.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun setGoal(g: Goal) = viewModelScope.launch { profile.get()?.let { profile.save(it.copy(goal = g)) } }
    fun add(h: Int, m: Int, label: String, mask: Int) = viewModelScope.launch { reminders.add(h, m, label, mask) }
    fun update(r: ReminderEntity) = viewModelScope.launch { reminders.update(r) }
    fun delete(r: ReminderEntity) = viewModelScope.launch { reminders.delete(r) }
}

private val dayNames = listOf("ПН", "ВТ", "СР", "ЧТ", "ПТ", "СБ", "ВС")

@Composable
fun SettingsScreen(onBack: () -> Unit, editProfile: () -> Unit, vm: SettingsViewModel = hiltViewModel()) {
    val context = LocalContext.current
    val profile by vm.p.collectAsStateWithLifecycle()
    val target by vm.target.collectAsStateWithLifecycle()
    val reminders by vm.list.collectAsStateWithLifecycle()
    var adding by remember { mutableStateOf(false) }
    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }

    Column(Modifier.fillMaxSize().background(Ambal.Graphite).verticalScroll(rememberScrollState())) {
        ScreenTop("Настройки", overline = "Tabularium", onBack = onBack)
        Column(Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
            SectionHeader("Профиль", numeral = 1) {
                IconSquare(Icons.Default.Edit, editProfile, size = 32.dp)
            }
            profile?.let { p ->
                Plate(marks = true, onClick = editProfile) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        StatCell("рост", p.heightCm.fmt(), "см", size = 20.sp)
                        StatCell("вес", p.weightKg.fmt(), "кг", size = 20.sp)
                        StatCell("талия", p.waistCm?.fmt() ?: "—", "см", size = 20.sp)
                        StatCell("шея", p.neckCm?.fmt() ?: "—", "см", size = 20.sp)
                    }
                    target?.let { t ->
                        Spacer(Modifier.height(12.dp))
                        Text(
                            "ЖИР ${t.bodyFatPct.fmt()}% · МЫШЦЫ ${t.musclePct.fmt()}% · НОРМА ${t.kcal} ККАЛ · Б${t.protein} Ж${t.fat} У${t.carbs}",
                            style = MaterialTheme.typography.labelSmall, color = Ambal.Ash,
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text("ЦЕЛЬ — НОРМЫ ПЕРЕСЧИТАЮТСЯ СРАЗУ", style = MaterialTheme.typography.labelSmall, color = Ambal.Ash)
                Spacer(Modifier.height(8.dp))
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Goal.entries.forEach { g -> SelectTag(g.title, p.goal == g, { vm.setGoal(g) }) }
                }
            }

            SectionHeader("Напоминания", numeral = 2, modifier = Modifier.padding(top = 16.dp)) {
                IconSquare(Icons.Default.Add, { adding = true }, size = 32.dp)
            }
            if (Build.VERSION.SDK_INT >= 33) {
                AmbalButton("Разрешить уведомления", { notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) }, Modifier.fillMaxWidth(), kind = ButtonKind.Outline, compact = true)
                Spacer(Modifier.height(6.dp))
            }
            if (!vm.scheduler.canExact() && Build.VERSION.SDK_INT >= 31) {
                AmbalButton("Точное время напоминаний", {
                    context.startActivity(
                        Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:${context.packageName}"))
                    )
                }, Modifier.fillMaxWidth(), kind = ButtonKind.Outline, compact = true)
                Text("Без этого разрешения Android может сдвигать напоминание на несколько минут.", style = MaterialTheme.typography.bodySmall, color = Ambal.Steel)
                Spacer(Modifier.height(6.dp))
            }
            if (reminders.isEmpty()) Text(
                "Добавьте одно или несколько напоминаний в день — например, утренняя зарядка и вечерняя тренировка.",
                style = MaterialTheme.typography.bodyMedium, color = Ambal.Ash,
            )
            reminders.forEach { r -> ReminderRow(r, onToggle = { vm.update(r.copy(enabled = it)) }, onDelete = { vm.delete(r) }) }

            SectionHeader("Нейросеть", numeral = 3, modifier = Modifier.padding(top = 16.dp))
            Plate {
                Text("МОДЕЛЬ", style = MaterialTheme.typography.labelSmall, color = Ambal.Ash)
                Text(BuildConfig.GROQ_MODEL, style = NumberStyle.copy(fontSize = 16.sp, color = Ambal.Marble))
                Spacer(Modifier.height(6.dp))
                Text(
                    if (BuildConfig.GROQ_KEY.isNotBlank()) "Ключ Groq подключён из .env" else "Ключ не найден: добавьте GROQ_KEY в .env и пересоберите",
                    style = MaterialTheme.typography.bodySmall, color = Ambal.Stone,
                )
            }

            SectionHeader("Формулы", numeral = 4, modifier = Modifier.padding(top = 16.dp))
            listOf(
                "Жир: US Navy (обхваты) → RFM (рост и талия) → Deurenberg (ИМТ), берётся самая точная доступная.",
                "Мышцы: скелетная мышечная масса по Lee et al., 2000.",
                "Обмен: Katch–McArdle при известном % жира, иначе Mifflin–St Jeor; × коэффициент активности.",
                "Норма: дефицит 15–25% для похудения, профицит 5–10% для набора.",
                "Белок от безжировой массы: 2.5 г/кг (похудение), 2.3 (набор), 2.1 (поддержание); жиры 25% калорий.",
            ).forEach {
                Row(Modifier.padding(vertical = 3.dp)) {
                    Text("—  ", color = Ambal.Steel)
                    Text(it, style = MaterialTheme.typography.bodySmall, color = Ambal.Stone)
                }
            }
            Spacer(Modifier.height(24.dp))
            Text("AMBAL BOOK · SVDOR ET GLORIA", style = MaterialTheme.typography.labelSmall, color = Ambal.Steel, modifier = Modifier.align(Alignment.CenterHorizontally))
            Spacer(Modifier.height(24.dp))
        }
    }

    if (adding) AddReminderSheet({ adding = false }) { h, m, label, mask -> adding = false; vm.add(h, m, label, mask) }
}

@Composable
private fun ReminderRow(r: ReminderEntity, onToggle: (Boolean) -> Unit, onDelete: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text("%02d:%02d".format(r.hour, r.minute), style = NumberStyle.copy(fontSize = 32.sp, color = if (r.enabled) Ambal.Marble else Ambal.Steel))
            Text(
                (r.label.ifBlank { "Тренировка" } + " · " +
                    if (r.daysMask == 0b1111111) "каждый день" else dayNames.filterIndexed { i, _ -> r.daysMask and (1 shl i) != 0 }.joinToString(" ")).uppercase(),
                style = MaterialTheme.typography.labelSmall, color = Ambal.Ash,
            )
        }
        Switch(
            r.enabled, onToggle,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Ambal.Graphite, checkedTrackColor = Ambal.Marble,
                uncheckedThumbColor = Ambal.Steel, uncheckedTrackColor = Ambal.Graphite3, uncheckedBorderColor = Ambal.Iron,
            ),
        )
        Box(Modifier.size(36.dp).clickable(onClick = onDelete), contentAlignment = Alignment.Center) {
            androidx.compose.material3.Icon(Icons.Default.Close, null, tint = Ambal.Steel, modifier = Modifier.size(16.dp))
        }
    }
    Box(Modifier.fillMaxWidth().height(1.dp).background(Ambal.Graphite3))
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddReminderSheet(onDismiss: () -> Unit, onAdd: (Int, Int, String, Int) -> Unit) {
    val time = rememberTimePickerState(18, 0, is24Hour = true)
    var label by remember { mutableStateOf("") }
    var mask by remember { mutableIntStateOf(0b1111111) }
    AmbalSheet(onDismiss, "Напоминание") {
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        TimePicker(
            time,
            colors = TimePickerDefaults.colors(
                clockDialColor = Ambal.Graphite3,
                selectorColor = Ambal.Marble,
                timeSelectorSelectedContainerColor = Ambal.Marble,
                timeSelectorSelectedContentColor = Ambal.Graphite,
                clockDialSelectedContentColor = Ambal.Graphite,
            ),
        )
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            dayNames.forEachIndexed { i, d ->
                val on = mask and (1 shl i) != 0
                Box(
                    Modifier.weight(1f).background(if (on) Ambal.Marble else Ambal.Graphite3).border(1.dp, Ambal.Iron)
                        .clickable { mask = mask xor (1 shl i) }.padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center,
                ) { Text(d, style = MaterialTheme.typography.labelMedium, color = if (on) Ambal.Graphite else Ambal.Stone) }
            }
        }
        Spacer(Modifier.height(10.dp))
        AmbalTextField(label, { label = it }, "Подпись", placeholder = "Вечерняя тренировка")
        Spacer(Modifier.height(12.dp))
        AmbalButton("Добавить", { onAdd(time.hour, time.minute, label, mask) }, Modifier.fillMaxWidth(), enabled = mask != 0)
    }
}

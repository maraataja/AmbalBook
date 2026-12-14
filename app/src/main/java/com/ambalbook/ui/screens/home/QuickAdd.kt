package com.ambalbook.ui.screens.home

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.Notes
import androidx.compose.material.icons.filled.DirectionsWalk
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.ListAlt
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Straighten
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ambalbook.service.steps.WalkTracker
import com.ambalbook.ui.components.AmbalButton
import com.ambalbook.ui.components.AmbalSheet
import com.ambalbook.ui.components.AmbalTextField
import com.ambalbook.ui.components.ExercisePickerSheet
import com.ambalbook.ui.components.FoodPickerSheet
import com.ambalbook.ui.components.MeasurePickerSheet
import com.ambalbook.ui.components.pressable
import com.ambalbook.ui.components.staggeredEnter
import com.ambalbook.ui.theme.Ambal
import com.ambalbook.ui.theme.Cut
import com.ambalbook.util.RU

enum class Quick { FOOD, EXERCISE, MEASURE, TEXT, PROGRAM }

/** Действия конструктора. У прогулки нет листа — она сразу запускает шагомер. */
enum class QuickAction(val title: String, val icon: ImageVector, val quick: Quick?) {
    FOOD("Еда", Icons.Default.Restaurant, Quick.FOOD),
    EXERCISE("Упражнение", Icons.Default.FitnessCenter, Quick.EXERCISE),
    WALK("Прогулка", Icons.Default.DirectionsWalk, null),
    MEASURE("Замер", Icons.Default.Straighten, Quick.MEASURE),
    TEXT("Заметка", Icons.AutoMirrored.Filled.Notes, Quick.TEXT),
    PROGRAM("Программа", Icons.Default.ListAlt, Quick.PROGRAM),
}

/** Запуск шагомера с запросом разрешений (распознавание активности и уведомления). */
@Composable
fun rememberWalkStarter(): () -> Unit {
    val context = LocalContext.current
    val permissions = remember {
        buildList {
            add(Manifest.permission.ACTIVITY_RECOGNITION)
            if (Build.VERSION.SDK_INT >= 33) add(Manifest.permission.POST_NOTIFICATIONS)
        }.toTypedArray()
    }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { res ->
        if (res[Manifest.permission.ACTIVITY_RECOGNITION] == true) WalkTracker.start(context)
    }
    return {
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.ACTIVITY_RECOGNITION) == PackageManager.PERMISSION_GRANTED
        if (granted) WalkTracker.start(context) else launcher.launch(permissions)
    }
}

/** Меню щита: выбор, что записать. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun QuickMenuSheet(walkRunning: Boolean, onDismiss: () -> Unit, onPick: (QuickAction) -> Unit) {
    AmbalSheet(onDismiss, "Добавить запись") {
        FlowRow(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            maxItemsInEachRow = 3,
        ) {
            QuickAction.entries.forEachIndexed { i, a ->
                Column(
                    Modifier.weight(1f).staggeredEnter(i, 35)
                        .background(Ambal.Graphite3, Cut.M)
                        .pressable({ onPick(a) }).padding(vertical = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(a.icon, null, tint = Ambal.Bronze, modifier = Modifier.size(26.dp))
                    Spacer(Modifier.height(8.dp))
                    Text(
                        if (a == QuickAction.WALK && walkRunning) "Идёт прогулка" else a.title,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
        }
    }
}

/** Листы быстрой записи — общие для главной и щита в навигации. */
@Composable
fun QuickAddHost(vm: HomeViewModel, sheet: Quick?, onClose: () -> Unit) {
    when (sheet) {
        Quick.FOOD -> {
            val foods by vm.foodList.collectAsStateWithLifecycle()
            FoodPickerSheet(
                foods, vm.aiAvailable, onClose,
                resolve = { vm.resolve(it) },
                onPick = { fd, a, u -> onClose(); vm.addFood(fd, a, u) },
                onConfirmDrafts = { onClose(); vm.addDrafts(it) },
            )
        }
        Quick.EXERCISE -> {
            val list by vm.exerciseList.collectAsStateWithLifecycle()
            ExercisePickerSheet(
                list, onClose, askValues = true,
                lastValues = { vm.lastValues(it) },
                onCreate = { n, k -> vm.createExercise(n, k) },
                onPick = { e, v -> onClose(); vm.addExercise(e, v) },
            )
        }
        Quick.MEASURE -> {
            val parts by vm.parts.collectAsStateWithLifecycle()
            MeasurePickerSheet(
                parts, onClose,
                lastValue = { vm.lastMeasure(it) },
                onCreatePart = { n, u -> vm.createPart(n, u) },
                onAdd = { pp, v -> onClose(); vm.addMeasure(pp, v) },
            )
        }
        Quick.TEXT -> {
            var text by remember { mutableStateOf("") }
            AmbalSheet(onClose, "Заметка") {
                AmbalTextField(text, { text = it }, "Мысли, самочувствие, планы", singleLine = false, minLines = 4)
                Spacer(Modifier.height(12.dp))
                AmbalButton("Сохранить", { vm.addText(text); onClose() }, Modifier.fillMaxWidth(), enabled = text.isNotBlank())
            }
        }
        Quick.PROGRAM -> {
            val programs by vm.programList.collectAsStateWithLifecycle()
            AmbalSheet(onClose, "Программа на сегодня") {
                if (programs.isEmpty()) Text(
                    "Создайте программу в разделе «Библиотека» — и добавляйте её в день одним касанием.",
                    color = Ambal.Ash, style = MaterialTheme.typography.bodyMedium,
                )
                programs.forEachIndexed { i, pr ->
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 4.dp).background(Ambal.Graphite3, Cut.M)
                            .pressable({ vm.applyProgram(pr.id); onClose() }).padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text((i + 1).toString(), style = MaterialTheme.typography.titleMedium, color = Ambal.Bronze, modifier = Modifier.width(36.dp))
                        Text(pr.name, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                        Icon(Icons.AutoMirrored.Filled.ArrowForward, null, tint = Ambal.Bronze)
                    }
                }
            }
        }
        null -> Unit
    }
}

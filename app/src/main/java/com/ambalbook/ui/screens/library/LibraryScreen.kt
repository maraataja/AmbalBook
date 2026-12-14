package com.ambalbook.ui.screens.library

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.ambalbook.ui.components.IconSquare
import com.ambalbook.ui.components.StickyEdge
import com.ambalbook.ui.components.ScreenTop
import com.ambalbook.ui.components.pressable
import com.ambalbook.ui.screens.nutrition.NutritionScreen
import com.ambalbook.ui.screens.workouts.WorkoutsScreen
import com.ambalbook.ui.theme.Ambal

/** «Библиотека» объединяет заготовки: мои тренировки и моё питание. */
@Composable
fun LibraryScreen(
    openExercise: (Long) -> Unit,
    openProgram: (Long) -> Unit,
    openSettings: () -> Unit,
) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var createFood by rememberSaveable { mutableIntStateOf(0) }

    Column(Modifier.fillMaxSize()) {
        ScreenTop("Библиотека") {
            if (tab == 0) IconSquare(Icons.Default.NotificationsActive, openSettings, contentDescription = "Напоминания")
            else IconSquare(Icons.Default.Add, { createFood++ }, filled = true, contentDescription = "Новое блюдо")
        }
        // Переключатель «Тренировки / Питание» с бронзовой планкой
        BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(top = 10.dp)) {
            val w = maxWidth / 2
            val x by animateDpAsState(w * tab, tween(380), label = "seg")
            Column {
                Row(Modifier.fillMaxWidth()) {
                    listOf("Мои тренировки", "Моё питание").forEachIndexed { i, t ->
                        Text(
                            t.uppercase(),
                            style = MaterialTheme.typography.titleMedium,
                            color = if (i == tab) Ambal.Marble else Ambal.Steel,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.weight(1f).pressable({ tab = i }).padding(vertical = 10.dp),
                        )
                    }
                }
                Box(Modifier.fillMaxWidth().height(2.dp).background(Ambal.Graphite3)) {
                    Box(Modifier.offset(x = x).width(w).height(2.dp).background(Ambal.Bronze))
                }
            }
        }
        StickyEdge()
        AnimatedContent(
            targetState = tab,
            transitionSpec = {
                val d = if (targetState > initialState) 1 else -1
                (slideInHorizontally { d * it / 3 } + fadeIn()) togetherWith (slideOutHorizontally { -d * it / 3 } + fadeOut())
            },
            contentAlignment = Alignment.TopCenter,
            label = "arsenal",
        ) { t ->
            if (t == 0) WorkoutsScreen(openExercise, openProgram, openSettings, embedded = true)
            else NutritionScreen(embedded = true, createSignal = createFood)
        }
    }
}

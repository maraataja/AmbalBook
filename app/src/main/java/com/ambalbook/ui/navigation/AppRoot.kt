package com.ambalbook.ui.navigation

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.ambalbook.ui.screens.exercise.ExerciseScreen
import com.ambalbook.ui.screens.home.HomeScreen
import com.ambalbook.ui.screens.journal.JournalScreen
import com.ambalbook.ui.screens.note.NoteScreen
import com.ambalbook.ui.screens.nutrition.NutritionScreen
import com.ambalbook.ui.screens.onboarding.OnboardingScreen
import com.ambalbook.ui.screens.program.ProgramScreen
import com.ambalbook.ui.screens.settings.SettingsScreen
import com.ambalbook.ui.screens.stats.StatsScreen
import com.ambalbook.ui.screens.workouts.WorkoutsScreen
import com.ambalbook.ui.theme.Ambal
import kotlinx.serialization.Serializable
import kotlin.reflect.KClass

@Serializable object OnboardingRoute
@Serializable object ProfileEditRoute
@Serializable object HomeRoute
@Serializable object JournalRoute
@Serializable object StatsRoute
@Serializable object WorkoutsRoute
@Serializable object NutritionRoute
@Serializable object SettingsRoute
@Serializable data class NoteRoute(val day: Long)
@Serializable data class ExerciseRoute(val id: Long)
@Serializable data class ProgramRoute(val id: Long)

private data class Tab(val route: Any, val klass: KClass<*>, val label: String, val icon: ImageVector)

private val tabs = listOf(
    Tab(HomeRoute, HomeRoute::class, "Арена", Icons.Outlined.Home),
    Tab(JournalRoute, JournalRoute::class, "Дневник", Icons.Outlined.MenuBook),
    Tab(StatsRoute, StatsRoute::class, "Анализ", Icons.Outlined.Assessment),
    Tab(WorkoutsRoute, WorkoutsRoute::class, "Тренировки", Icons.Outlined.FitnessCenter),
    Tab(NutritionRoute, NutritionRoute::class, "Питание", Icons.Outlined.Restaurant),
)

@Composable
fun AppRoot(hasProfile: Boolean) {
    val nav = rememberNavController()
    val entry by nav.currentBackStackEntryAsState()
    val dest = entry?.destination
    val selected = tabs.indexOfFirst { t -> dest?.hasRoute(t.klass) == true }

    Box(Modifier.fillMaxSize()) {
    Scaffold(
        containerColor = Ambal.Graphite,
        bottomBar = {
            AnimatedVisibility(
                visible = selected >= 0,
                enter = slideInVertically { it } + fadeIn(),
                exit = slideOutVertically { it } + fadeOut(),
            ) { BottomBar(selected.coerceAtLeast(0)) { i -> nav.switchTab(tabs[i].route) } }
        },
    ) { padding ->
        NavHost(
            navController = nav,
            startDestination = if (hasProfile) HomeRoute else OnboardingRoute,
            modifier = Modifier.padding(bottom = padding.calculateBottomPadding()),
            enterTransition = {
                if (isTabSwitch()) fadeIn(tween(260)) + scaleIn(tween(260), initialScale = 0.98f)
                else slideIntoContainer(AnimatedContentTransitionScope.SlideDirection.Left, tween(380, easing = FastOutSlowInEasing)) + fadeIn(tween(300))
            },
            exitTransition = {
                if (isTabSwitch()) fadeOut(tween(160))
                else slideOutOfContainer(AnimatedContentTransitionScope.SlideDirection.Left, tween(380, easing = FastOutSlowInEasing)) { it / 4 } + fadeOut(tween(300))
            },
            popEnterTransition = {
                slideIntoContainer(AnimatedContentTransitionScope.SlideDirection.Right, tween(380, easing = FastOutSlowInEasing)) { it / 4 } + fadeIn(tween(300))
            },
            popExitTransition = {
                slideOutOfContainer(AnimatedContentTransitionScope.SlideDirection.Right, tween(380, easing = FastOutSlowInEasing)) + fadeOut(tween(300))
            },
        ) {
            composable<OnboardingRoute> {
                OnboardingScreen(editMode = false, onDone = {
                    nav.navigate(HomeRoute) { popUpTo(OnboardingRoute) { inclusive = true } }
                }, onBack = {})
            }
            composable<ProfileEditRoute> {
                OnboardingScreen(editMode = true, onDone = { nav.popBackStack() }, onBack = { nav.popBackStack() })
            }
            composable<HomeRoute> {
                HomeScreen(
                    openNote = { nav.navigate(NoteRoute(it)) },
                    openSettings = { nav.navigate(SettingsRoute) },
                    openStats = { nav.switchTab(StatsRoute) },
                )
            }
            composable<JournalRoute> { JournalScreen(openNote = { nav.navigate(NoteRoute(it)) }) }
            composable<StatsRoute> { StatsScreen(openExercise = { nav.navigate(ExerciseRoute(it)) }) }
            composable<WorkoutsRoute> {
                WorkoutsScreen(
                    openExercise = { nav.navigate(ExerciseRoute(it)) },
                    openProgram = { nav.navigate(ProgramRoute(it)) },
                    openSettings = { nav.navigate(SettingsRoute) },
                )
            }
            composable<NutritionRoute> { NutritionScreen() }
            composable<SettingsRoute> {
                SettingsScreen(onBack = { nav.popBackStack() }, editProfile = { nav.navigate(ProfileEditRoute) })
            }
            composable<NoteRoute> {
                NoteScreen(onBack = { nav.popBackStack() }, openExercise = { nav.navigate(ExerciseRoute(it)) })
            }
            composable<ExerciseRoute> { ExerciseScreen(onBack = { nav.popBackStack() }) }
            composable<ProgramRoute> {
                ProgramScreen(onBack = { nav.popBackStack() }, openExercise = { nav.navigate(ExerciseRoute(it)) })
            }
        }
    }
    // Подложка под статус-бар: прокручиваемый контент не заезжает под часы и иконки.
    Box(
        Modifier.fillMaxWidth().windowInsetsTopHeight(WindowInsets.statusBars)
            .background(Ambal.Graphite.copy(alpha = 0.94f))
    )
    }
}

private fun AnimatedContentTransitionScope<androidx.navigation.NavBackStackEntry>.isTabSwitch(): Boolean {
    val from = initialState.destination
    val to = targetState.destination
    return tabs.any { from.hasRoute(it.klass) } && tabs.any { to.hasRoute(it.klass) }
}

private fun NavHostController.switchTab(route: Any) {
    navigate(route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

@Composable
private fun BottomBar(selected: Int, onSelect: (Int) -> Unit) {
    Column(Modifier.fillMaxWidth().background(Ambal.Obsidian).navigationBarsPadding()) {
        BoxWithConstraints(Modifier.fillMaxWidth().height(2.dp).background(Ambal.Graphite3)) {
            val w = maxWidth / tabs.size
            val x by animateDpAsState(w * selected, tween(420, easing = FastOutSlowInEasing), label = "tabLine")
            Box(Modifier.offset(x = x).width(w).height(2.dp).background(Ambal.Marble))
        }
        Row(Modifier.fillMaxWidth().height(64.dp)) {
            tabs.forEachIndexed { i, t ->
                val active = i == selected
                val lift by animateDpAsState(if (active) (-2).dp else 0.dp, label = "lift")
                Column(
                    Modifier.weight(1f).height(64.dp)
                        .clickable(remember { MutableInteractionSource() }, null) { onSelect(i) },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
                ) {
                    Icon(
                        t.icon, t.label,
                        tint = if (active) Ambal.Marble else Ambal.Steel,
                        modifier = Modifier.size(22.dp).offset(y = lift),
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        t.label.uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (active) Ambal.Marble else Ambal.Steel,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

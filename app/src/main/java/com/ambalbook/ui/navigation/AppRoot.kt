package com.ambalbook.ui.navigation

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CollectionsBookmark
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.ambalbook.ui.components.drawAspis
import com.ambalbook.ui.components.octagon
import com.ambalbook.ui.screens.library.LibraryScreen
import com.ambalbook.ui.screens.exercise.ExerciseScreen
import com.ambalbook.ui.screens.home.HomeScreen
import com.ambalbook.ui.screens.home.HomeViewModel
import com.ambalbook.ui.screens.home.Quick
import com.ambalbook.ui.screens.home.QuickAddHost
import com.ambalbook.ui.screens.home.QuickMenuSheet
import com.ambalbook.ui.screens.home.rememberWalkStarter
import com.ambalbook.ui.screens.journal.JournalScreen
import com.ambalbook.ui.screens.note.NoteScreen
import com.ambalbook.ui.screens.onboarding.OnboardingScreen
import com.ambalbook.ui.screens.program.ProgramScreen
import com.ambalbook.ui.screens.settings.SettingsScreen
import com.ambalbook.ui.screens.stats.StatsScreen
import com.ambalbook.ui.theme.Ambal
import kotlinx.serialization.Serializable
import kotlin.reflect.KClass

@Serializable object OnboardingRoute
@Serializable object ProfileEditRoute
@Serializable object HomeRoute
@Serializable object JournalRoute
@Serializable object StatsRoute
@Serializable object LibraryRoute
@Serializable object SettingsRoute
@Serializable data class NoteRoute(val day: Long)
@Serializable data class ExerciseRoute(val id: Long)
@Serializable data class ProgramRoute(val id: Long)

private data class Tab(val route: Any, val klass: KClass<*>, val label: String, val icon: ImageVector)

// Порядок слотов панели: два таба · щит · два таба.
private val tabs = listOf(
    Tab(HomeRoute, HomeRoute::class, "Главная", Icons.Outlined.Home),
    Tab(JournalRoute, JournalRoute::class, "Дневник", Icons.Outlined.MenuBook),
    Tab(StatsRoute, StatsRoute::class, "Статистика", Icons.Outlined.Insights),
    Tab(LibraryRoute, LibraryRoute::class, "Библиотека", Icons.Outlined.CollectionsBookmark),
)

@Composable
fun AppRoot(hasProfile: Boolean) {
    val nav = rememberNavController()
    val entry by nav.currentBackStackEntryAsState()
    val dest = entry?.destination
    val selected = tabs.indexOfFirst { t -> dest?.hasRoute(t.klass) == true }

    // Быстрая запись по центральной кнопке доступна с любой вкладки.
    val quickVm: HomeViewModel = hiltViewModel()
    val walk by quickVm.walk.collectAsStateWithLifecycle()
    var menu by remember { mutableStateOf(false) }
    var sheet by remember { mutableStateOf<Quick?>(null) }
    val startWalk = rememberWalkStarter()

    Box(Modifier.fillMaxSize().background(Ambal.Graphite)) {
        Scaffold(
            containerColor = Color.Transparent,
            contentColor = Ambal.Marble,
            bottomBar = {
                AnimatedVisibility(
                    visible = selected >= 0,
                    enter = slideInVertically { it } + fadeIn(),
                    exit = slideOutVertically { it } + fadeOut(),
                ) {
                    BottomBar(selected.coerceAtLeast(0), menu, onShield = { menu = true }) { i -> nav.switchTab(tabs[i].route) }
                }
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
                composable<LibraryRoute> {
                    LibraryScreen(
                        openExercise = { nav.navigate(ExerciseRoute(it)) },
                        openProgram = { nav.navigate(ProgramRoute(it)) },
                        openSettings = { nav.navigate(SettingsRoute) },
                    )
                }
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

    if (menu) QuickMenuSheet(walk.running, onDismiss = { menu = false }) { a ->
        menu = false
        when (val q = a.quick) {
            null -> if (!walk.running) startWalk()
            else -> sheet = q
        }
    }
    QuickAddHost(quickVm, sheet) { sheet = null }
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
private fun BottomBar(selected: Int, shieldOpen: Boolean, onShield: () -> Unit, onSelect: (Int) -> Unit) {
    Box(Modifier.fillMaxWidth()) {
        Column(
            Modifier.fillMaxWidth().padding(top = 18.dp)
                .background(Ambal.Obsidian)
                .navigationBarsPadding()
        ) {
            Box(Modifier.fillMaxWidth().height(1.dp).background(Ambal.Graphite3))
            Row(Modifier.fillMaxWidth().height(66.dp)) {
                tabs.forEachIndexed { i, t ->
                    if (i == 2) Spacer(Modifier.weight(1f))
                    TabItem(t, i == selected, Modifier.weight(1f)) { onSelect(i) }
                }
            }
        }
        // гранёный щит по центру — кнопка быстрой записи
        val press by animateFloatAsState(if (shieldOpen) 0.88f else 1f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessLow), label = "press")
        val source = remember { MutableInteractionSource() }
        Column(
            Modifier.align(Alignment.TopCenter).clickable(source, null, onClick = onShield),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Canvas(Modifier.size(60.dp).graphicsLayer { scaleX = press; scaleY = press }) {
                translate(top = 3.dp.toPx()) { drawPath(octagon(center, size.minDimension / 2), Ambal.Ink.copy(alpha = 0.6f)) }
                drawAspis(plus = false, glyph = 0.72f)
            }
            Text(
                "ДОБАВИТЬ", style = MaterialTheme.typography.labelSmall, color = Ambal.Ash,
                modifier = Modifier.offset(y = 3.dp),
            )
        }
    }
}

@Composable
private fun TabItem(t: Tab, active: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val mark by animateFloatAsState(if (active) 1f else 0f, tween(280), label = "mark")
    val tint by animateColorAsState(if (active) Ambal.Marble else Ambal.Steel, label = "tint")
    Column(
        modifier.height(66.dp).clickable(remember { MutableInteractionSource() }, null, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // наклонная бронзовая метка у верхней кромки панели
        Canvas(Modifier.size(width = 26.dp, height = 3.dp).graphicsLayer { alpha = mark; scaleX = mark }) {
            val s = size.height
            drawPath(Path().apply {
                moveTo(s, 0f); lineTo(size.width, 0f); lineTo(size.width - s, size.height); lineTo(0f, size.height); close()
            }, Ambal.Bronze)
        }
        Spacer(Modifier.height(10.dp))
        Icon(t.icon, t.label, tint = tint, modifier = Modifier.size(22.dp))
        Spacer(Modifier.height(5.dp))
        Text(t.label.uppercase(), style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.03.em), color = tint, maxLines = 1)
    }
}

package com.ambalbook.ui.screens.onboarding

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.ambalbook.R
import com.ambalbook.data.db.ProfileEntity
import com.ambalbook.data.repo.ProfileRepository
import com.ambalbook.domain.BodyCalculator
import com.ambalbook.domain.BodyInput
import com.ambalbook.domain.BodyReport
import com.ambalbook.domain.model.ActivityLevel
import com.ambalbook.domain.model.Goal
import com.ambalbook.domain.model.Sex
import com.ambalbook.ui.components.AmbalButton
import com.ambalbook.ui.components.AmbalTextField
import com.ambalbook.ui.components.ButtonKind
import com.ambalbook.ui.components.IconSquare
import com.ambalbook.ui.components.MeanderDivider
import com.ambalbook.ui.components.Plate
import com.ambalbook.ui.components.SectionHeader
import com.ambalbook.ui.components.SelectTag
import com.ambalbook.ui.components.StatCell
import com.ambalbook.ui.components.pressable
import com.ambalbook.ui.components.staggeredEnter
import com.ambalbook.ui.theme.Ambal
import com.ambalbook.ui.theme.Cut
import com.ambalbook.ui.theme.NumberStyle
import com.ambalbook.util.fmt
import com.ambalbook.util.roman
import com.ambalbook.util.toDoubleOrNullLenient
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

data class ProfileForm(
    val name: String = "",
    val goal: Goal? = null,
    val sex: Sex = Sex.MALE,
    val birthYear: String = "",
    val height: String = "",
    val weight: String = "",
    val neck: String = "",
    val waist: String = "",
    val hip: String = "",
    val activity: ActivityLevel = ActivityLevel.MODERATE,
) {
    fun toInput(): BodyInput? {
        val h = height.toDoubleOrNullLenient()?.takeIf { it in 120.0..240.0 } ?: return null
        val w = weight.toDoubleOrNullLenient()?.takeIf { it in 30.0..300.0 } ?: return null
        val by = birthYear.toIntOrNull()?.takeIf { it in 1920..LocalDate.now().year - 10 } ?: return null
        return BodyInput(
            sex = sex, age = LocalDate.now().year - by, heightCm = h, weightKg = w,
            neckCm = neck.toDoubleOrNullLenient(), waistCm = waist.toDoubleOrNullLenient(),
            hipCm = hip.toDoubleOrNullLenient(), activity = activity, goal = goal ?: Goal.MAINTAIN,
        )
    }

    val bodyValid get() = toInput() != null
}

@HiltViewModel
class ProfileViewModel @Inject constructor(private val repo: ProfileRepository) : ViewModel() {
    val form = MutableStateFlow(ProfileForm())

    init {
        viewModelScope.launch {
            repo.get()?.let { p ->
                form.value = ProfileForm(
                    name = p.name, goal = p.goal, sex = p.sex, birthYear = p.birthYear.toString(),
                    height = p.heightCm.fmt(), weight = p.weightKg.fmt(),
                    neck = p.neckCm?.fmt() ?: "", waist = p.waistCm?.fmt() ?: "", hip = p.hipCm?.fmt() ?: "",
                    activity = p.activity,
                )
            }
        }
    }

    fun update(block: ProfileForm.() -> ProfileForm) = form.update(block)

    fun report(): BodyReport? = form.value.toInput()?.let(BodyCalculator::calculate)

    fun save(done: () -> Unit) {
        val f = form.value
        val i = f.toInput() ?: return
        viewModelScope.launch {
            repo.save(
                ProfileEntity(
                    name = f.name.trim(), sex = i.sex, birthYear = f.birthYear.toInt(),
                    heightCm = i.heightCm, weightKg = i.weightKg, neckCm = i.neckCm, waistCm = i.waistCm,
                    hipCm = i.hipCm, activity = i.activity, goal = i.goal,
                )
            )
            done()
        }
    }
}

@Composable
fun OnboardingScreen(
    editMode: Boolean,
    onDone: () -> Unit,
    onBack: () -> Unit,
    vm: ProfileViewModel = hiltViewModel(),
) {
    val form by vm.form.collectAsStateWithLifecycle()
    var step by remember { mutableStateOf(if (editMode) 1 else 0) }
    val steps = 5

    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()) {
        if (step > 0) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                IconSquare(Icons.AutoMirrored.Filled.ArrowBack, {
                    if (step == 1 && editMode) onBack() else step--
                }, size = 36.dp)
                Spacer(Modifier.width(14.dp))
                Text("$step / ${steps - 1}", style = MaterialTheme.typography.titleMedium, color = Ambal.Ash)
                Spacer(Modifier.width(14.dp))
                // ступени прогресса
                Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    repeat(steps - 1) { i ->
                        Box(Modifier.weight(1f).height(3.dp).background(if (i < step) Ambal.Bronze else Ambal.Graphite4))
                    }
                }
            }
        }
        AnimatedContent(
            targetState = step,
            transitionSpec = {
                val dir = if (targetState > initialState) 1 else -1
                (slideInHorizontally(tween(420)) { dir * it / 2 } + fadeIn(tween(420))) togetherWith
                    (slideOutHorizontally(tween(420)) { -dir * it / 2 } + fadeOut(tween(300)))
            },
            modifier = Modifier.weight(1f),
            label = "onboarding",
        ) { s ->
            when (s) {
                0 -> Welcome { step = 1 }
                1 -> GoalStep(form) { vm.update { copy(goal = it) }; step = 2 }
                2 -> BodyStep(form, vm::update) { step = 3 }
                3 -> MeasureStep(form, vm::update) { step = 4 }
                else -> ResultStep(vm.report(), editMode) { vm.save(onDone) }
            }
        }
    }
}

@Composable
private fun Welcome(onStart: () -> Unit) {
    val appear = remember { Animatable(0f) }
    LaunchedEffect(Unit) { appear.animateTo(1f, tween(1400, easing = FastOutSlowInEasing)) }
    Column(
        Modifier.fillMaxSize().padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        // гранёный щит с Λ и название
        com.ambalbook.ui.components.Emblem(
            Modifier.size(112.dp).graphicsLayer {
                alpha = appear.value; rotationZ = (1 - appear.value) * -45f
                scaleX = 0.7f + 0.3f * appear.value; scaleY = scaleX
            }
        )
        Spacer(Modifier.height(28.dp))
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.graphicsLayer { alpha = appear.value; translationY = (1 - appear.value) * 30f },
        ) {
            Row {
                Text("AMBAL", style = MaterialTheme.typography.displayLarge)
                Text("BOOK", style = MaterialTheme.typography.displayLarge, color = Ambal.Bronze)
            }
            Spacer(Modifier.height(8.dp))
            Text("ДНЕВНИК ТРЕНИРОВОК И ПИТАНИЯ", style = MaterialTheme.typography.labelMedium, color = Ambal.Ash)
        }
        Spacer(Modifier.height(24.dp))
        MeanderDivider(Modifier.padding(horizontal = 24.dp))
        Spacer(Modifier.height(24.dp))
        Text(
            "Тренировки, питание и замеры в одном месте.\nРассчитаем состав тела и норму КБЖУ под вашу цель.",
            style = MaterialTheme.typography.bodyLarge, color = Ambal.Stone, textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(40.dp))
        AmbalButton("Начать", onStart, Modifier.fillMaxWidth())
    }
}

@Composable
private fun StepTitle(title: String, text: String) {
    Text(title.uppercase(), style = MaterialTheme.typography.displaySmall)
    Spacer(Modifier.height(6.dp))
    Text(text, style = MaterialTheme.typography.bodyMedium, color = Ambal.Ash)
    Spacer(Modifier.height(24.dp))
}

@Composable
private fun GoalStep(form: ProfileForm, onPick: (Goal) -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp)) {
        StepTitle("Ваша цель", "От цели зависит калорийность, белок и рекомендации по объёму тренировок.")
        Goal.entries.forEachIndexed { i, g ->
            val sel = form.goal == g
            Row(
                Modifier.fillMaxWidth().staggeredEnter(i)
                    .background(if (sel) Ambal.Marble else Ambal.Graphite2, Cut.M)
                    .then(if (sel) Modifier else Modifier)
                    .pressable({ onPick(g) })
                    .padding(20.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text((i + 1).toString(), style = NumberStyle.copy(fontSize = 28.sp, color = if (sel) Ambal.Graphite else Ambal.Bronze), modifier = Modifier.width(48.dp))
                Column {
                    Text(g.title.uppercase(), style = MaterialTheme.typography.titleLarge, color = if (sel) Ambal.Graphite else Ambal.Marble)
                    Text(g.subtitle, style = MaterialTheme.typography.bodyMedium, color = if (sel) Ambal.Graphite3 else Ambal.Ash)
                }
            }
            Spacer(Modifier.height(10.dp))
        }
    }
}

@Composable
private fun BodyStep(form: ProfileForm, update: (ProfileForm.() -> ProfileForm) -> Unit, next: () -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp)) {
        StepTitle("Параметры", "Базовые данные для расчёта обмена веществ.")
        AmbalTextField(form.name, { v -> update { copy(name = v) } }, "Имя (необязательно)")
        Spacer(Modifier.height(16.dp))
        Text("ПОЛ", style = MaterialTheme.typography.labelSmall, color = Ambal.Ash)
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Sex.entries.forEach { s -> SelectTag(s.title, form.sex == s, { update { copy(sex = s) } }, Modifier.weight(1f)) }
        }
        Spacer(Modifier.height(16.dp))
        AmbalTextField(form.birthYear, { v -> update { copy(birthYear = v.filter(Char::isDigit).take(4)) } }, "Год рождения", keyboardType = KeyboardType.Number)
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            AmbalTextField(form.height, { v -> update { copy(height = v) } }, "Рост", Modifier.weight(1f), KeyboardType.Decimal, suffix = "см")
            AmbalTextField(form.weight, { v -> update { copy(weight = v) } }, "Вес", Modifier.weight(1f), KeyboardType.Decimal, suffix = "кг")
        }
        Spacer(Modifier.height(28.dp))
        AmbalButton("Далее", next, Modifier.fillMaxWidth(), enabled = form.bodyValid)
    }
}

@Composable
private fun MeasureStep(form: ProfileForm, update: (ProfileForm.() -> ProfileForm) -> Unit, next: () -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp)) {
        StepTitle(
            "Обхваты и активность",
            "Обхваты шеи и талии" + (if (form.sex == Sex.FEMALE) " и бёдер" else "") +
                " дают точный расчёт жира по формуле ВМС США. Можно пропустить.",
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            AmbalTextField(form.neck, { v -> update { copy(neck = v) } }, "Шея", Modifier.weight(1f), KeyboardType.Decimal, suffix = "см")
            AmbalTextField(form.waist, { v -> update { copy(waist = v) } }, "Талия", Modifier.weight(1f), KeyboardType.Decimal, suffix = "см")
        }
        Spacer(Modifier.height(10.dp))
        AmbalTextField(
            form.hip, { v -> update { copy(hip = v) } }, "Бёдра", keyboardType = KeyboardType.Decimal, suffix = "см",
            supporting = "Шея — под кадыком, талия — на уровне пупка, бёдра — по самой широкой части",
        )
        Spacer(Modifier.height(20.dp))
        SectionHeader("Активность")
        ActivityLevel.entries.forEach { a ->
            val sel = form.activity == a
            Row(
                Modifier.fillMaxWidth().padding(vertical = 3.dp)
                    .background(if (sel) Ambal.Graphite4 else Ambal.Graphite2)
                    .pressable({ update { copy(activity = a) } })
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(10.dp).background(if (sel) Ambal.Bronze else Ambal.Iron))
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(a.title.uppercase(), style = MaterialTheme.typography.titleSmall)
                    Text(a.hint, style = MaterialTheme.typography.bodySmall, color = Ambal.Ash)
                }
                Text("×${a.factor}", style = NumberStyle.copy(color = Ambal.Ash))
            }
        }
        Spacer(Modifier.height(24.dp))
        AmbalButton("Рассчитать", next, Modifier.fillMaxWidth())
    }
}

@Composable
private fun ResultStep(r: BodyReport?, editMode: Boolean, onSave: () -> Unit) {
    if (r == null) {
        Text("Проверьте параметры", Modifier.padding(20.dp)); return
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp)) {
        StepTitle("Ваши показатели", "Расчёт обновится автоматически, когда вы запишете новые замеры веса или обхватов.")
        Plate(Modifier.staggeredEnter(0), marks = true) {
            Text("СОСТАВ ТЕЛА", style = MaterialTheme.typography.labelSmall, color = Ambal.Ash)
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                StatCell("жир", r.bodyFatPct.fmt(), "%", size = 34.sp)
                StatCell("мышцы", r.musclePct.fmt(), "%", size = 34.sp)
                StatCell("имт", r.bmi.fmt(), size = 34.sp)
            }
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                StatCell("жировая масса", r.fatMassKg.fmt(), "кг", size = 20.sp)
                StatCell("безжировая", r.leanMassKg.fmt(), "кг", size = 20.sp)
                StatCell("скелетные мышцы", r.skeletalMuscleKg.fmt(), "кг", size = 20.sp)
            }
            Spacer(Modifier.height(10.dp))
            Text("Метод: ${r.fatMethod.title}. ${r.fatMethod.description}", style = MaterialTheme.typography.bodySmall, color = Ambal.Ash)
        }
        Spacer(Modifier.height(12.dp))
        Plate(Modifier.staggeredEnter(1), marks = true) {
            Text("ЭНЕРГИЯ", style = MaterialTheme.typography.labelSmall, color = Ambal.Ash)
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                StatCell("основной обмен", r.bmr.toString(), "ккал", size = 22.sp)
                StatCell("расход в день", r.tdee.toString(), "ккал", size = 22.sp)
            }
            Spacer(Modifier.height(6.dp))
            Text("Основной обмен — ${r.bmrMethod}.", style = MaterialTheme.typography.bodySmall, color = Ambal.Ash)
        }
        Spacer(Modifier.height(12.dp))
        Plate(Modifier.staggeredEnter(2), background = Ambal.Red, border = Ambal.RedLight, marks = true) {
            Text("ВАША НОРМА", style = MaterialTheme.typography.labelSmall, color = Ambal.BronzeLight)
            Row(verticalAlignment = Alignment.Bottom) {
                Text(r.targetKcal.toString(), style = NumberStyle.copy(fontSize = 64.sp, color = Ambal.White, lineHeight = 64.sp))
                Spacer(Modifier.width(6.dp))
                Text("ККАЛ", style = MaterialTheme.typography.titleMedium, color = Ambal.Marble, modifier = Modifier.padding(bottom = 10.dp))
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                listOf("Белки" to r.proteinG, "Жиры" to r.fatG, "Углеводы" to r.carbsG).forEach { (l, v) ->
                    Column {
                        Text(l.uppercase(), style = MaterialTheme.typography.labelSmall, color = Ambal.BronzeLight)
                        Text("$v г", style = NumberStyle.copy(fontSize = 24.sp, color = Ambal.White))
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        r.notes.forEachIndexed { i, n ->
            Row(Modifier.staggeredEnter(3 + i).padding(vertical = 4.dp)) {
                Text("—", color = Ambal.Steel)
                Spacer(Modifier.width(8.dp))
                Text(n, style = MaterialTheme.typography.bodyMedium, color = Ambal.Stone)
            }
        }
        Spacer(Modifier.height(24.dp))
        AmbalButton(if (editMode) "Сохранить" else "Готово", onSave, Modifier.fillMaxWidth())
    }
}

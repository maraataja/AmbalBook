package com.ambalbook.ui.screens.nutrition

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.ambalbook.data.db.FoodEntity
import com.ambalbook.data.repo.FoodRepository
import com.ambalbook.data.repo.per100
import com.ambalbook.domain.model.FoodCategory
import com.ambalbook.domain.model.FoodSource
import com.ambalbook.domain.model.FoodUnit
import com.ambalbook.ui.components.AmbalButton
import com.ambalbook.ui.components.AmbalSheet
import com.ambalbook.ui.components.AmbalTextField
import com.ambalbook.ui.components.Badge
import com.ambalbook.ui.components.ButtonKind
import com.ambalbook.ui.components.EmptyState
import com.ambalbook.ui.components.IconSquare
import com.ambalbook.ui.components.ScreenTop
import com.ambalbook.ui.components.SearchField
import com.ambalbook.ui.components.SelectTag
import com.ambalbook.ui.components.UnitToggle
import com.ambalbook.ui.components.staggeredEnter
import com.ambalbook.ui.theme.Ambal
import com.ambalbook.ui.theme.NumberStyle
import com.ambalbook.util.fmt
import com.ambalbook.util.normalizeKey
import com.ambalbook.util.toDoubleOrNullLenient
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class NutritionViewModel @Inject constructor(private val repo: FoodRepository) : ViewModel() {
    val foods = repo.all.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val aiAvailable get() = repo.aiAvailable

    suspend fun lookup(name: String): FoodEntity? = repo.lookup(listOf(name)).firstOrNull()?.takeIf { it.kcal100 > 0 }
    fun save(f: FoodEntity) = viewModelScope.launch { repo.save(f) }
    fun delete(f: FoodEntity, done: (Boolean) -> Unit) = viewModelScope.launch { done(repo.delete(f)) }
    fun toggleFavorite(f: FoodEntity) = viewModelScope.launch { repo.save(f.copy(isFavorite = !f.isFavorite)) }
}

@Composable
fun NutritionScreen(
    embedded: Boolean = false,
    createSignal: Int = 0,
    vm: NutritionViewModel = hiltViewModel(),
) {
    val foods by vm.foods.collectAsStateWithLifecycle()
    val context = androidx.compose.ui.platform.LocalContext.current
    var category by remember { mutableStateOf<FoodCategory?>(null) }
    var onlyMine by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var editing by remember { mutableStateOf<FoodEntity?>(null) }
    var creating by remember { mutableStateOf(false) }
    androidx.compose.runtime.LaunchedEffect(createSignal) { if (createSignal > 0) creating = true }

    val filtered = remember(foods, category, onlyMine, query) {
        val q = normalizeKey(query)
        foods.filter { (category == null || it.category == category) && (!onlyMine || it.isFavorite) && (q.isEmpty() || q in it.nameKey) }
    }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
        if (!embedded) item {
            ScreenTop("Моё питание") {
                IconSquare(Icons.Default.Add, { creating = true }, filled = true)
            }
        }
        item {
            Column(Modifier.padding(horizontal = 20.dp).padding(top = 16.dp, bottom = 10.dp)) {
                Text(
                    "Отметьте звездой то, что едите чаще всего — эти блюда будут первыми в списке при записи.",
                    style = MaterialTheme.typography.bodySmall, color = Ambal.Ash,
                )
                Spacer(Modifier.height(10.dp))
                SearchField(query, { query = it }, "Поиск")
                Spacer(Modifier.height(10.dp))
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    SelectTag("★ Моё", onlyMine, { onlyMine = !onlyMine })
                    SelectTag("Всё", category == null, { category = null })
                    FoodCategory.entries.forEach { c -> SelectTag(c.title, category == c, { category = c }) }
                }
            }
        }
        if (filtered.isEmpty()) item {
            EmptyState(
                "Список пуст",
                "Добавьте блюда, сладости и напитки. Для чая и кофе укажите сахар — калории посчитаются сами.",
            ) { AmbalButton("Добавить", { creating = true }, icon = Icons.Default.Add) }
        }
        itemsIndexed(filtered, key = { _, f -> f.id }) { i, f ->
            val p = f.per100()
            Row(
                Modifier.padding(horizontal = 20.dp).fillMaxWidth().staggeredEnter(i.coerceAtMost(10), 30).animateItem()
                    .clickable { editing = f }.padding(vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(f.name, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f, fill = false))
                        if (f.sugarTsp != null && f.sugarTsp > 0) {
                            Spacer(Modifier.width(6.dp)); Badge("сахар ${f.sugarTsp.fmt()} ч.л.")
                        }
                    }
                    Text(
                        "${f.category.title} · Б ${p.protein.fmt()} Ж ${p.fat.fmt()} У ${p.carbs.fmt()}" +
                            (f.pieceGrams?.let { " · порция ${it.fmt()} г" } ?: ""),
                        style = MaterialTheme.typography.bodySmall, color = Ambal.Ash,
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(p.kcal.fmt(0), style = NumberStyle.copy(fontSize = 18.sp, color = Ambal.Marble))
                    Text("ККАЛ/100", style = MaterialTheme.typography.labelSmall, color = Ambal.Steel)
                }
                Box(Modifier.size(40.dp).clickable { vm.toggleFavorite(f) }, contentAlignment = Alignment.Center) {
                    Icon(if (f.isFavorite) Icons.Default.Star else Icons.Default.StarBorder, null, tint = if (f.isFavorite) Ambal.Bronze else Ambal.Steel)
                }
            }
            Box(Modifier.padding(horizontal = 20.dp).fillMaxWidth().height(1.dp).background(Ambal.Graphite3))
        }
    }

    if (creating || editing != null) FoodEditSheet(
        initial = editing,
        aiAvailable = vm.aiAvailable,
        lookup = { vm.lookup(it) },
        onDismiss = { creating = false; editing = null },
        onDelete = editing?.let { f ->
            {
                vm.delete(f) { ok ->
                    if (!ok) android.widget.Toast.makeText(context, "Блюдо есть в записях — убрано из «Моего питания»", android.widget.Toast.LENGTH_LONG).show()
                }
                editing = null
            }
        },
        onSave = { vm.save(it); creating = false; editing = null },
    )
}

@Composable
private fun FoodEditSheet(
    initial: FoodEntity?,
    aiAvailable: Boolean,
    lookup: suspend (String) -> FoodEntity?,
    onDismiss: () -> Unit,
    onDelete: (() -> Unit)?,
    onSave: (FoodEntity) -> Unit,
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var category by remember { mutableStateOf(initial?.category ?: FoodCategory.DISH) }
    var kcal by remember { mutableStateOf(initial?.kcal100?.fmt() ?: "") }
    var p by remember { mutableStateOf(initial?.protein100?.fmt() ?: "") }
    var f by remember { mutableStateOf(initial?.fat100?.fmt() ?: "") }
    var c by remember { mutableStateOf(initial?.carbs100?.fmt() ?: "") }
    var piece by remember { mutableStateOf(initial?.pieceGrams?.fmt() ?: "") }
    var unit by remember { mutableStateOf(initial?.defaultUnit ?: FoodUnit.GRAM) }
    var sugar by remember { mutableStateOf(initial?.sugarTsp?.fmt() ?: "") }
    var source by remember { mutableStateOf(initial?.source ?: FoodSource.MANUAL) }
    var busy by remember { mutableStateOf(false) }
    var info by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    AmbalSheet(onDismiss, if (initial == null) "Новое блюдо" else "Блюдо") {
        Column(Modifier.heightIn(max = 560.dp).verticalScroll(rememberScrollState())) {
            AmbalTextField(name, { name = it }, "Название", placeholder = "Кофе с молоком, конфета «Отломи»…")
            Spacer(Modifier.height(10.dp))
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FoodCategory.entries.forEach { cat ->
                    SelectTag(cat.title, category == cat, {
                        category = cat
                        if (cat == FoodCategory.DRINK) { unit = FoodUnit.PIECE; if (piece.isBlank()) piece = "250" }
                        if (cat == FoodCategory.SWEET && unit == FoodUnit.GRAM) unit = FoodUnit.PIECE
                    })
                }
            }
            Spacer(Modifier.height(10.dp))
            AmbalButton(
                if (busy) "Ищем КБЖУ…" else "Найти КБЖУ — OpenFoodFacts + ИИ",
                {
                    busy = true; info = null
                    scope.launch {
                        val r = runCatching { lookup(name) }.getOrNull()
                        if (r != null) {
                            kcal = r.kcal100.fmt(); p = r.protein100.fmt(); f = r.fat100.fmt(); c = r.carbs100.fmt()
                            r.pieceGrams?.let { piece = it.fmt() }
                            source = r.source
                            info = "Источник: ${r.source.title}. Проверьте и при необходимости исправьте."
                        } else info = "Не нашли — заполните вручную."
                        busy = false
                    }
                },
                Modifier.fillMaxWidth(), icon = Icons.Default.AutoAwesome, kind = ButtonKind.Outline,
                enabled = name.isNotBlank() && !busy,
            )
            if (busy) LinearProgressIndicator(Modifier.fillMaxWidth().height(2.dp), color = Ambal.Bronze, trackColor = Ambal.Graphite4)
            info?.let { Text(it, color = Ambal.Ash, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 4.dp)) }
            if (!aiAvailable) Text("Ключ GROQ_KEY не задан — поиск только по OpenFoodFacts.", color = Ambal.Steel, style = MaterialTheme.typography.bodySmall)
            Spacer(Modifier.height(12.dp))
            Text(if (category == FoodCategory.DRINK) "НА 100 МЛ (БЕЗ САХАРА)" else "НА 100 Г", style = MaterialTheme.typography.labelSmall, color = Ambal.Ash)
            Spacer(Modifier.height(6.dp))
            AmbalTextField(kcal, { kcal = it; source = FoodSource.MANUAL }, "Ккал", keyboardType = KeyboardType.Decimal)
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AmbalTextField(p, { p = it; source = FoodSource.MANUAL }, "Белки", Modifier.weight(1f), KeyboardType.Decimal)
                AmbalTextField(f, { f = it; source = FoodSource.MANUAL }, "Жиры", Modifier.weight(1f), KeyboardType.Decimal)
                AmbalTextField(c, { c = it; source = FoodSource.MANUAL }, "Углев.", Modifier.weight(1f), KeyboardType.Decimal)
            }
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                AmbalTextField(
                    piece, { piece = it },
                    if (category == FoodCategory.DRINK) "Объём чашки" else "Вес 1 шт / порции",
                    Modifier.weight(1f), KeyboardType.Decimal, suffix = if (category == FoodCategory.DRINK) "мл" else "г",
                )
                Spacer(Modifier.width(8.dp))
                UnitToggle(unit, { unit = it })
            }
            if (category == FoodCategory.DRINK) {
                Spacer(Modifier.height(10.dp))
                AmbalTextField(
                    sugar, { sugar = it }, "Сахар на чашку", keyboardType = KeyboardType.Decimal, suffix = "ч.л.",
                    supporting = "1 ч.л. ≈ 5 г сахара ≈ 20 ккал — добавится к калорийности автоматически",
                )
            }
            Spacer(Modifier.height(16.dp))
            AmbalButton("Сохранить", {
                onSave(
                    (initial ?: FoodEntity(name = name, nameKey = normalizeKey(name), kcal100 = 0.0, protein100 = 0.0, fat100 = 0.0, carbs100 = 0.0)).copy(
                        name = name,
                        kcal100 = kcal.toDoubleOrNullLenient() ?: 0.0,
                        protein100 = p.toDoubleOrNullLenient() ?: 0.0,
                        fat100 = f.toDoubleOrNullLenient() ?: 0.0,
                        carbs100 = c.toDoubleOrNullLenient() ?: 0.0,
                        pieceGrams = piece.toDoubleOrNullLenient(),
                        defaultUnit = unit,
                        category = category,
                        sugarTsp = sugar.toDoubleOrNullLenient()?.takeIf { category == FoodCategory.DRINK },
                        source = source,
                        note = null,
                        isFavorite = initial?.isFavorite ?: true,
                    )
                )
            }, Modifier.fillMaxWidth(), enabled = name.isNotBlank() && kcal.toDoubleOrNullLenient() != null)
            if (onDelete != null) {
                Spacer(Modifier.height(8.dp))
                AmbalButton("Удалить", onDelete, Modifier.fillMaxWidth(), kind = ButtonKind.Ghost)
            }
        }
    }
}

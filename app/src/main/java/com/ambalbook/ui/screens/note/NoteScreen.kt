package com.ambalbook.ui.screens.note

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material.icons.automirrored.filled.Notes
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.DirectionsWalk
import androidx.compose.material.icons.filled.DragIndicator
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Straighten
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.Title
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ambalbook.domain.model.BlockData
import com.ambalbook.domain.model.BlockType
import com.ambalbook.ui.components.AmbalButton
import com.ambalbook.ui.components.AmbalSheet
import com.ambalbook.ui.components.ButtonKind
import com.ambalbook.ui.components.CellField
import com.ambalbook.ui.components.EmptyState
import com.ambalbook.ui.components.IconSquare
import com.ambalbook.ui.components.MeanderDivider
import com.ambalbook.ui.components.NormBar
import com.ambalbook.ui.components.pressable
import com.ambalbook.ui.components.staggeredEnter
import com.ambalbook.ui.theme.Ambal
import com.ambalbook.ui.theme.NumberStyle
import com.ambalbook.util.fmt
import com.ambalbook.util.roman
import com.ambalbook.util.toDate
import com.ambalbook.util.weekday
import com.ambalbook.util.RU
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState
import java.time.format.DateTimeFormatter

fun BlockType.icon(): ImageVector = when (this) {
    BlockType.TEXT -> Icons.AutoMirrored.Filled.Notes
    BlockType.HEADING -> Icons.Default.Title
    BlockType.PHOTOS -> Icons.Default.PhotoLibrary
    BlockType.TABLE -> Icons.Default.TableChart
    BlockType.CHECKLIST -> Icons.Default.CheckBox
    BlockType.BULLETS -> Icons.AutoMirrored.Filled.FormatListBulleted
    BlockType.EXERCISE -> Icons.Default.FitnessCenter
    BlockType.MEASURE -> Icons.Default.Straighten
    BlockType.FOOD -> Icons.Default.Restaurant
    BlockType.STEPS -> Icons.Default.DirectionsWalk
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun NoteScreen(
    onBack: () -> Unit,
    openExercise: (Long) -> Unit,
    vm: NoteViewModel = hiltViewModel(),
) {
    val blocks by vm.blocks.collectAsStateWithLifecycle()
    val note by vm.note.collectAsStateWithLifecycle()
    var showAdd by remember { mutableStateOf(false) }

    // Локальная копия для плавного перетаскивания; в БД пишем по окончании жеста.
    var local by remember { mutableStateOf(blocks) }
    var dragging by remember { mutableStateOf(false) }
    LaunchedEffect(blocks) { if (!dragging) local = blocks }

    val listState = rememberLazyListState()
    val reorderState = rememberReorderableLazyListState(listState) { from, to ->
        val fromIdx = local.indexOfFirst { it.entity.id == from.key }
        val toIdx = local.indexOfFirst { it.entity.id == to.key }
        if (fromIdx >= 0 && toIdx >= 0) local = local.toMutableList().apply { add(toIdx, removeAt(fromIdx)) }
    }

    Box(Modifier.fillMaxSize().background(Ambal.Graphite)) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize().imePadding(),
            contentPadding = PaddingValues(bottom = 120.dp),
        ) {
            item(key = "header") { NoteHeader(vm, note?.title.orEmpty(), onBack) }
            if (local.isEmpty()) item(key = "empty") {
                EmptyState(
                    "Чистый свиток",
                    "Добавьте текст, фото, таблицу — или специальные блоки: упражнения, еду, замеры.",
                )
            }
            items(local, key = { it.entity.id }) { block ->
                ReorderableItem(reorderState, key = block.entity.id) { isDragging ->
                    val elevation by animateDpAsState(if (isDragging) 16.dp else 0.dp, label = "drag")
                    val index = local.indexOf(block)
                    BlockFrame(
                        index = index,
                        block = block,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp).shadow(elevation),
                        handle = Modifier.draggableHandle(
                            onDragStarted = { dragging = true },
                            onDragStopped = {
                                dragging = false
                                vm.reorder(local.map { it.entity })
                            },
                        ),
                        onDelete = { vm.deleteBlock(block.entity) },
                    ) {
                        BlockContent(block, vm, openExercise)
                    }
                }
            }
            item(key = "add") {
                Box(Modifier.fillMaxWidth().padding(16.dp)) {
                    AmbalButton("Добавить блок", { showAdd = true }, Modifier.fillMaxWidth(), icon = Icons.Default.Add, kind = ButtonKind.Outline)
                }
            }
        }
    }

    if (showAdd) AddBlockSheet(onDismiss = { showAdd = false }) { type ->
        showAdd = false
        vm.addBlock(type)
    }
}

@Composable
private fun NoteHeader(vm: NoteViewModel, title: String, onBack: () -> Unit) {
    val date = vm.day.toDate()
    val food by vm.dayFood.collectAsStateWithLifecycle()
    val target by vm.target.collectAsStateWithLifecycle()
    val ex by vm.dayExercises.collectAsStateWithLifecycle()
    val steps by vm.daySteps.collectAsStateWithLifecycle()
    var titleText by remember(title) { mutableStateOf(title) }

    Column(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 20.dp).padding(top = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconSquare(Icons.AutoMirrored.Filled.ArrowBack, onBack, size = 36.dp)
            Spacer(Modifier.weight(1f))
            Text("ANNO ${roman(date.year)}", style = MaterialTheme.typography.labelMedium, color = Ambal.Steel)
        }
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Text(roman(date.dayOfMonth), style = MaterialTheme.typography.displayLarge)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.padding(bottom = 8.dp)) {
                Text(date.format(DateTimeFormatter.ofPattern("MMMM", RU)).uppercase(RU), style = MaterialTheme.typography.titleMedium)
                Text(date.weekday().uppercase(RU), style = MaterialTheme.typography.labelMedium, color = Ambal.Ash)
            }
        }
        CellField(
            titleText,
            { titleText = it; vm.setTitle(it) },
            Modifier.fillMaxWidth(),
            numeric = false,
            placeholder = "Название дня — например, «День ног»",
            align = TextAlign.Start,
            style = MaterialTheme.typography.headlineSmall,
            fontSize = 20.sp,
        )
        Spacer(Modifier.height(8.dp))
        MeanderDivider()
        Spacer(Modifier.height(12.dp))
        // Сводка дня
        val kcal = food.sumOf { it.log.kcal }
        val protein = food.sumOf { it.log.protein }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Summary("ккал", kcal.fmt(0), target?.let { "/ ${it.kcal}" })
            Summary("белок", protein.fmt(0), target?.let { "/ ${it.protein} г" })
            Summary("упражн.", ex.size.toString(), null)
            Summary("шаги", steps.sumOf { it.steps }.toString(), null)
        }
        target?.let {
            Spacer(Modifier.height(8.dp))
            NormBar((kcal / it.kcal).toFloat())
        }
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun Summary(label: String, value: String, suffix: String?) {
    Column {
        Text(label.uppercase(), style = MaterialTheme.typography.labelSmall, color = Ambal.Ash)
        Row(verticalAlignment = Alignment.Bottom) {
            Text(value, style = NumberStyle.copy(fontSize = 22.sp, color = Ambal.Marble))
            if (suffix != null) Text(" $suffix", style = NumberStyle.copy(fontSize = 12.sp, color = Ambal.Steel), modifier = Modifier.padding(bottom = 3.dp))
        }
    }
}

@Composable
private fun BlockFrame(
    index: Int,
    block: BlockUi,
    modifier: Modifier,
    handle: Modifier,
    onDelete: () -> Unit,
    content: @Composable () -> Unit,
) {
    var menu by remember { mutableStateOf(false) }
    val special = block.entity.type in setOf(BlockType.EXERCISE, BlockType.FOOD, BlockType.MEASURE, BlockType.STEPS)
    Column(
        modifier.fillMaxWidth()
            .background(Ambal.Graphite2)
            .border(1.dp, if (special) Ambal.Iron else Ambal.Graphite4)
            .animateContentSize()
    ) {
        Row(
            Modifier.fillMaxWidth().background(if (special) Ambal.Graphite3 else Ambal.Graphite2).padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(roman(index + 1), style = MaterialTheme.typography.labelMedium, color = Ambal.Steel, modifier = Modifier.width(30.dp))
            Icon(block.entity.type.icon(), null, tint = Ambal.Ash, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(8.dp))
            Text(block.entity.type.title.uppercase(), style = MaterialTheme.typography.labelSmall, color = Ambal.Ash, modifier = Modifier.weight(1f))
            Box(handle.size(36.dp), contentAlignment = Alignment.Center) {
                Icon(Icons.Default.DragIndicator, "Перетащить", tint = Ambal.Steel, modifier = Modifier.size(18.dp))
            }
            Box {
                Box(Modifier.size(36.dp).pressable({ menu = true }), contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.MoreVert, null, tint = Ambal.Steel, modifier = Modifier.size(18.dp))
                }
                DropdownMenu(menu, { menu = false }, containerColor = Ambal.Graphite3) {
                    DropdownMenuItem(text = { Text("Удалить блок") }, onClick = { menu = false; onDelete() })
                }
            }
        }
        content()
    }
}

@Composable
private fun BlockContent(block: BlockUi, vm: NoteViewModel, openExercise: (Long) -> Unit) {
    val id = block.entity.id
    when (val d = block.data) {
        is BlockData.Text -> TextBlock(id, d) { vm.updateBlock(id, it) }
        is BlockData.Heading -> HeadingBlock(d) { vm.updateBlock(id, it) }
        is BlockData.Photos -> PhotosBlock(d, onAdd = { vm.addPhotos(id, d, it) }) { vm.updateBlock(id, it) }
        is BlockData.Table -> TableBlock(d) { vm.updateBlock(id, it) }
        is BlockData.Checklist -> ChecklistBlock(d) { vm.updateBlock(id, it) }
        is BlockData.Bullets -> BulletsBlock(d) { vm.updateBlock(id, it) }
        is BlockData.Exercise -> ExerciseBlock(id, d, vm, openExercise)
        is BlockData.Food -> FoodBlock(id, d, vm)
        is BlockData.Measure -> MeasureBlock(id, d, vm)
        is BlockData.Steps -> StepsBlock(id, vm)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddBlockSheet(onDismiss: () -> Unit, onPick: (BlockType) -> Unit) {
    AmbalSheet(onDismiss, "Новый блок") {
        val groups = listOf(
            "Записи" to listOf(BlockType.TEXT, BlockType.HEADING, BlockType.PHOTOS, BlockType.TABLE, BlockType.CHECKLIST, BlockType.BULLETS),
            "Арена" to listOf(BlockType.EXERCISE, BlockType.FOOD, BlockType.MEASURE),
        )
        var i = 0
        groups.forEach { (title, types) ->
            Text(title.uppercase(), style = MaterialTheme.typography.labelSmall, color = Ambal.Ash)
            Spacer(Modifier.height(8.dp))
            FlowRow(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                maxItemsInEachRow = 3,
            ) {
                types.forEach { t ->
                    Column(
                        Modifier.weight(1f).staggeredEnter(i++, 30)
                            .background(Ambal.Graphite3).border(1.dp, Ambal.Graphite4)
                            .pressable({ onPick(t) }).padding(vertical = 16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Icon(t.icon(), null, tint = Ambal.Marble, modifier = Modifier.size(22.dp))
                        Spacer(Modifier.height(6.dp))
                        Text(t.title.uppercase(), style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

package com.ambalbook.ui.screens.note

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FormatBold
import androidx.compose.material.icons.filled.FormatItalic
import androidx.compose.material.icons.filled.FormatListNumbered
import androidx.compose.material.icons.filled.FormatStrikethrough
import androidx.compose.material.icons.filled.FormatUnderlined
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil3.compose.AsyncImage
import com.ambalbook.domain.model.BlockData
import com.ambalbook.domain.model.CheckItem
import com.ambalbook.ui.components.CellField
import com.ambalbook.ui.components.SelectTag
import com.ambalbook.ui.components.pressable
import com.ambalbook.ui.theme.Ambal
import com.ambalbook.ui.theme.Cut
import com.ambalbook.ui.theme.Display
import com.ambalbook.util.roman
import com.mohamedrejeb.richeditor.model.rememberRichTextState
import com.mohamedrejeb.richeditor.ui.BasicRichTextEditor
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import java.io.File

// ── Текст с форматированием ───────────────────────────────────────────────

@OptIn(FlowPreview::class)
@Composable
fun TextBlock(id: Long, data: BlockData.Text, onChange: (BlockData) -> Unit) {
    val state = rememberRichTextState()
    val save by rememberUpdatedState(onChange)
    LaunchedEffect(id) {
        if (data.html.isNotBlank()) state.setHtml(data.html)
        snapshotFlow { state.annotatedString }
            .drop(1)
            .debounce(500)
            .distinctUntilChanged()
            .collect { save(BlockData.Text(state.toHtml())) }
    }
    Column {
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            val span = state.currentSpanStyle
            FormatButton(Icons.Default.FormatBold, span.fontWeight == FontWeight.Bold) {
                state.toggleSpanStyle(SpanStyle(fontWeight = FontWeight.Bold))
            }
            FormatButton(Icons.Default.FormatItalic, span.fontStyle == FontStyle.Italic) {
                state.toggleSpanStyle(SpanStyle(fontStyle = FontStyle.Italic))
            }
            FormatButton(Icons.Default.FormatUnderlined, span.textDecoration?.contains(TextDecoration.Underline) == true) {
                state.toggleSpanStyle(SpanStyle(textDecoration = TextDecoration.Underline))
            }
            FormatButton(Icons.Default.FormatStrikethrough, span.textDecoration?.contains(TextDecoration.LineThrough) == true) {
                state.toggleSpanStyle(SpanStyle(textDecoration = TextDecoration.LineThrough))
            }
            Box(Modifier.width(1.dp).height(32.dp).background(Ambal.Graphite4))
            FormatButton(Icons.AutoMirrored.Filled.FormatListBulleted, state.isUnorderedList) { state.toggleUnorderedList() }
            FormatButton(Icons.Default.FormatListNumbered, state.isOrderedList) { state.toggleOrderedList() }
            FormatButton(null, span.fontSize == 22.sp, label = "Aa") {
                state.toggleSpanStyle(SpanStyle(fontSize = 22.sp, fontFamily = Display))
            }
        }
        BasicRichTextEditor(
            state = state,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = Ambal.Marble),
            cursorBrush = SolidColor(Ambal.Bronze),
            decorationBox = { inner ->
                Box {
                    if (state.annotatedString.text.isEmpty()) Text("Пишите…", color = Ambal.Steel, style = MaterialTheme.typography.bodyLarge)
                    inner()
                }
            },
        )
    }
}

@Composable
private fun FormatButton(icon: ImageVector?, active: Boolean, label: String? = null, onClick: () -> Unit) {
    val bg by animateColorAsState(if (active) Ambal.Bronze else Color.Transparent, label = "fmt")
    Box(
        Modifier.size(34.dp).background(bg).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        val tint = if (active) Ambal.Graphite else Ambal.Stone
        if (icon != null) Icon(icon, null, tint = tint, modifier = Modifier.size(18.dp))
        else Text(label.orEmpty(), color = tint, style = MaterialTheme.typography.labelLarge)
    }
}

// ── Заголовок ─────────────────────────────────────────────────────────────

@Composable
fun HeadingBlock(data: BlockData.Heading, onChange: (BlockData) -> Unit) {
    var text by remember { mutableStateOf(data.text) }
    val size = when (data.level) { 1 -> 32.sp; 2 -> 26.sp; else -> 21.sp }
    Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
        BasicTextField(
            text,
            { text = it; onChange(data.copy(text = it)) },
            textStyle = MaterialTheme.typography.titleLarge.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Bold, fontSize = size, color = Ambal.Marble, lineHeight = size * 1.15f),
            cursorBrush = SolidColor(Ambal.Marble),
            modifier = Modifier.fillMaxWidth(),
            decorationBox = { inner ->
                Box {
                    if (text.isEmpty()) Text("Заголовок", style = MaterialTheme.typography.titleLarge.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Bold, fontSize = size), color = Ambal.Steel)
                    inner()
                }
            },
        )
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            (1..3).forEach { l -> SelectTag("H$l", data.level == l, { onChange(data.copy(text = text, level = l)) }) }
        }
    }
}

// ── Фото ──────────────────────────────────────────────────────────────────

@Composable
fun PhotosBlock(data: BlockData.Photos, onAdd: (List<Uri>) -> Unit, onChange: (BlockData) -> Unit) {
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(10)) { uris ->
        if (uris.isNotEmpty()) onAdd(uris)
    }
    var open by remember { mutableStateOf<String?>(null) }
    var caption by remember { mutableStateOf(data.caption) }
    Column(Modifier.padding(vertical = 10.dp)) {
        LazyRow(
            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(data.paths, key = { it }) { path ->
                Box(Modifier.size(140.dp).animateItem()) {
                    AsyncImage(
                        model = File(path), contentDescription = null, contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize().clickable { open = path },
                    )
                    Box(
                        Modifier.align(Alignment.TopEnd).size(26.dp).background(Ambal.Graphite.copy(alpha = 0.8f))
                            .clickable {
                                runCatching { File(path).delete() }
                                onChange(data.copy(paths = data.paths - path, caption = caption))
                            },
                        contentAlignment = Alignment.Center,
                    ) { Icon(Icons.Default.Close, null, tint = Ambal.Marble, modifier = Modifier.size(14.dp)) }
                }
            }
            item {
                Column(
                    Modifier.size(140.dp).background(Ambal.Graphite3, Cut.M).pressable({
                        picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    }),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Icon(Icons.Default.AddPhotoAlternate, null, tint = Ambal.Stone)
                    Spacer(Modifier.height(6.dp))
                    Text("ФОТО", style = MaterialTheme.typography.labelSmall, color = Ambal.Ash)
                }
            }
        }
        CellField(
            caption, { caption = it; onChange(data.copy(caption = it)) },
            Modifier.fillMaxWidth().padding(horizontal = 12.dp), numeric = false,
            placeholder = "Подпись — например, «форма на 14-й неделе»", align = TextAlign.Start,
        )
    }
    open?.let { path ->
        Dialog({ open = null }, DialogProperties(usePlatformDefaultWidth = false)) {
            Box(Modifier.fillMaxSize().background(Ambal.Obsidian).clickable { open = null }, contentAlignment = Alignment.Center) {
                AsyncImage(model = File(path), contentDescription = null, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxWidth())
            }
        }
    }
}

// ── Таблица ───────────────────────────────────────────────────────────────

@Composable
fun TableBlock(data: BlockData.Table, onChange: (BlockData) -> Unit) {
    var rows by remember { mutableStateOf(data.rows) }
    fun commit(new: List<List<String>>) { rows = new; onChange(BlockData.Table(new)) }
    val cols = rows.maxOfOrNull { it.size } ?: 0
    Column(Modifier.padding(10.dp)) {
        Column(Modifier.horizontalScroll(rememberScrollState()).border(1.dp, Ambal.Iron)) {
            rows.forEachIndexed { r, row ->
                Row(Modifier.background(if (r == 0) Ambal.Graphite3 else Color.Transparent)) {
                    (0 until cols).forEach { c ->
                        Box(Modifier.width(110.dp).border(0.5.dp, Ambal.Graphite4)) {
                            CellField(
                                row.getOrElse(c) { "" },
                                { v ->
                                    commit(rows.mapIndexed { ri, rr ->
                                        if (ri != r) rr else List(cols) { ci -> if (ci == c) v else rr.getOrElse(ci) { "" } }
                                    })
                                },
                                numeric = false,
                                placeholder = if (r == 0) "Столбец" else "",
                                style = if (r == 0) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium,
                                fontSize = 14.sp,
                            )
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            MiniAction("+ строка") { commit(rows + listOf(List(cols) { "" })) }
            MiniAction("+ столбец") { commit(rows.map { it + "" }) }
            if (rows.size > 1) MiniAction("− строка") { commit(rows.dropLast(1)) }
            if (cols > 1) MiniAction("− столбец") { commit(rows.map { it.dropLast(1) }) }
        }
    }
}

@Composable
fun MiniAction(text: String, icon: ImageVector? = null, onClick: () -> Unit) {
    Row(
        Modifier.background(Ambal.Graphite3, Cut.XS).pressable(onClick).padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, null, tint = Ambal.Stone, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(4.dp))
        }
        Text(text.uppercase(), style = MaterialTheme.typography.labelSmall, color = Ambal.Stone)
    }
}

// ── Чек-лист ──────────────────────────────────────────────────────────────

@Composable
fun SquareCheck(checked: Boolean, onToggle: () -> Unit) {
    val bg by animateColorAsState(if (checked) Ambal.Bronze else Color.Transparent, label = "check")
    Box(
        Modifier.size(22.dp).background(bg).border(1.5.dp, if (checked) Ambal.Bronze else Ambal.Steel).clickable(onClick = onToggle),
        contentAlignment = Alignment.Center,
    ) {
        AnimatedVisibility(checked, enter = fadeIn() + expandVertically()) {
            Icon(Icons.Default.Check, null, tint = Ambal.Graphite, modifier = Modifier.size(16.dp))
        }
    }
}

@Composable
fun ChecklistBlock(data: BlockData.Checklist, onChange: (BlockData) -> Unit) {
    var items by remember { mutableStateOf(data.items) }
    fun commit(new: List<CheckItem>) { items = new; onChange(BlockData.Checklist(new)) }
    Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
        val done = items.count { it.checked }
        if (items.isNotEmpty()) Text("$done / ${items.size}", style = MaterialTheme.typography.labelSmall, color = Ambal.Ash)
        items.forEachIndexed { i, item ->
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 2.dp)) {
                SquareCheck(item.checked) { commit(items.toMutableList().also { it[i] = item.copy(checked = !item.checked) }) }
                Spacer(Modifier.width(10.dp))
                CellField(
                    item.text, { v -> commit(items.toMutableList().also { it[i] = item.copy(text = v) }) },
                    Modifier.weight(1f), numeric = false, placeholder = "Пункт", align = TextAlign.Start,
                    style = MaterialTheme.typography.bodyLarge.copy(
                        textDecoration = if (item.checked) TextDecoration.LineThrough else null,
                    ),
                )
                Icon(Icons.Default.Remove, null, tint = Ambal.Steel, modifier = Modifier.size(18.dp).clickable {
                    commit(items.toMutableList().also { it.removeAt(i) })
                })
            }
        }
        Spacer(Modifier.height(4.dp))
        MiniAction("пункт", Icons.Default.Add) { commit(items + CheckItem()) }
    }
}

// ── Список ────────────────────────────────────────────────────────────────

@Composable
fun BulletsBlock(data: BlockData.Bullets, onChange: (BlockData) -> Unit) {
    var items by remember { mutableStateOf(data.items) }
    var ordered by remember { mutableStateOf(data.ordered) }
    fun commit(new: List<String> = items, o: Boolean = ordered) {
        items = new; ordered = o; onChange(BlockData.Bullets(new, o))
    }
    Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            SelectTag("• пункты", !ordered, { commit(o = false) })
            SelectTag("1. 2. 3.", ordered, { commit(o = true) })
        }
        Spacer(Modifier.height(6.dp))
        items.forEachIndexed { i, item ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (ordered) "${i + 1}." else "•",
                    style = MaterialTheme.typography.titleSmall, color = Ambal.Ash, modifier = Modifier.width(44.dp),
                )
                CellField(
                    item, { v -> commit(items.toMutableList().also { it[i] = v }) },
                    Modifier.weight(1f), numeric = false, placeholder = "Пункт", align = TextAlign.Start,
                    style = MaterialTheme.typography.bodyLarge,
                )
                Icon(Icons.Default.Remove, null, tint = Ambal.Steel, modifier = Modifier.size(18.dp).clickable {
                    commit(items.toMutableList().also { it.removeAt(i) })
                })
            }
        }
        Spacer(Modifier.height(4.dp))
        MiniAction("пункт", Icons.Default.Add) { commit(items + "") }
    }
}

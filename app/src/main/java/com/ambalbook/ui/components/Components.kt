package com.ambalbook.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ambalbook.ui.theme.Ambal
import com.ambalbook.ui.theme.NumberStyle
import com.ambalbook.util.roman

// ── Модификаторы ──────────────────────────────────────────────────────────

/** Угловые «скобы» — как крепления на щите или рамка прицела. */
fun Modifier.cornerMarks(color: Color = Ambal.Marble, length: Dp = 10.dp, stroke: Dp = 1.5.dp) =
    drawWithContent {
        drawContent()
        val l = length.toPx()
        val s = stroke.toPx()
        val w = size.width
        val h = size.height
        fun seg(a: Offset, b: Offset) = drawLine(color, a, b, s, StrokeCap.Square)
        seg(Offset(0f, 0f), Offset(l, 0f)); seg(Offset(0f, 0f), Offset(0f, l))
        seg(Offset(w, 0f), Offset(w - l, 0f)); seg(Offset(w, 0f), Offset(w, l))
        seg(Offset(0f, h), Offset(l, h)); seg(Offset(0f, h), Offset(0f, h - l))
        seg(Offset(w, h), Offset(w - l, h)); seg(Offset(w, h), Offset(w, h - l))
    }

/** Плавное появление элементов списка «лесенкой». */
@Composable
fun Modifier.staggeredEnter(index: Int, baseDelay: Int = 55): Modifier {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        progress.animateTo(1f, tween(durationMillis = 480, delayMillis = index * baseDelay, easing = FastOutSlowInEasing))
    }
    return graphicsLayer {
        alpha = progress.value
        translationY = (1f - progress.value) * 36.dp.toPx()
    }
}

/** Лёгкое «вдавливание» при нажатии. */
@Composable
fun Modifier.pressable(onClick: () -> Unit, enabled: Boolean = true): Modifier {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.97f else 1f, spring(Spring.DampingRatioMediumBouncy), label = "press")
    return graphicsLayer { scaleX = scale; scaleY = scale }
        .clickable(interactionSource = source, indication = null, enabled = enabled, onClick = onClick)
}

// ── Контейнеры ────────────────────────────────────────────────────────────

/** Базовая «плита» — карточка без скруглений с тонкой рамкой. */
@Composable
fun Plate(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    marks: Boolean = false,
    background: Color = Ambal.Graphite2,
    border: Color = Ambal.Graphite4,
    padding: PaddingValues = PaddingValues(16.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    var m = modifier
        .fillMaxWidth()
        .background(background)
        .border(1.dp, border)
    if (marks) m = m.cornerMarks(Ambal.Stone, 8.dp, 1.dp)
    if (onClick != null) m = m.pressable(onClick)
    Column(m.padding(padding), content = content)
}

/** Заголовок раздела: римская цифра, подпись капителью и тонкая линия. */
@Composable
fun SectionHeader(
    title: String,
    numeral: Int? = null,
    modifier: Modifier = Modifier,
    action: (@Composable RowScope.() -> Unit)? = null,
) {
    Row(modifier.fillMaxWidth().padding(top = 8.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        if (numeral != null) {
            Text(roman(numeral), style = MaterialTheme.typography.headlineSmall, color = Ambal.Steel)
            Spacer(Modifier.width(10.dp))
        }
        Text(title.uppercase(), style = MaterialTheme.typography.titleSmall, color = Ambal.Stone)
        Spacer(Modifier.width(12.dp))
        Box(Modifier.weight(1f).height(1.dp).background(Ambal.Graphite4))
        if (action != null) {
            Spacer(Modifier.width(8.dp))
            action()
        }
    }
}

/** Греческий меандр — орнамент-разделитель. */
@Composable
fun MeanderDivider(modifier: Modifier = Modifier, color: Color = Ambal.Iron, unit: Dp = 6.dp) {
    Canvas(modifier.fillMaxWidth().height(unit * 2)) {
        val u = unit.toPx()
        val sw = 1.2.dp.toPx()
        val path = Path()
        var x = 0f
        val h = size.height
        path.moveTo(0f, h)
        while (x < size.width) {
            // один модуль меандра шириной 3u
            path.lineTo(x, 0f)
            path.lineTo(x + 2 * u, 0f)
            path.lineTo(x + 2 * u, h - u)
            path.lineTo(x + u, h - u)
            path.lineTo(x + u, u)
            path.moveTo(x + 2 * u, h)
            path.lineTo(x + 3 * u, h)
            x += 3 * u
            path.moveTo(x, h)
        }
        drawLine(color, Offset(0f, h), Offset(size.width, h), sw)
        drawPath(path, color, style = Stroke(sw))
    }
}

// ── Кнопки ────────────────────────────────────────────────────────────────

enum class ButtonKind { Primary, Outline, Ghost }

@Composable
fun AmbalButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    kind: ButtonKind = ButtonKind.Primary,
    enabled: Boolean = true,
    compact: Boolean = false,
) {
    val bg = when (kind) {
        ButtonKind.Primary -> if (enabled) Ambal.Marble else Ambal.Graphite4
        else -> Color.Transparent
    }
    val fg = when (kind) {
        ButtonKind.Primary -> if (enabled) Ambal.Graphite else Ambal.Steel
        else -> if (enabled) Ambal.Marble else Ambal.Steel
    }
    var m = modifier.background(bg)
    if (kind == ButtonKind.Outline) m = m.border(1.dp, if (enabled) Ambal.Stone else Ambal.Iron)
    Row(
        m.pressable(onClick, enabled)
            .padding(horizontal = if (compact) 12.dp else 20.dp, vertical = if (compact) 8.dp else 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (icon != null) {
            Icon(icon, null, tint = fg, modifier = Modifier.size(if (compact) 16.dp else 18.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text.uppercase(), style = MaterialTheme.typography.labelLarge, color = fg)
    }
}

@Composable
fun IconSquare(
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
    filled: Boolean = false,
    tint: Color = if (filled) Ambal.Graphite else Ambal.Marble,
    contentDescription: String? = null,
) {
    Box(
        modifier.size(size)
            .background(if (filled) Ambal.Marble else Color.Transparent)
            .border(1.dp, if (filled) Ambal.Marble else Ambal.Iron)
            .pressable(onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, contentDescription, tint = tint, modifier = Modifier.size(size * 0.5f)) }
}

@Composable
fun SelectTag(text: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val bg by androidx.compose.animation.animateColorAsState(if (selected) Ambal.Marble else Color.Transparent, label = "tagBg")
    val fg by androidx.compose.animation.animateColorAsState(if (selected) Ambal.Graphite else Ambal.Stone, label = "tagFg")
    Box(
        modifier.background(bg).border(1.dp, if (selected) Ambal.Marble else Ambal.Iron)
            .pressable(onClick).padding(horizontal = 14.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) { Text(text.uppercase(), style = MaterialTheme.typography.labelMedium, color = fg, maxLines = 1, softWrap = false) }
}

// ── Поля ввода ────────────────────────────────────────────────────────────

@Composable
fun AmbalTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    keyboardType: KeyboardType = KeyboardType.Text,
    singleLine: Boolean = true,
    suffix: String? = null,
    placeholder: String? = null,
    minLines: Int = 1,
    supporting: String? = null,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.fillMaxWidth(),
        label = { Text(label.uppercase(), style = MaterialTheme.typography.labelMedium) },
        placeholder = placeholder?.let { { Text(it, color = Ambal.Steel) } },
        suffix = suffix?.let { { Text(it, color = Ambal.Ash) } },
        supportingText = supporting?.let { { Text(it, color = Ambal.Ash) } },
        singleLine = singleLine,
        minLines = minLines,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        shape = RectangleShape,
        textStyle = if (keyboardType == KeyboardType.Decimal || keyboardType == KeyboardType.Number)
            NumberStyle.copy(fontSize = 18.sp, color = Ambal.Marble) else MaterialTheme.typography.bodyLarge,
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = Ambal.Marble,
            unfocusedBorderColor = Ambal.Iron,
            focusedLabelColor = Ambal.Marble,
            unfocusedLabelColor = Ambal.Ash,
            cursorColor = Ambal.Marble,
            focusedContainerColor = Ambal.Graphite2,
            unfocusedContainerColor = Ambal.Graphite2,
        ),
    )
}

/** Компактная ячейка таблицы для чисел/текста: без рамки, с тонкой линией снизу при фокусе. */
@Composable
fun CellField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    numeric: Boolean = true,
    placeholder: String = "—",
    align: TextAlign = TextAlign.Center,
    fontSize: TextUnit = 16.sp,
    style: TextStyle = if (numeric) NumberStyle else MaterialTheme.typography.bodyMedium,
) {
    var focused by remember { mutableStateOf(false) }
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = true,
        textStyle = style.copy(color = Ambal.Marble, textAlign = align, fontSize = fontSize),
        cursorBrush = SolidColor(Ambal.Marble),
        keyboardOptions = KeyboardOptions(keyboardType = if (numeric) KeyboardType.Decimal else KeyboardType.Text),
        modifier = modifier
            .onFocusChanged { focused = it.isFocused }
            .drawWithContent {
                drawContent()
                if (focused) drawLine(Ambal.Marble, Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx())
            }
            .padding(vertical = 10.dp, horizontal = 4.dp),
        decorationBox = { inner ->
            Box(contentAlignment = if (align == TextAlign.Center) Alignment.Center else Alignment.CenterStart) {
                if (value.isEmpty()) Text(
                    placeholder,
                    style = style.copy(color = Ambal.Steel, textAlign = align, fontSize = fontSize),
                    modifier = Modifier.fillMaxWidth(),
                )
                inner()
            }
        },
    )
}


// ── Индикаторы ────────────────────────────────────────────────────────────

/** Прогресс-бар с отметкой нормы; переполнение показывается штриховкой. */
@Composable
fun NormBar(
    progress: Float,
    modifier: Modifier = Modifier,
    height: Dp = 8.dp,
    track: Color = Ambal.Graphite4,
    fill: Color = Ambal.Marble,
) {
    val p by animateFloatAsState(progress.coerceIn(0f, 1.5f), tween(900, easing = FastOutSlowInEasing), label = "bar")
    Canvas(modifier.fillMaxWidth().height(height)) {
        val w = size.width / 1.25f // 100% нормы — на 80% ширины, дальше — зона перебора
        drawRect(track)
        val filled = (p * w).coerceAtMost(size.width)
        drawRect(fill, size = size.copy(width = filled.coerceAtMost(w)))
        if (filled > w) {
            // штриховка зоны перебора
            drawRect(Ambal.Stone, topLeft = Offset(w, 0f), size = size.copy(width = filled - w))
            var x = w - size.height
            while (x < filled) {
                drawLine(Ambal.Graphite, Offset(x, size.height), Offset(x + size.height, 0f), 2.dp.toPx())
                x += size.height * 0.9f
            }
            drawRect(track, topLeft = Offset(filled, 0f), size = size.copy(width = size.width - filled))
        }
        drawLine(Ambal.Marble, Offset(w, -4f), Offset(w, size.height + 4f), 1.5.dp.toPx())
    }
}

/** Квадратный индикатор: прогресс обходит рамку по периметру. */
@Composable
fun SquareGauge(
    progress: Float,
    modifier: Modifier = Modifier,
    stroke: Dp = 5.dp,
    content: @Composable BoxScope.() -> Unit,
) {
    val p by animateFloatAsState(progress.coerceIn(0f, 1f), tween(1200, easing = FastOutSlowInEasing), label = "gauge")
    val over = progress > 1.05f
    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.matchParentSize()) {
            val s = stroke.toPx()
            val half = s / 2
            val path = Path().apply {
                moveTo(size.width / 2, half)
                lineTo(size.width - half, half)
                lineTo(size.width - half, size.height - half)
                lineTo(half, size.height - half)
                lineTo(half, half)
                close()
            }
            drawPath(path, Ambal.Graphite4, style = Stroke(s))
            val measure = PathMeasure().apply { setPath(path, false) }
            val seg = Path()
            measure.getSegment(0f, measure.length * p, seg, true)
            drawPath(seg, if (over) Ambal.Stone else Ambal.Marble, style = Stroke(s, cap = StrokeCap.Butt))
            // засечки по углам
            val t = 6.dp.toPx()
            listOf(Offset(0f, 0f), Offset(size.width, 0f), Offset(0f, size.height), Offset(size.width, size.height)).forEach {
                drawRect(Ambal.Marble, topLeft = Offset((it.x - t / 2).coerceIn(0f, size.width - t), (it.y - t / 2).coerceIn(0f, size.height - t)), size = androidx.compose.ui.geometry.Size(t, t))
            }
        }
        content()
    }
}


@Composable
fun BigNumber(value: String, unit: String? = null, size: TextUnit = 40.sp, color: Color = Ambal.Marble) {
    Row(verticalAlignment = Alignment.Bottom) {
        Text(value, style = NumberStyle.copy(fontSize = size, color = color, lineHeight = size))
        if (unit != null) {
            Spacer(Modifier.width(4.dp))
            Text(unit.uppercase(), style = MaterialTheme.typography.labelMedium, color = Ambal.Ash, modifier = Modifier.padding(bottom = 4.dp))
        }
    }
}

@Composable
fun StatCell(label: String, value: String, unit: String? = null, modifier: Modifier = Modifier, size: TextUnit = 26.sp) {
    Column(modifier) {
        Text(label.uppercase(), style = MaterialTheme.typography.labelSmall, color = Ambal.Ash)
        Spacer(Modifier.height(2.dp))
        BigNumber(value, unit, size)
    }
}

@Composable
fun EmptyState(title: String, text: String, modifier: Modifier = Modifier, action: (@Composable () -> Unit)? = null) {
    Column(
        modifier.fillMaxWidth().padding(vertical = 40.dp, horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("✦", style = MaterialTheme.typography.headlineMedium, color = Ambal.Steel)
        Spacer(Modifier.height(12.dp))
        Text(title, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
        Spacer(Modifier.height(6.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium, color = Ambal.Ash, textAlign = TextAlign.Center)
        if (action != null) {
            Spacer(Modifier.height(20.dp))
            action()
        }
    }
}

/** Небольшая плашка-метка. */
@Composable
fun Badge(text: String, inverted: Boolean = false, modifier: Modifier = Modifier) {
    Box(
        modifier
            .background(if (inverted) Ambal.Marble else Color.Transparent)
            .border(BorderStroke(1.dp, if (inverted) Ambal.Marble else Ambal.Iron))
            .padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        Text(
            text.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = if (inverted) Ambal.Graphite else Ambal.Stone,
        )
    }
}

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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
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
import com.ambalbook.ui.theme.Cut
import com.ambalbook.ui.theme.NumberStyle
import com.ambalbook.ui.theme.SectionStyle

// ── Модификаторы ──────────────────────────────────────────────────────────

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

/**
 * Карточка: графитовая пластина со срезанными углами и едва заметной гранью.
 * [marks] — акцентная карточка: бронзовая «кромка клинка» вдоль верхнего среза.
 */
@Composable
fun Plate(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    marks: Boolean = false,
    background: Color = Ambal.Graphite2,
    border: Color = Color.White.copy(alpha = 0.05f),
    padding: PaddingValues = PaddingValues(18.dp),
    cut: Dp = 16.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = Cut.of(cut)
    var m = modifier.fillMaxWidth().background(background, shape)
    if (border != Color.Transparent) m = m.border(1.dp, border, shape)
    if (marks) m = m.drawWithContent {
        drawContent()
        drawEdge(cut.toPx(), Ambal.Bronze)
    }
    if (onClick != null) m = m.pressable(onClick)
    Column(m.padding(padding), content = content)
}

/** Бронзовая кромка вдоль скоса верхнего-левого угла и короткий хвост по верхней грани. */
fun DrawScope.drawEdge(cut: Float, color: Color) {
    val sw = 2.dp.toPx()
    val tail = 36.dp.toPx()
    val path = Path().apply {
        moveTo(0f, cut + 10.dp.toPx())
        lineTo(0f, cut)
        lineTo(cut, 0f)
        lineTo(cut + tail, 0f)
    }
    drawPath(path, color, style = Stroke(sw * 1.5f))
}

/**
 * Заголовок раздела: красный «шеврон», подпись рубленым шрифтом и тонкая линия до действия.
 * [numeral] — необязательный порядковый номер (арабской цифрой) справа от подписи.
 */
@Composable
fun SectionHeader(
    title: String,
    numeral: Int? = null,
    modifier: Modifier = Modifier,
    action: (@Composable RowScope.() -> Unit)? = null,
) {
    Row(modifier.fillMaxWidth().padding(top = 22.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Chevron(Modifier.size(width = 8.dp, height = 12.dp), Ambal.Red)
        Spacer(Modifier.width(10.dp))
        Text(title.uppercase(), style = SectionStyle, color = Ambal.Marble, maxLines = 1)
        if (numeral != null) {
            Spacer(Modifier.width(8.dp))
            Text(numeral.toString().padStart(2, '0'), style = SectionStyle, color = Ambal.Steel)
        }
        Spacer(Modifier.width(12.dp))
        Box(Modifier.weight(1f).height(1.dp).background(Ambal.Graphite4))
        if (action != null) {
            Spacer(Modifier.width(10.dp))
            action()
        }
    }
}

/** Нижняя граница закреплённой шапки: отступ и линия, под которую уходит прокручиваемое содержимое. */
@Composable
fun StickyEdge(modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth()) {
        Spacer(Modifier.height(14.dp))
        Box(Modifier.fillMaxWidth().height(1.dp).background(Ambal.Graphite3))
    }
}

/** Наклонный параллелограмм-шеврон — маркер разделов и списков. */
@Composable
fun Chevron(modifier: Modifier = Modifier, color: Color = Ambal.Red) {
    Canvas(modifier) {
        val s = size.width * 0.55f
        drawPath(Path().apply {
            moveTo(s, 0f); lineTo(size.width, 0f); lineTo(size.width - s, size.height); lineTo(0f, size.height); close()
        }, color)
    }
}

/**
 * Разделитель «копьё»: тонкая линия, у начала — бронзовый отрезок с наконечником.
 * Имя сохранено со времён меандра; [unit] задаёт толщину акцентного отрезка.
 */
@Composable
fun MeanderDivider(modifier: Modifier = Modifier, color: Color = Ambal.Bronze, unit: Dp = 2.5.dp) {
    Canvas(modifier.fillMaxWidth().height(unit * 2 + 4.dp)) {
        val y = size.height / 2
        val sw = 1.dp.toPx()
        val u = unit.toPx()
        val shaft = 48.dp.toPx()
        drawLine(Ambal.Graphite4, Offset(0f, y), Offset(size.width, y), sw)
        drawPath(Path().apply {
            moveTo(0f, y - u / 2); lineTo(shaft, y - u / 2); lineTo(shaft + u * 3, y)
            lineTo(shaft, y + u / 2); lineTo(0f, y + u / 2); close()
        }, color)
        // три насечки за наконечником
        for (i in 0..2) {
            val x = shaft + u * 5 + i * u * 2.2f
            drawLine(color.copy(alpha = 0.6f - i * 0.18f), Offset(x, y + u * 1.2f), Offset(x + u, y - u * 1.2f), sw * 1.4f)
        }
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
        ButtonKind.Primary -> if (enabled) Ambal.Red else Ambal.Graphite3
        else -> Color.Transparent
    }
    val fg = when (kind) {
        ButtonKind.Primary -> if (enabled) Ambal.White else Ambal.Steel
        ButtonKind.Outline -> if (enabled) Ambal.Marble else Ambal.Steel
        ButtonKind.Ghost -> if (enabled) Ambal.Ash else Ambal.Steel
    }
    val shape = if (compact) Cut.S else Cut.M
    var m = modifier.background(bg, shape)
    if (kind == ButtonKind.Outline) m = m.border(1.dp, if (enabled) Ambal.Iron else Ambal.Graphite4, shape)
    if (kind == ButtonKind.Primary && enabled) m = m.drawWithContent {
        drawContent()
        // светлая грань по верхнему срезу — кнопка читается как кованая пластина
        val c = (if (compact) 8.dp else 12.dp).toPx()
        drawLine(Ambal.RedLight, Offset(0f, c), Offset(c, 0f), 1.5.dp.toPx())
        drawLine(Ambal.RedLight.copy(alpha = 0.5f), Offset(c, 0.5.dp.toPx()), Offset(size.width, 0.5.dp.toPx()), 1.dp.toPx())
    }
    Row(
        m.pressable(onClick, enabled)
            .padding(horizontal = if (compact) 14.dp else 22.dp, vertical = if (compact) 9.dp else 17.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (icon != null) {
            Icon(icon, null, tint = if (kind == ButtonKind.Outline && enabled) Ambal.Bronze else fg, modifier = Modifier.size(if (compact) 16.dp else 18.dp))
            Spacer(Modifier.width(10.dp))
        }
        Text(text.uppercase(), style = MaterialTheme.typography.labelLarge, color = fg, maxLines = 1)
    }
}

@Composable
fun IconSquare(
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
    filled: Boolean = false,
    tint: Color = if (filled) Ambal.White else Ambal.Stone,
    contentDescription: String? = null,
) {
    val shape = Cut.of(size * 0.2f)
    var m = modifier.size(size).background(if (filled) Ambal.Red else Ambal.Graphite2, shape)
    if (!filled) m = m.border(1.dp, Color.White.copy(alpha = 0.05f), shape)
    Box(m.pressable(onClick), contentAlignment = Alignment.Center) {
        Icon(icon, contentDescription, tint = tint, modifier = Modifier.size(size * 0.5f))
    }
}

/** Тег-переключатель: выбранный инвертируется в «молоко на графите». */
@Composable
fun SelectTag(text: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val bg by androidx.compose.animation.animateColorAsState(if (selected) Ambal.Marble else Ambal.Graphite3, label = "tagBg")
    val fg by androidx.compose.animation.animateColorAsState(if (selected) Ambal.Graphite else Ambal.Ash, label = "tagFg")
    Box(
        modifier.background(bg, Cut.S)
            .pressable(onClick).padding(horizontal = 14.dp, vertical = 9.dp),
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
        shape = Cut.M,
        textStyle = if (keyboardType == KeyboardType.Decimal || keyboardType == KeyboardType.Number)
            NumberStyle.copy(fontSize = 18.sp, color = Ambal.Marble) else MaterialTheme.typography.bodyLarge,
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = Ambal.Bronze,
            unfocusedBorderColor = Ambal.Graphite4,
            focusedLabelColor = Ambal.BronzeLight,
            unfocusedLabelColor = Ambal.Ash,
            cursorColor = Ambal.Bronze,
            focusedContainerColor = Ambal.Graphite3,
            unfocusedContainerColor = Ambal.Graphite3,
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
        cursorBrush = SolidColor(Ambal.Bronze),
        keyboardOptions = KeyboardOptions(keyboardType = if (numeric) KeyboardType.Decimal else KeyboardType.Text),
        modifier = modifier
            .onFocusChanged { focused = it.isFocused }
            .drawWithContent {
                drawContent()
                if (focused) drawLine(Ambal.Bronze, Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx())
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
    fill: Color = Ambal.Bronze,
) {
    val p by animateFloatAsState(progress.coerceIn(0f, 1.5f), tween(900, easing = FastOutSlowInEasing), label = "bar")
    Canvas(modifier.fillMaxWidth().height(height)) {
        val w = size.width / 1.25f // 100% нормы — на 80% ширины, дальше — зона перебора
        val h = size.height
        drawRect(track)
        val filled = (p * w).coerceAtMost(size.width)
        // заливка с косым срезом на конце — как лезвие
        fun blade(from: Float, to: Float, color: Color) {
            if (to - from <= 0f) return
            val slant = minOf(h, to - from)
            drawPath(Path().apply {
                moveTo(from, 0f); lineTo(to, 0f); lineTo(to - slant, h); lineTo(from, h); close()
            }, color)
        }
        blade(0f, filled.coerceAtMost(w), fill)
        if (filled > w) {
            blade(w, filled, Ambal.Red)
            // штриховка зоны перебора
            var x = w
            while (x < filled - h) {
                drawLine(Ambal.RedDark, Offset(x, h), Offset(x + h, 0f), 1.5.dp.toPx())
                x += h * 1.1f
            }
        }
        drawRect(Ambal.Marble, Offset(w - 1.dp.toPx(), -3.dp.toPx()), Size(2.dp.toPx(), h + 6.dp.toPx()))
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
            drawPath(seg, if (over) Ambal.Red else Ambal.Bronze, style = Stroke(s, cap = StrokeCap.Butt))
            // засечки по углам
            val t = 6.dp.toPx()
            listOf(Offset(0f, 0f), Offset(size.width, 0f), Offset(0f, size.height), Offset(size.width, size.height)).forEach {
                drawRect(Ambal.Marble, topLeft = Offset((it.x - t / 2).coerceIn(0f, size.width - t), (it.y - t / 2).coerceIn(0f, size.height - t)), size = Size(t, t))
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
        Text(label.uppercase(), style = MaterialTheme.typography.labelSmall, color = Ambal.Ash, maxLines = 1)
        Spacer(Modifier.height(4.dp))
        BigNumber(value, unit, size)
    }
}

@Composable
fun EmptyState(title: String, text: String, modifier: Modifier = Modifier, action: (@Composable () -> Unit)? = null) {
    Column(
        modifier.fillMaxWidth().padding(vertical = 36.dp, horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Emblem(Modifier.size(52.dp), outline = true)
        Spacer(Modifier.height(16.dp))
        Text(title.uppercase(), style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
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
            .background(if (inverted) Ambal.Marble else Color.Transparent, Cut.XS)
            .border(BorderStroke(1.dp, if (inverted) Ambal.Marble else Ambal.Iron), Cut.XS)
            .padding(horizontal = 7.dp, vertical = 2.dp)
    ) {
        Text(
            text.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = if (inverted) Ambal.Graphite else Ambal.Stone,
        )
    }
}

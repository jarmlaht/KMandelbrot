package com.example.kmandelbrot

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Checkbox
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp

private val PALETTE_ITEM_SPACING = 16.dp

private val BAR_HEIGHT = 40.dp
private val BAR_CORNER_RADIUS = 4.dp
private val THUMB_WIDTH = 16.dp
private val THUMB_BORDER_WIDTH = 2.dp

private val COLOR_BOX_SIZE = 72.dp
private val BORDER_WIDTH = 1.dp
private val SELECTED_BORDER_WIDTH = 3.dp

private val CHECKBOX_ROW_MIN_HEIGHT = 48.dp

private const val BOXES_PER_ROW = 2

/** Alpha of what cannot be used yet: an empty box that cannot be selected, the cycle length title. */
private const val DISABLED_ALPHA = 0.38f

/** The gradient box fills this fraction of the Palette view's width. */
private const val GRADIENT_WIDTH_FRACTION = 0.9f

/** Number of evenly spaced hues along the hue bar: one per sector of the colour wheel, plus the end. */
private const val HUE_STOP_COUNT = 7

/** The colours along the hue bar: red, yellow, green, cyan, blue, magenta, red. */
private val HUE_BAR_COLORS: List<Color> = List(HUE_STOP_COUNT) { stop ->
    Color(pickerColor(hue = MAX_HUE * stop / (HUE_STOP_COUNT - 1), tone = PURE_COLOR_TONE))
}

/**
 * The content of the Palette tab: the instruction, the hue and brightness bars, the colour boxes in a 2×2
 * grid, the gradient through the filled boxes, the Cyclic palette option with its cycle length, and the
 * Remove color and Reset buttons. [boxes] are the box colours, opaque ARGB or null for an empty box (see
 * [paletteBoxes]); [selectedBox] is the one the bars edit. [hue] and [tone] are the position of the bars.
 * [cyclic] is the state of the option and [cycleLengthText] the text of the cycle length field.
 */
@Composable
fun PaletteView(
    boxes: List<Int?>,
    selectedBox: Int,
    hue: Float,
    tone: Float,
    cyclic: Boolean,
    cycleLengthText: String,
    onHueChange: (Float) -> Unit,
    onToneChange: (Float) -> Unit,
    onBoxSelected: (index: Int) -> Unit,
    onCyclicChange: (Boolean) -> Unit,
    onCycleLengthTextChange: (String) -> Unit,
    onRemoveColor: () -> Unit,
    onReset: () -> Unit,
) {
    val pureHue = Color(pickerColor(hue, PURE_COLOR_TONE))
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(PALETTE_ITEM_SPACING),
    ) {
        Text(stringResource(R.string.palette_instruction), style = MaterialTheme.typography.titleMedium)
        ColorBar(
            colors = HUE_BAR_COLORS,
            fraction = hue / MAX_HUE,
            thumbColor = pureHue,
            description = stringResource(R.string.palette_hue),
            onFractionChange = { onHueChange(it * MAX_HUE) },
        )
        ColorBar(
            colors = listOf(Color.Black, pureHue, Color.White),
            fraction = tone,
            thumbColor = Color(pickerColor(hue, tone)),
            description = stringResource(R.string.palette_brightness),
            onFractionChange = onToneChange,
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .selectableGroup(),
            verticalArrangement = Arrangement.spacedBy(PALETTE_ITEM_SPACING),
        ) {
            for (row in boxes.indices.chunked(BOXES_PER_ROW)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    for (index in row) {
                        val color = boxes[index]
                        val number = index + 1
                        ColorBox(
                            color = color,
                            selected = index == selectedBox,
                            enabled = canSelectBox(boxes, index),
                            description = if (color != null) {
                                stringResource(R.string.palette_color, number)
                            } else {
                                stringResource(R.string.palette_color_empty, number)
                            },
                            onClick = { onBoxSelected(index) },
                        )
                    }
                }
            }
        }
        Box(
            modifier = Modifier
                .align(Alignment.CenterHorizontally)
                .fillMaxWidth(GRADIENT_WIDTH_FRACTION)
                .height(BAR_HEIGHT)
                // Brush spaces the colours evenly, as colorGradient does.
                .background(Brush.horizontalGradient(paletteOf(boxes).colors.map { Color(it) }))
                .border(BORDER_WIDTH, Color.LightGray),
        )
        CyclicPaletteOption(checked = cyclic, onCheckedChange = onCyclicChange)
        CycleLengthField(text = cycleLengthText, enabled = cyclic, onTextChange = onCycleLengthTextChange)
        Row(modifier = Modifier.align(Alignment.End)) {
            TextButton(onClick = onRemoveColor, enabled = canRemoveColor(boxes, selectedBox)) {
                Text(stringResource(R.string.palette_remove_color))
            }
            TextButton(onClick = onReset) {
                Text(stringResource(R.string.palette_reset))
            }
        }
    }
}

/** The 'Cyclic palette' checkbox with its title on the right; the whole row toggles it. */
@Composable
private fun CyclicPaletteOption(checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = CHECKBOX_ROW_MIN_HEIGHT)
            .toggleable(value = checked, role = Role.Checkbox, onValueChange = onCheckedChange),
        horizontalArrangement = Arrangement.spacedBy(ITEM_SPACING),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // The whole row is toggleable, so the box itself takes no clicks.
        Checkbox(checked = checked, onCheckedChange = null)
        Text(stringResource(R.string.cyclic_palette))
    }
}

/** The 'Cycle length' title and number field, usable only when [enabled]. */
@Composable
private fun CycleLengthField(text: String, enabled: Boolean, onTextChange: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(ITEM_SPACING)) {
        Text(
            stringResource(R.string.cycle_length),
            style = MaterialTheme.typography.titleMedium,
            // Greyed like the field while the cyclic palette is off.
            color = if (enabled) Color.Unspecified else LocalContentColor.current.copy(alpha = DISABLED_ALPHA),
        )
        OutlinedTextField(
            value = text,
            onValueChange = { newText -> onTextChange(newText.filter { it in '0'..'9' }) },
            enabled = enabled,
            isError = parseCycleLength(text) == null,
            supportingText = {
                Text(stringResource(R.string.cycle_length_range, MIN_CYCLE_LENGTH, MAX_CYCLE_LENGTH))
            },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        )
    }
}

/**
 * A horizontal bar filled with [colors] left to right, with a thumb at [fraction] (0..1) of its width.
 * Touching the bar moves the thumb under the finger, and it follows the finger while dragged.
 */
@Composable
private fun ColorBar(
    colors: List<Color>,
    fraction: Float,
    thumbColor: Color,
    description: String,
    onFractionChange: (Float) -> Unit,
) {
    val currentOnFractionChange by rememberUpdatedState(onFractionChange)
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(BAR_HEIGHT)
            .semantics { contentDescription = description }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    down.consume()
                    currentOnFractionChange((down.position.x / size.width).coerceIn(0f, 1f))
                    horizontalDrag(down.id) { change ->
                        change.consume()
                        currentOnFractionChange((change.position.x / size.width).coerceIn(0f, 1f))
                    }
                }
            },
    ) {
        drawRoundRect(
            brush = Brush.horizontalGradient(colors),
            cornerRadius = CornerRadius(BAR_CORNER_RADIUS.toPx()),
        )
        // The thumb is centred on its position but never sticks out of the bar.
        val thumbWidth = THUMB_WIDTH.toPx()
        val thumbLeft = (fraction * size.width - thumbWidth / 2).coerceIn(0f, size.width - thumbWidth)
        val thumbTopLeft = Offset(thumbLeft, 0f)
        val thumbSize = Size(thumbWidth, size.height)
        val thumbCornerRadius = CornerRadius(BAR_CORNER_RADIUS.toPx())
        drawRoundRect(thumbColor, thumbTopLeft, thumbSize, thumbCornerRadius)
        drawRoundRect(
            color = Color.White,
            topLeft = thumbTopLeft,
            size = thumbSize,
            cornerRadius = thumbCornerRadius,
            style = Stroke(THUMB_BORDER_WIDTH.toPx()),
        )
    }
}

/**
 * A square filled with [color] that selects itself when tapped; the selected box has a thicker border.
 * An empty box ([color] null) is black with a '+'. A box that is not [enabled] ignores taps and is dimmed.
 */
@Composable
private fun ColorBox(color: Int?, selected: Boolean, enabled: Boolean, description: String, onClick: () -> Unit) {
    val alpha = if (enabled) 1f else DISABLED_ALPHA
    Box(
        modifier = Modifier
            .size(COLOR_BOX_SIZE)
            .semantics { contentDescription = description }
            .selectable(selected = selected, enabled = enabled, role = Role.RadioButton, onClick = onClick)
            .background(if (color != null) Color(color) else Color.Black)
            .border(
                width = if (selected) SELECTED_BORDER_WIDTH else BORDER_WIDTH,
                color = if (selected) Color.White else Color.LightGray.copy(alpha = alpha),
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (color == null) PlusSign(Color.LightGray.copy(alpha = alpha))
    }
}

/** A '+' marking an empty colour box. */
@Composable
private fun PlusSign(color: Color) {
    Canvas(modifier = Modifier.size(ICON_SIZE)) {
        val near = size.width * ICON_INSET_FRACTION
        val far = size.width - near
        val middle = size.width / 2
        drawLine(color, Offset(near, middle), Offset(far, middle), ICON_STROKE_WIDTH.toPx(), StrokeCap.Round)
        drawLine(color, Offset(middle, near), Offset(middle, far), ICON_STROKE_WIDTH.toPx(), StrokeCap.Round)
    }
}
